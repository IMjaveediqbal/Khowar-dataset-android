# Firebase role-state reconciliation

The Firebase Auth custom claim and Firestore `users/{uid}.role` must agree. Firestore and Storage rules deliberately fail closed when they disagree.

## Operator workflow

1. Verify the intended role against an independently approved administrative record. Never decide that Auth or Firestore is automatically correct.
2. Run a read-only report:

   `node functions/scripts/reconcile-role-state.cjs --project <project-id> --uid <uid> --expected-role <ROLE>`

3. Confirm the account identity and expected role with the authorized administrator.
4. If approved, run with `--apply`. The script requires typing the exact Firebase project ID before any write.
5. Confirm the emitted report shows both role sources consistent and inspect the `ROLE_STATE_RECONCILED` audit event.

## Safety properties

- Run this utility only during a controlled maintenance window when no other administrator or automation is changing the target user's role. The Auth and Firestore writes are sequential, not one atomic cross-service transaction; concurrent role changes can overwrite one another. Verify no role-management operation is in progress before applying, and re-check the final Auth claim, Firestore profile, and audit event afterward.

- Dry-run is the default and performs no writes.
- Apply requires a target UID, explicit expected role, and project-ID confirmation.
- Disabled, unverified, missing-profile, invalid-role, and password-change-pending accounts are refused.
- Unrelated Auth custom claims are preserved.
- Auth is updated before Firestore. During the brief mismatch window, privileged access remains denied by the security rules.
- If the Firestore update fails after the Auth update, rerun the same explicitly approved command after checking the target and expected role. The operation is safe to retry.
- The tool does not create profiles, infer intended roles, grant SUPER_ADMIN automatically, or bypass audit logging.

Use only from a trusted operator environment with Firebase Admin credentials for the explicitly selected project. Never expose service-account credentials to clients or commit them to the repository.
