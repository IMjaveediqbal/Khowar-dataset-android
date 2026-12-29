import { HttpsError, onCall } from "firebase-functions/v2/https";
import { getApps, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";

if (!getApps().length) initializeApp();
const auth = getAuth();
const db = getFirestore();
const options = { enforceAppCheck: true, maxInstances: 10 };

type PasswordLookup = {
  users?: Array<{ localId?: string; passwordUpdatedAt?: number | string }>;
};

/** Identity Toolkit exposes passwordUpdatedAt; Admin SDK UserRecord does not. */
async function passwordUpdatedAtForRequest(request: any, uid: string): Promise<number> {
  const apiKey = String(request.data?.firebaseApiKey ?? "").trim();
  if (!apiKey || apiKey.length > 256) {
    throw new HttpsError("invalid-argument", "Firebase Web API key is required to verify the password update.");
  }

  const authorization = request.rawRequest?.headers?.authorization;
  const match = typeof authorization === "string" ? authorization.match(/^Bearer\s+(.+)$/i) : null;
  if (!match?.[1]) throw new HttpsError("unauthenticated", "Sign in again before completing account setup.");

  const emulatorHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  const baseUrl = emulatorHost
    ? `http://${emulatorHost}/identitytoolkit.googleapis.com/v1`
    : "https://identitytoolkit.googleapis.com/v1";
  let response: Response;
  try {
    response = await fetch(`${baseUrl}/accounts:lookup?key=${encodeURIComponent(apiKey)}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ idToken: match[1] })
    });
  } catch {
    throw new HttpsError("unavailable", "Could not verify the password update. Try again.");
  }
  if (!response.ok) {
    throw new HttpsError("unauthenticated", "Your sign-in session could not be verified. Sign in again.");
  }

  const result = await response.json() as PasswordLookup;
  const user = result.users?.find(item => item.localId === uid);
  const updatedAt = Number(user?.passwordUpdatedAt ?? 0);
  return Number.isFinite(updatedAt) ? updatedAt : 0;
}

/**
 * Complete the mandatory password change for legacy/bootstrap-created accounts.
 * The user must change the password, then sign in again with the new password.
 * This does not create a new account or grant/modify any role.
 */
export const completeManagedPasswordChange = onCall(options, async request => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in first.");

  const account = await auth.getUser(uid);
  if (account.disabled) throw new HttpsError("permission-denied", "Account disabled.");

  const profileRef = db.collection("users").doc(uid);
  const profileSnap = await profileRef.get();
  const profile = profileSnap.data() ?? {};
  const profilePending = profile.mustChangePassword === true;
  const claimPending = account.customClaims?.mustChangePassword === true;

  if (profile.managedAccount !== true) {
    if (profilePending || claimPending) {
      throw new HttpsError("failed-precondition", "Managed account profile is missing or inconsistent; contact KDA support.");
    }
    return { ok: true, required: false };
  }
  if (!profilePending && !claimPending) return { ok: true, required: false };

  const provisionedAt = Number(profile.provisionedAt ?? 0);
  const passwordUpdatedAt = await passwordUpdatedAtForRequest(request, uid);
  const authTimeSeconds = Number(request.auth?.token?.auth_time ?? 0);
  const authTimeMs = authTimeSeconds * 1000;
  if (
    !Number.isFinite(provisionedAt) || provisionedAt <= 0 ||
    !passwordUpdatedAt || passwordUpdatedAt <= provisionedAt ||
    !Number.isFinite(authTimeSeconds) || authTimeSeconds <= 0 ||
    authTimeMs < passwordUpdatedAt - 1000
  ) {
    throw new HttpsError(
      "failed-precondition",
      "Change the temporary password, then sign in again with the new password before completing account setup."
    );
  }

  const now = Date.now();
  await db.runTransaction(async tx => {
    const current = await tx.get(profileRef);
    const currentData = current.data() ?? {};
    if (!current.exists || currentData.managedAccount !== true) {
      throw new HttpsError("failed-precondition", "Managed account profile is missing; contact KDA support.");
    }
    const alreadyCompleted =
      currentData.mustChangePassword === false &&
      Number(currentData.passwordChangedAt ?? 0) > 0;
    if (!alreadyCompleted) {
      tx.set(profileRef, { mustChangePassword: false, passwordChangedAt: now }, { merge: true });
      tx.set(db.collection("auditLogs").doc(), {
        action: "MANAGED_ACCOUNT_PASSWORD_CHANGED",
        actorUid: uid,
        targetUid: uid,
        createdAt: now
      });
    }
  });

  await auth.setCustomUserClaims(uid, {
    ...account.customClaims,
    managedAccount: true,
    mustChangePassword: false
  });
  return { ok: true, required: false };
});
