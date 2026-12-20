import { HttpsError, onCall } from "firebase-functions/v2/https";
import { getApps, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";

if (!getApps().length) initializeApp();
const auth = getAuth();
const db = getFirestore();
const options = { enforceAppCheck: true, maxInstances: 10 };

/**
 * Complete the mandatory password change for legacy/bootstrap-created accounts.
 * This does not create a new account or grant/modify any role.
 */
export const completeManagedPasswordChange = onCall(options, async request => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in first.");
  const account = await auth.getUser(uid);
  if (account.disabled) throw new HttpsError("permission-denied", "Account disabled.");
  const profileRef = db.collection("users").doc(uid);
  const profile = await profileRef.get();
  if (profile.data()?.managedAccount !== true || profile.data()?.mustChangePassword !== true) {
    return { ok: true, required: false };
  }

  const provisionedAt = Number(profile.data()?.provisionedAt ?? 0);
  // Identity Toolkit returns this field even though the Admin SDK UserRecord
  // type does not currently expose it.
  const passwordUpdatedAt = Number(
    (account as unknown as { passwordUpdatedAt?: number | string }).passwordUpdatedAt ?? 0
  );
  if (!provisionedAt || !passwordUpdatedAt || passwordUpdatedAt <= provisionedAt) {
    throw new HttpsError(
      "failed-precondition",
      "Change the temporary password before completing account setup."
    );
  }

  const now = Date.now();
  await db.runTransaction(async tx => {
    const current = await tx.get(profileRef);
    if (current.data()?.mustChangePassword !== true) return;
    tx.set(profileRef, { mustChangePassword: false, passwordChangedAt: now }, { merge: true });
    tx.set(db.collection("auditLogs").doc(), {
      action: "MANAGED_ACCOUNT_PASSWORD_CHANGED",
      actorUid: uid,
      targetUid: uid,
      createdAt: now
    });
  });
  await auth.setCustomUserClaims(uid, {
    ...account.customClaims,
    managedAccount: true,
    mustChangePassword: false
  });
  return { ok: true, required: false };
});
