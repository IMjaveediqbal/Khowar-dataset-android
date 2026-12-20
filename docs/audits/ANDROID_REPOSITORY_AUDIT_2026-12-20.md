# KDA Android Repository Audit — Initial Baseline

- **Date:** 2026-12-20
- **Repository:** `IMjaveediqbal/Khowar-detaset-android-`
- **Audited ref:** `main`
- **Audited HEAD:** `aa8ee8f433b6d47d639003add958fd8a76636096`
- **Audit branch:** `audit/android-baseline-2026-12-20`
- **Status:** Initial static inspection; runtime tests and full source-tree review remain pending.

## 1. Executive summary

The Android repository is materially more advanced than a blank MVP. It already contains a Kotlin/Jetpack Compose application, Room local persistence, Firebase Authentication/Firestore/Storage/Cloud Functions integration, a durable local outbox, WorkManager-based synchronisation, role-aware governance screens, moderation/research-release workflows, and GitHub Actions checks.

The immediate priority is therefore **verification and architecture reconciliation**, not replacing the existing app or changing its MVVM architecture.

## 2. Verified repository baseline

| Area | Evidence observed |
|---|---|
| Android application | Single Gradle module `:app`; Kotlin/Compose; namespace `com.example`; application ID `com.aistudio.khowardataset.vblzpq`; compile/target SDK 36; version 1.1.0. |
| Local persistence | Room database `khowar_dataset.db`; schema version 3; migrations 1→2 and 2→3; exported schema enabled. |
| Local upload queue | `cloud_outbox` table with owner, collection, record ID, payload, state, error and update time. |
| Background sync | `DatasetSyncWorker` uses WorkManager, a connected-network constraint, periodic scheduling, immediate work and exponential retry. |
| Backend | Firebase Authentication, Firestore, Storage and callable Functions are integrated. Firebase is optional for the offline shell. |
| Governance | Server-side role checks, audited role changes, moderation reports, dataset stages and draft release workflow are documented and partly implemented. |
| CI | Android build/lint/unit tests, Functions build/policy tests and Firebase emulator integration tests are configured. |
| Runtime requirements | README specifies JDK 21, Android SDK 36 and Node.js 24 for Functions. |

## 3. Files inspected

