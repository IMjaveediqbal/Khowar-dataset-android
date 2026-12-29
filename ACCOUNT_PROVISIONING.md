# Account Provisioning Policy

## Goal

Keep public contribution simple while keeping privileged access controlled, progressive, and auditable. KDA has one identity system shared by its Android app, public website, and separate Admin Panel website.

## Public account

A person registers once and receives the base role:

Register → Canonical KDA account → CONTRIBUTOR → Contributor Platform

- Public registration never offers a role selector.
- Every public self-registration is assigned CONTRIBUTOR by trusted backend logic.
- The account can submit and manage its own contributions.
- The user keeps the same canonical account ID, email/username, and password as privileges change. Existing Firebase UIDs remain linked provider identifiers during migration.
- The client cannot set or modify its own role or contributor level.

## Common identity and sign-in

The target is one canonical KDA account and one credential authority across Android, KD Website, and Admin Panel. The Admin Panel is a separate web application and may present its own sign-in route, but it must authenticate the same existing account through the shared identity/session service. Firebase identities and Website accounts remain in staged migration until explicitly linked; never auto-merge by email alone.

After sign-in, the client obtains trusted authorization state. Promotion becomes effective after a fresh ID token/claims refresh or a new sign-in. The same account and credentials are retained.

## Progressive levels and roles

Contributor progression (for example Level 0, Level 1, Level 2) is separate from security roles. Levels reflect contribution quality and participation; they do not automatically unlock privileged operations. An explicit, audited backend role assignment is required for VALIDATOR, EXPERT, RESEARCHER, MODERATOR, DATA_STEWARD, AUDITOR, or ADMIN.

## Administrative provisioning

- Existing contributor accounts are promoted through the separate Admin Panel.
- ADMIN can assign operational roles: CONTRIBUTOR, VALIDATOR, EXPERT, RESEARCHER, MODERATOR, DATA_STEWARD, and AUDITOR.
- Only SUPER_ADMIN can appoint or change ADMIN accounts.
- SUPER_ADMIN is created through a controlled bootstrap process and cannot be granted by public registration or an ordinary client action.
- Administrators must never know or store a staff member's permanent password. Use shared account recovery; do not create separate staff accounts or passwords.
- A provisioned privileged account with a required password change has no privileged authority until that change is completed.

## Security requirements

1. Public registration always produces CONTRIBUTOR.
2. There is one Firebase identity system and one credential set.
3. The Android app remains contributor-focused; administrative controls live in the separate Admin Panel.
4. Client input cannot select or escalate a role.
5. Backend Functions authorize every provisioning and role-change operation.
6. Role changes require actor authorization, target validation, role-boundary checks, and a meaningful audit reason.
7. Role changes update trusted role data and custom claims and create an immutable audit event.
8. API access is a capability of the same account, not a second login.
9. Role promotion operates on an existing account. Do not create a separate staff account or password.
10. UI restrictions are advisory; Firebase Functions and Firestore rules are authoritative.

## Implementation boundaries

- Shared backend provisioning and role assignment belong in Firebase Cloud Functions.
- The Android app consumes contributor/reviewer capabilities explicitly granted by backend policy, but does not host the Admin Panel or administrator account-management UI.
- The canonical backend is the target authority for identity, roles, permissions, and audit. Firebase Functions/custom claims remain transitional until the migration gates pass.
- The separate Admin Panel web application owns administrator-facing user search, promotion, demotion, audit, and dataset-governance interfaces.
- The Admin Panel calls shared trusted backend functions; it does not write roles, custom claims, audit records, or protected dataset state directly.

## Initial Super Admin bootstrap

The first SUPER_ADMIN is established only by a trusted operator using the Firebase Admin SDK.
There is intentionally no callable endpoint, public registration option, Android screen, or
ordinary Admin Panel action that can grant SUPER_ADMIN.

1. Register the intended person through the normal public flow and verify their email.
2. Confirm the account is enabled and its existing `users/{uid}` profile has role
   `CONTRIBUTOR`.
