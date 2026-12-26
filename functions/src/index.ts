import { initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { CallableRequest, HttpsError, onCall } from "firebase-functions/v2/https";

initializeApp();

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-instaind-b9015b36-5277-4bd5-8ef0-aac07b67d90e";
const db = getFirestore(DATABASE_ID);

const TARGET_VIEWS = 1_000_000;
const REWARD_PAISE = 200_000; // ₹2000
const MIN_WITHDRAWAL_PAISE = 10_000; // ₹100
const VALID_DOC_ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;

function checkLogin(request: CallableRequest<unknown>): string {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Please login first");
  }
  return uid;
}

async function checkAdmin(request: CallableRequest<unknown>): Promise<string> {
  const uid = checkLogin(request);
  if (request.auth?.token?.admin === true) {
    return uid;
  }
  const adminSnap = await db.collection("admins").doc(uid).get();
  if (!adminSnap.exists) {
    throw new HttpsError("permission-denied", "Admin only");
  }
  return uid;
}

function requireValidDocId(raw: unknown, label: string): string {
  const value = String(raw ?? "").trim();
  if (!value || !VALID_DOC_ID_REGEX.test(value)) {
    throw new HttpsError("invalid-argument", `Valid ${label} required`);
  }
  return value;
}

// CREATOR REWARD REQUEST (1M eligible views -> ₹2,000 reserved from cleared ad revenue pool)
export const requestMilestoneReview = onCall(
  { enforceAppCheck: true },
  async (request) => {
    const uid = checkLogin(request);
    const reelId = requireValidDocId(
      (request.data as Record<string, unknown> | undefined)?.reelId,
      "Reel ID"
    );

    const reelRef = db.collection("reels").doc(reelId);
    const poolRef = db.collection("rewardPool").doc("current");
    const requestRef = db.collection("rewardRequests").doc(reelId);
    const txRef = db.collection("rewardTransactions").doc();

    await db.runTransaction(async (tx) => {
      const reelSnap = await tx.get(reelRef);
      const poolSnap = await tx.get(poolRef);
      const requestSnap = await tx.get(requestRef);

      if (!reelSnap.exists) {
        throw new HttpsError("not-found", "Reel not found");
      }

      const reel = reelSnap.data()!;

      if (reel.ownerUid !== uid) {
        throw new HttpsError("permission-denied", "Not your Reel");
      }

      const eligibleViews = Number(reel.eligibleViews || 0);
      if (eligibleViews < TARGET_VIEWS) {
        throw new HttpsError(
          "failed-precondition",
          "1 Million eligible views required"
        );
      }

      if (
        requestSnap.exists ||
        reel.rewardStatus === "approved" ||
        reel.rewardStatus === "pending_review"
      ) {
        throw new HttpsError("already-exists", "Reward already requested");
      }

      if (!poolSnap.exists) {
        throw new HttpsError("failed-precondition", "Reward pool not funded");
      }

      const pool = poolSnap.data()!;
      const available = Number(pool.availablePaise || 0);

      if (available < REWARD_PAISE) {
        throw new HttpsError("failed-precondition", "Insufficient ad revenue");
      }

      tx.update(poolRef, {
        availablePaise: available - REWARD_PAISE,
        reservedPaise: Number(pool.reservedPaise || 0) + REWARD_PAISE,
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.create(requestRef, {
        reelId,
        creatorUid: uid,
        rewardPaise: REWARD_PAISE,
        status: "pending_review",
        eligibleViewsAtRequest: eligibleViews,
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.update(reelRef, {
        rewardStatus: "pending_review",
      });

      tx.create(txRef, {
        type: "milestone_reserved",
        creatorUid: uid,
        reelId,
        withdrawalId: null,
        amountPaise: REWARD_PAISE,
        actorUid: uid,
        note: `Milestone review requested at ${eligibleViews} verified views`,
        createdAt: FieldValue.serverTimestamp(),
      });
    });

    return { success: true, message: "Reward request submitted" };
  }
);

// ADMIN APPROVES REWARD
export const approveRewardRequest = onCall(
  { enforceAppCheck: true },
  async (request) => {
    const adminUid = await checkAdmin(request);

    const reelId = requireValidDocId(
      (request.data as Record<string, unknown> | undefined)?.reelId,
      "Reel ID"
    );
    const requestRef = db.collection("rewardRequests").doc(reelId);
    const poolRef = db.collection("rewardPool").doc("current");
    const txRef = db.collection("rewardTransactions").doc();

    await db.runTransaction(async (tx) => {
      const reqSnap = await tx.get(requestRef);
      const poolSnap = await tx.get(poolRef);

      if (!reqSnap.exists || !poolSnap.exists) {
        throw new HttpsError("not-found", "Request or pool not found");
      }

      const req = reqSnap.data()!;
      if (req.status !== "pending_review") {
        throw new HttpsError("failed-precondition", "Already processed");
      }

      const creatorUid = String(req.creatorUid);
      const rewardRef = db
        .collection("users")
        .doc(creatorUid)
        .collection("creatorRewards")
        .doc(reelId);
      const walletRef = db
        .collection("users")
        .doc(creatorUid)
        .collection("wallet")
        .doc("summary");

      const [rewardSnap, walletSnap] = await Promise.all([
        tx.get(rewardRef),
        tx.get(walletRef),
      ]);

      if (rewardSnap.exists) {
        throw new HttpsError("already-exists", "Reward already credited");
      }

      const pool = poolSnap.data()!;
      const wallet = walletSnap.exists ? walletSnap.data()! : {};
      const currentAvailable = Number(wallet.availablePaise || 0);
      const currentLifetime = Number(wallet.lifetimeEarnedPaise || 0);

      tx.update(poolRef, {
        reservedPaise: Math.max(
          0,
          Number(pool.reservedPaise || 0) - REWARD_PAISE
        ),
        totalDisbursedPaise:
          Number(pool.totalDisbursedPaise || 0) + REWARD_PAISE,
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.create(rewardRef, {
        reelId,
        amountPaise: REWARD_PAISE,
        status: "available",
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.set(
        walletRef,
        {
          availablePaise: currentAvailable + REWARD_PAISE,
          pendingWithdrawalPaise: Number(wallet.pendingWithdrawalPaise || 0),
          paidTotalPaise: Number(wallet.paidTotalPaise || 0),
          lifetimeEarnedPaise: currentLifetime + REWARD_PAISE,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      tx.update(requestRef, {
        status: "approved",
        reviewedBy: adminUid,
        reviewedAt: FieldValue.serverTimestamp(),
      });

      tx.update(db.collection("reels").doc(reelId), {
        rewardStatus: "approved",
      });

      tx.create(txRef, {
        type: "reward_approved",
        creatorUid,
        reelId,
        withdrawalId: null,
        amountPaise: REWARD_PAISE,
        actorUid: adminUid,
        note: "₹2000 milestone reward approved",
        createdAt: FieldValue.serverTimestamp(),
      });
    });

    return { success: true, message: "₹2000 reward approved" };
  }
);

// ADMIN REJECTS REWARD
export const rejectRewardRequest = onCall(
  { enforceAppCheck: true },
  async (request) => {
    const adminUid = await checkAdmin(request);

    const data = (request.data as Record<string, unknown> | undefined) ?? {};
    const reelId = requireValidDocId(data.reelId, "Reel ID");
    const reason =
      String(data.reason ?? "Not eligible")
        .trim()
        .slice(0, 500) || "Not eligible";

    const requestRef = db.collection("rewardRequests").doc(reelId);
    const poolRef = db.collection("rewardPool").doc("current");
    const txRef = db.collection("rewardTransactions").doc();

    await db.runTransaction(async (tx) => {
      const reqSnap = await tx.get(requestRef);
      const poolSnap = await tx.get(poolRef);

      if (!reqSnap.exists || !poolSnap.exists) {
        throw new HttpsError("not-found", "Request not found");
      }

      const req = reqSnap.data()!;
      if (req.status !== "pending_review") {
        throw new HttpsError("failed-precondition", "Already processed");
      }

      const pool = poolSnap.data()!;

      tx.update(poolRef, {
        availablePaise: Number(pool.availablePaise || 0) + REWARD_PAISE,
        reservedPaise: Math.max(
          0,
          Number(pool.reservedPaise || 0) - REWARD_PAISE
        ),
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.update(requestRef, {
        status: "rejected",
        reason,
        reviewedBy: adminUid,
        reviewedAt: FieldValue.serverTimestamp(),
      });

      tx.update(db.collection("reels").doc(reelId), {
        rewardStatus: "rejected",
      });

      tx.create(txRef, {
        type: "reward_rejected",
        creatorUid: String(req.creatorUid),
        reelId,
        withdrawalId: null,
        amountPaise: REWARD_PAISE,
        actorUid: adminUid,
        note: reason,
        createdAt: FieldValue.serverTimestamp(),
      });
    });

    return { success: true, message: "Reward rejected" };
  }
);

// CREATOR WITHDRAWAL REQUEST
export const requestWithdrawal = onCall(
  { enforceAppCheck: true },
  async (request) => {
    const uid = checkLogin(request);
    const data = (request.data as Record<string, unknown> | undefined) ?? {};
    const amountPaise = Number(data.amountPaise || 0);
    const payoutMethod = String(data.payoutMethod ?? "UPI").trim().toUpperCase();
    const payoutDestination = String(data.payoutDestination ?? "")
      .trim()
      .slice(0, 120);

    if (!Number.isInteger(amountPaise) || amountPaise < MIN_WITHDRAWAL_PAISE) {
      throw new HttpsError(
        "invalid-argument",
        "Minimum withdrawal amount is ₹100"
      );
    }
    if (payoutMethod !== "UPI" && payoutMethod !== "BANK") {
      throw new HttpsError(
        "invalid-argument",
        "Supported payout methods are UPI or BANK"
      );
    }
    if (payoutDestination.length < 4) {
      throw new HttpsError(
        "invalid-argument",
        "Valid UPI ID or bank payout reference required"
      );
    }

    const walletRef = db
      .collection("users")
      .doc(uid)
      .collection("wallet")
      .doc("summary");
    const rewardsQuery = db
      .collection("users")
      .doc(uid)
      .collection("creatorRewards")
      .where("status", "==", "available");
    const withdrawalRef = db.collection("withdrawalRequests").doc();
    const txRef = db.collection("rewardTransactions").doc();

    await db.runTransaction(async (tx) => {
      const [walletSnap, availableRewardsSnap] = await Promise.all([
        tx.get(walletRef),
        tx.get(rewardsQuery),
      ]);

      const rewardsSum = availableRewardsSnap.docs.reduce(
        (sum, doc) => sum + Number(doc.data().amountPaise || 0),
        0
      );
      const walletData = walletSnap.exists ? walletSnap.data()! : null;
      const availablePaise = walletData
        ? Number(walletData.availablePaise || 0)
        : rewardsSum;
      const pendingWithdrawalPaise = walletData
        ? Number(walletData.pendingWithdrawalPaise || 0)
        : 0;
      const paidTotalPaise = walletData
        ? Number(walletData.paidTotalPaise || 0)
        : 0;
      const lifetimeEarnedPaise = walletData
        ? Number(walletData.lifetimeEarnedPaise || rewardsSum)
        : rewardsSum;

      if (amountPaise > availablePaise) {
        throw new HttpsError(
          "failed-precondition",
          "Insufficient available wallet balance"
        );
      }

      tx.set(
        walletRef,
        {
          availablePaise: availablePaise - amountPaise,
          pendingWithdrawalPaise: pendingWithdrawalPaise + amountPaise,
          paidTotalPaise,
          lifetimeEarnedPaise,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      tx.create(withdrawalRef, {
        creatorUid: uid,
        amountPaise,
        payoutMethod,
        payoutDestination,
        status: "pending_approval",
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.create(txRef, {
        type: "withdrawal_requested",
        creatorUid: uid,
        reelId: null,
        withdrawalId: withdrawalRef.id,
        amountPaise,
        actorUid: uid,
        note: `${payoutMethod} payout to ${payoutDestination}`,
        createdAt: FieldValue.serverTimestamp(),
      });
    });

    return {
      success: true,
      withdrawalId: withdrawalRef.id,
      message: "Withdrawal request submitted",
    };
  }
);

// ADMIN APPROVES OR REJECTS WITHDRAWAL
export const reviewWithdrawalRequest = onCall(
  { enforceAppCheck: true },
  async (request) => {
    const adminUid = await checkAdmin(request);
    const data = (request.data as Record<string, unknown> | undefined) ?? {};
    const withdrawalId = requireValidDocId(data.withdrawalId, "Withdrawal ID");
    const approve = data.approve === true;
    const reason =
      String(data.reason ?? "Payout verification failed")
        .trim()
        .slice(0, 500) || "Payout verification failed";

    const withdrawalRef = db.collection("withdrawalRequests").doc(withdrawalId);
    const txRef = db.collection("rewardTransactions").doc();

    await db.runTransaction(async (tx) => {
      const wSnap = await tx.get(withdrawalRef);
      if (!wSnap.exists) {
        throw new HttpsError("not-found", "Withdrawal request not found");
      }
      const w = wSnap.data()!;
      if (w.status !== "pending_approval") {
        throw new HttpsError("failed-precondition", "Already processed");
      }

      const creatorUid = String(w.creatorUid);
      const amountPaise = Number(w.amountPaise || 0);
      const walletRef = db
        .collection("users")
        .doc(creatorUid)
        .collection("wallet")
        .doc("summary");
      const rewardsQuery = db
        .collection("users")
        .doc(creatorUid)
        .collection("creatorRewards")
        .where("status", "==", "available");

      const [walletSnap, rewardsSnap] = await Promise.all([
        tx.get(walletRef),
        tx.get(rewardsQuery),
      ]);

      const wallet = walletSnap.exists ? walletSnap.data()! : {};
      const currentAvailable = Number(wallet.availablePaise || 0);
      const currentPending = Number(wallet.pendingWithdrawalPaise || 0);
      const currentPaid = Number(wallet.paidTotalPaise || 0);

      if (approve) {
        tx.set(
          walletRef,
          {
            availablePaise: currentAvailable,
            pendingWithdrawalPaise: Math.max(0, currentPending - amountPaise),
            paidTotalPaise: currentPaid + amountPaise,
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
        tx.update(withdrawalRef, {
          status: "paid",
          reviewedBy: adminUid,
          reviewedAt: FieldValue.serverTimestamp(),
        });

        // Mark settled creatorRewards records as paid when full available balance is cleared
        if (currentAvailable === 0 && Math.max(0, currentPending - amountPaise) === 0) {
          for (const doc of rewardsSnap.docs) {
            tx.update(doc.ref, { status: "paid" });
          }
        }

        tx.create(txRef, {
          type: "withdrawal_paid",
          creatorUid,
          reelId: null,
          withdrawalId,
          amountPaise,
          actorUid: adminUid,
          note: `Paid via ${w.payoutMethod}`,
          createdAt: FieldValue.serverTimestamp(),
        });
      } else {
        tx.set(
          walletRef,
          {
            availablePaise: currentAvailable + amountPaise,
            pendingWithdrawalPaise: Math.max(0, currentPending - amountPaise),
            paidTotalPaise: currentPaid,
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
        tx.update(withdrawalRef, {
          status: "rejected",
          reason,
          reviewedBy: adminUid,
          reviewedAt: FieldValue.serverTimestamp(),
        });
        tx.create(txRef, {
          type: "withdrawal_rejected",
          creatorUid,
          reelId: null,
          withdrawalId,
          amountPaise,
          actorUid: adminUid,
          note: reason,
          createdAt: FieldValue.serverTimestamp(),
        });
      }
    });

    return {
      success: true,
      message: approve ? "Withdrawal marked as paid" : "Withdrawal rejected",
    };
  }
);

// IN-APP ACCOUNT DELETION (Google Play Data Safety compliance)
export const deleteUserAccount = onCall(
  { enforceAppCheck: true },
  async (request) => {
    const uid = checkLogin(request);
    const userRef = db.collection("users").doc(uid);

    const subcollections = [
      "following",
      "blocked",
      "posts",
      "fcmTokens",
      "notifications",
      "likedPosts",
    ];

    for (const sub of subcollections) {
      const snap = await userRef.collection(sub).limit(500).get();
      if (!snap.empty) {
        const batch = db.batch();
        for (const doc of snap.docs) {
          batch.delete(doc.ref);
        }
        await batch.commit();
      }
    }

    await userRef.delete();

    // Remove Firebase Authentication account last so failures remain retryable
    const { getAuth } = await import("firebase-admin/auth");
    await getAuth().deleteUser(uid);

    return {
      success: true,
      message: "Account and personal data deleted.",
    };
  }
);

