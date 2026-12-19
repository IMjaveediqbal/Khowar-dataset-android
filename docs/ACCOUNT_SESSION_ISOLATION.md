# Account Session Isolation

## Risk addressed

Authentication callbacks and Firebase requests are asynchronous. A result started for account A can complete after account B signs in or after the user signs out. Applying stale results can expose the wrong profile, trigger work under the wrong session, or delete another contributor's local data.

## Implemented safeguards

- Account-bound asynchronous results compare their captured Firebase UID with the currently active UID before updating session state.
- The authentication listener loads the trusted role only after verifying that the captured account is still active.
- Profile registration verifies the account both after the remote profile request and after the local database write.
- Governance-cache pruning checks the expected auth UID inside the Room transaction. A delayed sign-out cleanup is rejected if another account is now active.
- Signing in no longer purges private contribution records owned by other local users. Those records remain associated with their contributor UID and can be resumed by the original account.
- The sync worker checks the active UID before and after media and dataset network operations. If the session changes, it stops without marking the previous account's operation as synchronized or failed. Outbox state transitions use a conditional Room update keyed by both operation key and owner UID; the worker skips upload if it cannot claim exactly one row owned by the active account. New outbox primary keys are namespaced as `uid/collection/recordId`, preventing two accounts with the same record ID from replacing one another. Remote-record conflict checks query by owner UID, collection, and record ID, so legacy rows with the older key format remain discoverable.
- Each new dataset submission includes the UID captured by the outbox operation. The callable verifies it against the authenticated UID and rejects mismatches, closing the small race between a client-side session check and Firebase token use. The field is optional for older clients to preserve backward compatibility.
- Media metadata lookup treats only `object-not-found` as permission to upload a new object. Authentication, authorization, quota, and transient storage errors are propagated for retry instead of being mistaken for missing media. Unit tests cover the classification.
- Governance synchronization rechecks the active UID before writing user, validation, audit, or moderation cache entries. Governance-cache pruning and the sync worker share the same mutex, so cache cleanup cannot race a previous session's background writes. The moderation-cache replacement transaction also checks the UID before deleting or inserting rows.
- Administrator navigation is not applied after a stale sign-in result.

## Verification

Unit tests cover same-account acceptance, previous-account rejection, sign-out rejection, and protection of a newly signed-in account from delayed signed-out cleanup. These tests validate UID comparison only; they do not prove that a UID check and a subsequent Room write are atomic.

## Known limitation / merge gate

`AccountSessionGuard` is a predicate, not a session lock or generation-based lease. A session can theoretically change immediately after a successful check and before a following local database write. The callable's `expectedUid` check protects the server submission from a Firebase token/account mismatch, but it does not make every local cache write atomic with the auth session. Do not treat the current unit tests as proof that all account-switch races are closed. Before removing this gate, add deterministic tests around delayed Room writes and auth transitions, then make session-sensitive local writes conditional/serialized so stale work cannot commit after a session change.

## Follow-up test plan

1. Sign in as A, queue text and media contributions, then sign in as B before sync starts.
2. Switch from A to B while a media metadata lookup or upload is in progress.
3. Sign out while profile loading or role lookup is in progress.
4. Trigger sign-out cleanup, then immediately sign in as B.
5. Confirm that each account sees only its own private submissions and outbox operations.
6. Sign back in as A and verify that A's pending records and local media remain available.
7. Pause a governance/profile operation after its final UID check, switch A to B, then release the operation; verify that no A-scoped result is applied to B's visible session and no B cache is pruned.
8. Pause a worker immediately before each Room status/cache write, switch accounts, then release it; verify that stale work cannot overwrite the new session's local state.
9. Repeat the above with process recreation and WorkManager rescheduling, not only an in-process account switch.

No production data, Firebase rules, or deployment configuration is changed by this patch.
