package com.example.data.firestore

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
): Nothing {
    if (error is CancellationException) throw error

    val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    val user = auth?.currentUser
    val errInfo = JSONObject().apply {
        put("error", error.message ?: error.toString())
        put("operationType", operationType.name.lowercase())
        put("path", path ?: JSONObject.NULL)
        put("authInfo", JSONObject().apply {
            put("userId", user?.uid ?: JSONObject.NULL)
            put("email", user?.email ?: JSONObject.NULL)
            put("emailVerified", user?.isEmailVerified ?: false)
            put("isAnonymous", user?.isAnonymous ?: false)
            put("tenantId", user?.tenantId ?: JSONObject.NULL)
            put("providerInfo", JSONArray().apply {
                user?.providerData?.forEach { info ->
                    put(JSONObject().apply {
                        put("providerId", info.providerId)
                        put("displayName", info.displayName ?: "")
                        put("email", info.email ?: "")
                        put("photoUrl", info.photoUrl?.toString() ?: "")
                    })
                }
            })
        })
    }.toString()

    Log.e("FirestoreError", errInfo)
    throw RuntimeException(errInfo, error)
}
