import { onCall, HttpsError } from "firebase-functions/v2/https";
import { getApps, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { roles, Role, validateProfile } from "./policy";

if (!getApps().length) initializeApp();
const auth = getAuth();
const db = getFirestore();
const options = { enforceAppCheck: true, maxInstances: 10 };

export const saveProfileDetails = onCall(options, async request => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in first.");

  const account = await auth.getUser(uid);
  if (account.disabled || !account.email) throw new HttpsError("permission-denied", "Use an active email/password account.");

  const checked = validateProfile(request.data, true);
  if ("error" in checked) throw new HttpsError("invalid-argument", checked.error);
  const { displayName, username, region, bio } = checked.fields;

  const ref = db.collection("users").doc(uid);
  const result = await db.runTransaction(async tx => {
    const existing = await tx.get(ref);
    const data = existing.data() ?? {};
    const claimedRole = account.customClaims?.role;
    const role: Role = (typeof data.role === "string" && roles.includes(data.role as Role))
      ? data.role as Role
      : (account.customClaims?.managedAccount === true && typeof claimedRole === "string" && roles.includes(claimedRole as Role)
        ? claimedRole as Role
        : "CONTRIBUTOR");
    const now = Date.now();
    const profile = {
      id: uid,
      email: account.email,
      displayName,
      username,
      region,
      bio,
      role,
      updatedAt: now
    };
    tx.set(ref, profile, { merge: true });
    return profile;
  });

  return result;
});
