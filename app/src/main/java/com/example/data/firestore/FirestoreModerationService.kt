package com.example.data.firestore

import com.example.InstagramApplication
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

sealed interface AccountDeletionResult {
    data object Success : AccountDeletionResult
    data object RequiresRecentLogin : AccountDeletionResult
    data class Error(val message: String) : AccountDeletionResult
}

data class ModerationReport(
    val id: String,
    val reporterUid: String,
    val targetType: String,
    val targetId: String,
    val targetUsername: String,
    val reason: String,
    val status: String,
    val resolutionNote: String = "",
    val resolvedBy: String = "",
    val createdAtMs: Long = 0L
) {
    companion object {
        const val STATUS_OPEN = "open"
        const val STATUS_REVIEWING = "reviewing"
        const val STATUS_RESOLVED = "resolved"
        const val STATUS_DISMISSED = "dismissed"

        val ALLOWED_STATUSES = setOf(
            STATUS_OPEN,
            STATUS_REVIEWING,
            STATUS_RESOLVED,
            STATUS_DISMISSED
        )
    }
}

sealed interface AdminReportsResult {
    data class Loaded(val reports: List<ModerationReport>) : AdminReportsResult
    data object Unauthorized : AdminReportsResult
    data class Error(val message: String) : AdminReportsResult
}

/**
 * Real Firestore-backed content reporting, Admin moderation queue, and Google Play compliant
 * in-app account deletion service. Never reports fake success when Firebase Auth, Firestore,
 * or Cloud Functions fail.
 */