3. From a trusted operator environment with Application Default Credentials and narrowly
   scoped Firebase Admin permissions, run a reviewed one-time script equivalent to:

```ts
const account = await auth.getUser(uid);
const profileRef = db.collection("users").doc(uid);
const profile = await profileRef.get();

if (account.disabled || !account.emailVerified || !profile.exists ||
    profile.data()?.role !== "CONTRIBUTOR") {
  throw new Error("Bootstrap target is not an eligible verified contributor.");
}

// Auth is updated first. Until the profile update completes, the role mismatch
// causes Firestore and Storage rules to deny privileged access.
await auth.setCustomUserClaims(uid, {
  ...(account.customClaims ?? {}),
  role: "SUPER_ADMIN"
});

await db.runTransaction(async tx => {
  const current = await tx.get(profileRef);
  if (current.data()?.role !== "CONTRIBUTOR") {
    throw new Error("Target role changed; stop and reconcile manually.");
  }
  const now = Date.now();
  tx.set(profileRef, {
    role: "SUPER_ADMIN",
    roleUpdatedBy: "BOOTSTRAP",
    roleUpdatedAt: now
  }, { merge: true });
  tx.set(db.collection("auditLogs").doc(), {
    action: "INITIAL_SUPER_ADMIN_BOOTSTRAP",
    actorUid: "BOOTSTRAP",
    targetUid: uid,
    previousRole: "CONTRIBUTOR",
    newRole: "SUPER_ADMIN",
    reason: "Controlled one-time bootstrap using a verified existing KDA account.",
    createdAt: now
  });
});
```

4. Record the operation in the restricted operations log and have the target sign out and
   sign in again to refresh the ID token.

Auth custom claims and Firestore cannot participate in one cross-service transaction. The
temporary mismatch is deliberately fail-closed by the rules. If the Firestore transaction
fails after the claim update, do not grant access through a client or weaken the rules.
Reconcile both trusted records through an authorized operator, record the repair in the audit
log, and only then allow sign-in. Never commit service-account keys or credentials.


## Role-change failure recovery

Firebase Auth custom claims and Firestore profile documents do not share a cross-service transaction. During the Firebase transition, a partial role update can therefore leave the two trusted records inconsistent. KDA deliberately fails closed: a mismatched role claim/profile must not grant privileged access.

If a role-change operation reports a synchronization failure:
1. Do not retry blindly and do not weaken Firestore or Storage rules.
2. An authorized operator must inspect the target Auth custom claims, Firestore profile, and corresponding role-change audit event.
3. Confirm the intended role change with the authorized actor and its recorded reason.
4. Reconcile the Auth claim and Firestore profile to the same role using a trusted Admin SDK environment.
5. Record the repair as a separate immutable audit event, including operator, target, previous values, final role, reason, and timestamp.
6. Require the target to refresh their ID token or sign in again, then verify the effective role.

Promotion must also be blocked when either the Auth custom claims or Firestore profile indicates that a mandatory password change is pending.


## Mandatory password-change completion

A managed account must complete the following sequence before privileged access is enabled:

1. Reauthenticate with the current temporary password when the Firebase client requires a recent sign-in.
2. Change the password using the Firebase Authentication client SDK.
3. Sign out and sign in again using the new password. The fresh ID token must have an authentication time after Firebase's token-revocation boundary.
4. Call the `completeManagedPasswordChange` callable using that fresh authenticated session, passing the Firebase project's public Web API key as `firebaseApiKey`.

The callable uses the signed-in user's ID token with Identity Toolkit `accounts:lookup` to read the authoritative `passwordUpdatedAt` timestamp, then checks that it is later than the account's `provisionedAt` timestamp and that the signed ID token's `auth_time` is after the password update. The Firebase Web API key is public client configuration, not a service-account credential. The callable does not rely on `passwordUpdatedAt` being present on the Admin SDK `UserRecord`. The Firestore profile and Auth custom claim are cleared only after those checks pass. If one cross-service write fails, retry the callable; the profile/audit operation is idempotent and the remaining pending claim continues to deny privileged access.
