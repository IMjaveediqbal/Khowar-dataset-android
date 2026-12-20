# KDA Audio Upload Integrity

## Scope

This change hardens the Android speech-recording upload path. It does not alter image uploads, the Room schema, the Firebase-to-PostgreSQL migration plan, or account/role policy.

## Integrity contract

1. Android calculates SHA-256 and byte size from the recording before the outbox item is persisted.
2. Both values are stored in the existing durable `cloud_outbox.payload`; no Room migration is needed.
3. On every retry, Android recomputes the local file fingerprint when the file is present. A changed local file is never uploaded under the original record ID.
4. When the local file is present, Android uploads those verified bytes even if an object already exists, replacing stale/corrupt remote content at the deterministic path. If the local file is absent, Android can only continue when the remote object exists; the callable must still verify the remote bytes.
5. Before either creating or idempotently acknowledging a speech record, the callable verifies the owner-scoped Storage path, exact content type, byte size, and server-computed SHA-256. Hashing is streamed to avoid buffering a complete recording in memory.
6. Android marks an outbox operation `SYNCED` only when the callable returns `ok: true` and the exact queued record ID.
7. Local recordings are not deleted by this flow. A server acknowledgement is not permission to delete local source audio.

## Failure behavior

- Missing local file and missing remote object: fail and retain the outbox item.
- Changed local file: fail without uploading it.
- Missing, truncated, wrong-size, wrong-type, or hash-mismatched remote object: callable rejects; outbox is not marked `SYNCED`.
- Duplicate retry: the server re-verifies the remote audio before returning the idempotent acknowledgement.
- Wrong or malformed acknowledgement: client does not mark the operation `SYNCED`.

## Validation

- Kotlin unit test covers SHA-256 and byte-size calculation and rejects empty audio.
- Functions unit tests cover chunked-stream hashing and speech payload validation.
- Android Gradle tests and Firebase emulator integration tests must pass in CI before merge.
- Production deployment and live Storage verification are not part of this change.