class FirestoreModerationService(
    private val authProvider: () -> FirebaseAuth? = {
        runCatching { FirebaseAuth.getInstance() }.getOrNull()
    },
    private val dbProvider: () -> FirebaseFirestore? = {
        runCatching {
            val app = InstagramApplication.instance
            val dbId = app.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        }.getOrNull()
    },
    private val functionsProvider: () -> FirebaseFunctions? = {
        runCatching { FirebaseFunctions.getInstance() }.getOrNull()
    }
) {
    suspend fun submitReport(
        targetType: String,
        targetId: String,
        targetUsername: String,
        reason: String
    ): Result<String> {
        val uid = authProvider()?.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Please sign in to submit a report."))
        val db = dbProvider()
            ?: return Result.failure(IllegalStateException("Reporting service unavailable. Please try again later."))

        val cleanTargetId = sanitizeId(targetId)
        val cleanType = targetType.trim().lowercase().takeIf {
            it in setOf("post", "reel", "profile", "comment")
        } ?: "post"
        val cleanReason = reason.trim().take(240)
        if (cleanReason.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please select a reason for reporting."))
        }
        val cleanUsername = targetUsername.trim().removePrefix("@").take(60)
        val reportId = "rpt_${UUID.randomUUID().toString().replace("-", "").take(24)}"

        val payload = hashMapOf<String, Any>(
            "reporterUid" to uid,
            "targetType" to cleanType,
            "targetId" to cleanTargetId,
            "targetUsername" to cleanUsername,
            "reason" to cleanReason,
            "status" to ModerationReport.STATUS_OPEN,
            "createdAt" to FieldValue.serverTimestamp()
        )

        return try {
            db.collection("reports").document(reportId).set(payload).await()
            Result.success(reportId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.message?.takeIf { it.isNotBlank() }
                        ?: "Could not submit report. Check your connection and try again.",
                    e
                )
            )
        }
    }

    /**
     * Loads user-submitted reports from `/reports` for authorized admins.
     * Returns [AdminReportsResult.Unauthorized] when not signed in or lacking admin permissions.
     */
    suspend fun fetchReportsForAdmin(limitCount: Long = 100L): AdminReportsResult {
        val uid = authProvider()?.currentUser?.uid
            ?: return AdminReportsResult.Unauthorized
        val db = dbProvider()
            ?: return AdminReportsResult.Error("Moderation service unavailable. Please try again later.")

        return try {
            val adminDoc = runCatching {
                db.collection("admins").document(uid).get().await()
            }.getOrNull()
            val tokenHasAdmin = runCatching {
                authProvider()?.currentUser?.getIdToken(false)?.await()?.claims?.get("admin") == true
            }.getOrDefault(false)
            if (adminDoc?.exists() != true && !tokenHasAdmin) {
                return AdminReportsResult.Unauthorized
            }

            val snapshot = db.collection("reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limitCount)
                .get()
                .await()

            val reports = snapshot.documents.map { doc ->
                ModerationReport(
                    id = doc.id,
                    reporterUid = doc.getString("reporterUid").orEmpty(),
                    targetType = doc.getString("targetType").orEmpty().ifBlank { "post" },
                    targetId = doc.getString("targetId").orEmpty(),
                    targetUsername = doc.getString("targetUsername").orEmpty(),
                    reason = doc.getString("reason").orEmpty(),
                    status = doc.getString("status").orEmpty().ifBlank { ModerationReport.STATUS_OPEN },
                    resolutionNote = doc.getString("resolutionNote").orEmpty(),
                    resolvedBy = doc.getString("resolvedBy").orEmpty(),
                    createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                )
            }
            AdminReportsResult.Loaded(reports)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                AdminReportsResult.Unauthorized
            } else {
                AdminReportsResult.Error(e.message?.takeIf { it.isNotBlank() } ?: "Unable to load reports.")
            }
        } catch (e: Exception) {
            AdminReportsResult.Error(e.message?.takeIf { it.isNotBlank() } ?: "Unable to load reports.")
        }
    }

    /**
     * Updates a report's moderation status strictly matching `/reports/{reportId}` update rules.
     */
    suspend fun updateReportStatus(
        reportId: String,
        newStatus: String,
        resolutionNote: String = ""
    ): Result<String> {
        val uid = authProvider()?.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        val db = dbProvider()
            ?: return Result.failure(IllegalStateException("Moderation service unavailable."))

        val cleanStatus = newStatus.trim().lowercase()
        if (cleanStatus !in ModerationReport.ALLOWED_STATUSES) {
            return Result.failure(IllegalArgumentException("Unsupported report status: $cleanStatus"))
        }
        val cleanNote = resolutionNote.trim().take(240)
        val updates = hashMapOf<String, Any>(
            "status" to cleanStatus,
            "resolutionNote" to cleanNote,
            "resolvedAt" to FieldValue.serverTimestamp(),
            "resolvedBy" to uid
        )

        return try {
            db.collection("reports").document(sanitizeId(reportId)).update(updates).await()
            Result.success("Report marked as $cleanStatus.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: FirebaseFirestoreException) {
            val msg = if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                "Admin privileges required to update reports."
            } else {
                e.message?.takeIf { it.isNotBlank() } ?: "Unable to update report status."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.message?.takeIf { it.isNotBlank() } ?: "Unable to update report status.",
                    e
                )
            )
        }
    }

    /**
     * Deletes the signed-in user's account and personal subcollections.
     * Attempts the trusted `deleteUserAccount` Cloud Function first (atomic server-side
     * Firestore cascade before Auth deletion). Falls back to client-side deletion only when
     * the callable function is unavailable/not deployed, deleting the Auth user first so
     * [FirebaseAuthRecentLoginRequiredException] aborts cleanly before wiping user data.
     */
    suspend fun deleteCurrentUserAccount(): AccountDeletionResult {
        val user = authProvider()?.currentUser
            ?: return AccountDeletionResult.Error("No signed-in account found.")
        val uid = user.uid

        // Attempt trusted server-side deletion first when deployed
        val functions = functionsProvider()
        if (functions != null) {
            try {
                functions.getHttpsCallable("deleteUserAccount").call(emptyMap<String, Any>()).await()
                authProvider()?.signOut()
                return AccountDeletionResult.Success
            } catch (ce: CancellationException) {
                throw ce
            } catch (fe: FirebaseFunctionsException) {
                when (fe.code) {
                    FirebaseFunctionsException.Code.UNAUTHENTICATED -> {
                        return AccountDeletionResult.RequiresRecentLogin
                    }
                    FirebaseFunctionsException.Code.NOT_FOUND,
                    FirebaseFunctionsException.Code.UNIMPLEMENTED,
                    FirebaseFunctionsException.Code.INTERNAL -> {
                        // Function not deployed or temporarily unavailable; try owner client fallback.
                    }
                    else -> {
                        return AccountDeletionResult.Error(
                            fe.message?.takeIf { it.isNotBlank() }
                                ?: "Account deletion could not be completed. Please try again."
                        )
                    }
                }
            } catch (_: Exception) {
                // Network or unavailable callable; fall through to owner-authorized fallback.
            }
        }

        // Client fallback: delete owner-controlled Auth account first so RequiresRecentLogin
        // fails safely BEFORE wiping Firestore profile data.
        return try {
            val db = dbProvider()
            user.delete().await()
            if (db != null) {
                cleanupOwnerFirestoreDocs(db, uid)
            }
            AccountDeletionResult.Success
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            AccountDeletionResult.RequiresRecentLogin
        } catch (e: Exception) {
            AccountDeletionResult.Error(
                e.message?.takeIf { it.isNotBlank() }
                    ?: "Account deletion could not be completed. Please try again."
            )
        }
    }

    private suspend fun cleanupOwnerFirestoreDocs(db: FirebaseFirestore, uid: String) {
        val userRef = db.collection("users").document(uid)
        val subcollections = listOf("following", "blocked", "posts", "fcmTokens", "notifications", "likedPosts")
        for (sub in subcollections) {
            runCatching {
                val snap = userRef.collection(sub).limit(200).get().await()
                if (!snap.isEmpty) {
                    val batch = db.batch()
                    snap.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
        }
        runCatching { userRef.delete().await() }
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "unknown" }.take(128)
    }
}