- `README.md`
- `IMPLEMENTATION_NOTES.md`
- `settings.gradle.kts`
- `app/build.gradle.kts`
- `gradle/libs.versions.toml`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/example/KhowarApplication.kt`
- `app/src/main/java/com/example/data/local/AppDatabase.kt`
- `app/src/main/java/com/example/data/local/Daos.kt`
- `app/src/main/java/com/example/data/remote/DatasetSyncWorker.kt`
- `functions/package.json`
- `firebase.json`
- `firestore.rules`
- `storage.rules`
- `RBAC_ARCHITECTURE.md`
- `.github/workflows/android-ci.yml`

This is a targeted first-pass review, not yet a complete line-by-line audit of every source file.

## 4. Positive findings

1. **Offline-first foundation exists.** Room is the local source for app workflows, and submissions are represented in a durable outbox.
2. **Submission transaction design is documented.** The project notes describe saving the record, consent, audit entry and upload operation together.
3. **Background work is durable.** WorkManager schedules periodic and immediate synchronisation with network constraints and retry backoff.
4. **Role enforcement is not intended to rely on UI alone.** Callable Functions and Firebase rules are part of the security boundary.
5. **Governance is considered.** Moderation, audit history, research eligibility and release snapshots are represented in the current design.
6. **CI is broad.** The workflow includes Android checks, Functions checks and emulator integration tests.
7. **The project explicitly avoids fake AI claims.** README and implementation notes distinguish heuristic suggestions from a trained Khowar model and identify research work that is not yet delivered.

## 5. Initial risks and follow-up checks

### R-01 — Role vocabulary and policy drift

The role list in `RBAC_ARCHITECTURE.md` does not fully match role names referenced by `firestore.rules` and `storage.rules`. For example, the rules refer to `DATA_STEWARD` and `AUDITOR`, while the architecture document's role list does not define them. Permission lists also differ between the rules files.

**Required action:** Build one canonical role/permission matrix, compare it against Android policy code, callable Functions, Firestore rules and Storage rules, then update tests and documentation together. Do not change permissions until the intended policy is confirmed.

### R-02 — Upload integrity and acknowledgement semantics need end-to-end proof

The inspected `DatasetSyncWorker` checks whether a remote media object exists and then submits record metadata through a callable Function. The inspected worker does not itself calculate or compare a content hash. The complete server-side submission path must be inspected before concluding whether integrity verification is already performed elsewhere.

**Deeper trace completed:** The client checks that a local media file exists and is non-empty before upload. If a Storage object already exists, it skips uploading it. The callable backend checks that the expected owner-scoped object exists and that its content type has the expected audio/image prefix. The backend also computes a SHA-256 fingerprint of the selected record metadata, but this is **not** a checksum of the uploaded media bytes. The callable returns `{ ok: true, id }`; the client currently treats any successful callable response as success and does not compare the returned ID with the queued record ID. No local-audio deletion call was found in the inspected sync worker/repository paths.

**Required action:** Add a verified media integrity contract: expected byte size and a cryptographic media checksum captured locally, verified against trusted Storage object metadata/server-side data, plus a response-ID check before marking the outbox row `SYNCED`. Ensure an already-existing remote object is verified against the queued local media rather than accepted on existence alone. Preserve the rule that local media is never deleted before server verification and durable client acknowledgement. Add tests for corrupt/stale remote objects, interrupted uploads, retries and duplicate submissions.

### R-03 — Sync state model is simpler than the target roadmap

The current worker writes states including `UPLOADING`, `SYNCED` and `FAILED`; the roadmap's desired lifecycle also includes explicit states such as `LOCAL_ONLY`, `QUEUED` and `CONFLICT`.

**Required action:** Inspect all outbox producers, UI status mapping and server conflict behavior before deciding whether the current model needs a safe additive migration. Do not rename persisted states without a migration and compatibility plan.

### R-04 — Admin product boundary needs reconciliation

The Android README describes Governance & Admin screens inside the Android application. The wider KDA plan also calls for a separate Admin Panel application/repository.

**Required action:** Locate and audit the separate Admin Panel repository and define the boundary between mobile governance features and full web administration. Avoid duplicating authority or business rules.

### R-05 — Runtime verification not performed in this audit

This review used repository file inspection. It did not execute Gradle, Android emulator tests, Firebase emulators, or a production deployment.

**Required action:** Run the documented CI-equivalent checks in a controlled development environment and capture actual results before declaring the baseline fully verified.

## 6. Data-safety invariant

**Never delete local audio until the server has verified the uploaded object and the client has durably confirmed the server receipt.**

A timeout, cancellation, process death, missing response or uncertain upload state must not be interpreted as successful synchronisation. The audit did not identify a local-audio deletion operation in the inspected worker; all cleanup paths must still be reviewed before approving sync changes.

## 7. Recommended next sequence

1. Complete the source-level trace of the Android outbox and all six collection submission paths.
2. Inspect the callable Function implementation and prove server-side media/record acknowledgement behavior.
3. Reconcile role names and permissions across app, Functions, Firestore and Storage.
4. Inspect Room schema exports and migration tests.
5. Run Android and Functions CI-equivalent tests.
6. Audit the separate Admin Panel and KD Website repositories.
7. Publish a dependency-aware, verified task register before implementation changes.

## 8. Audit conclusion

**Do not rewrite the Android app.** Preserve Kotlin, Jetpack Compose, MVVM, Room and the existing offline-first direction. The next engineering work should focus on proving data integrity, synchronisation safety, role-policy consistency and cross-application boundaries.

This report is an initial baseline and must be amended as deeper inspection and test evidence become available.
