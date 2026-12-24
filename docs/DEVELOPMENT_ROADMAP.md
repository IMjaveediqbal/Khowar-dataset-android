# KDA Engineering Roadmap

**Project:** Khowar Dataset Android (KDA)  
**Status:** Active development  
**Architecture baseline:** Kotlin, Jetpack Compose, MVVM, Room, WorkManager and Firebase  
**Last reviewed:** 2026-12-20

## 1. Product objective

Build a reliable, privacy-conscious, offline-first platform for collecting, reviewing, governing and preparing authentic Khowar language data for research and future language technologies.

KDA must preserve contributor trust and source data. Collection quality, consent, provenance, security and recoverability take priority over feature count.

## 2. Architecture decisions

These are the current project constraints. A change requires a documented Architecture Decision Record (ADR) and review before implementation.

- **Android:** retain MVVM; keep UI, ViewModels, repositories, local persistence and remote services separated.
- **Offline-first:** Room is the local working store. WorkManager performs durable background synchronization.
- **Backend authority:** Firebase Authentication, callable Functions, Firestore and Storage enforce identity, permissions, validation and lifecycle transitions. Client-side visibility is not a security boundary.
- **Media safety:** never delete a local audio/image source until the server has acknowledged the upload, the record metadata is confirmed, and local sync state is durably committed.
- **Idempotency:** retries must not create duplicate records or duplicate media.
- **Account isolation:** user-owned local records and queued work must never leak across account changes.
- **Governance:** consent, provenance, audit history, moderation and role separation are required parts of the data lifecycle.
- **Project boundaries:** Android app, Admin Panel and public website remain separate applications/codebases. They integrate through the shared, documented backend contract.
- **AI boundary:** KDA collects and governs data; a trained ASR/TTS/model service is a separate deliverable and must not be represented as available until built and evaluated.

## 3. Delivery phases and priorities

Work is ordered by risk reduction and dependency, not by visual prominence.

### Phase 0 — Engineering baseline and release safety

**Priority: P0 · Current**

- Restore a reproducible Android and Firebase CI pipeline.
- Make pull-request checks required before merge where repository settings permit.
- Document local setup, test commands, secrets handling and development Firebase project requirements.
- Keep production deployment disabled until explicitly configured and protected by environment approval.
- Maintain a traceable branch, commit and pull request for every change.

**Exit criteria:** clean CI on the pull request; no secrets committed; documented build and test procedure; no unreviewed production deployment.

### Phase 1 — Offline data integrity and synchronization

**Priority: P0 · Next**

- Verify the outbox state machine, retry classification and permanent-failure handling.
- Test interrupted uploads, app restarts, network loss, duplicate retries and server acknowledgement.
- Verify metadata and media are reconciled without accidental re-upload.
- Verify sign-out/account switching cancels or isolates in-flight work and private local data.
- Verify consent withdrawal, tombstones and conflict handling.
- Preserve local media until remote verification and durable local sync confirmation.

**Exit criteria:** automated tests cover retry/idempotency and account boundaries; two-device tests confirm no data loss, duplication or cross-account exposure.

### Phase 2 — Collection quality and contributor workflows

**Priority: P1**

- Validate all six collection types: lexicon, sentences, speech, stories, knowledge and images.
- Add automated validation for required fields, Unicode, duplicates, dialect metadata, consent and media metadata.
- Make recording/upload progress, failure recovery and contributor guidance clear.
- Add UI tests for the critical contribution and review journeys.

**Exit criteria:** each contribution type has validation and workflow tests; errors are actionable; incomplete or unconsented data cannot enter an approved release.

### Phase 3 — Governance, review and research readiness

**Priority: P1**

- Verify server-side authorization for every privileged operation.
- Verify separation of contributor, validator, expert, moderator, researcher and administrator duties.
- Test moderation, consent withdrawal, audit history and dataset lifecycle transitions.
- Add repeatable dataset sampling, quality reports, data cards and release manifests.
- Ensure research exports contain only eligible, consented and approved data.

**Exit criteria:** backend policy/integration tests cover critical permissions and transitions; a release can be reproduced from a versioned manifest and audit trail.

### Phase 4 — Shared backend integrations

**Priority: P2**

- Publish and version the backend API/data contract.
- Integrate the separate Admin Panel using server-authoritative permissions.
- Integrate the public website using explicitly public/released data only.
- Add contract tests so app, Admin Panel and website remain compatible.
- Keep migrations backward-compatible or provide a tested migration plan.

**Exit criteria:** all clients use documented contracts; authorization is tested at the backend; a staging environment validates end-to-end flows.

### Phase 5 — Khowar AI dataset readiness

**Priority: P2 · Research track**

- Establish native-speaker reviewed text normalization and annotation guidance.
- Establish audio recording, speaker consent, metadata and archival standards.
- Create speaker-disjoint train/validation/test split tooling.
- Define ASR and TTS evaluation datasets and human review protocols.
- Produce dataset cards, licensing/consent summaries and reproducible release snapshots.

**Exit criteria:** a research dataset is versioned, traceable, consent-checked, quality-assessed and accompanied by evaluation protocols. Model performance claims require measured results.

## 4. Current work queue

The initial engineering queue is:

1. Resolve the current Android CI plugin-resolution failure and obtain a green CI run.
2. Verify the media metadata lookup change in the open synchronization pull request.
3. Audit outbox retry classification and prevent permanent failures from retrying indefinitely.
4. Test account switching, sign-out and private Room data isolation.
5. Test media playback/upload lifecycle and recovery.
6. Add automated UI coverage for all six contribution workflows.
7. Review the existing open GitHub issues, remove duplicates, and label by priority, component and risk before expanding scope.

Existing GitHub issues remain the source of truth for individual tasks. This roadmap sets order and exit criteria; it does not silently close or replace issue reports.

## 5. Definition of Done

A task is complete only when all applicable items are satisfied:

- Scope and acceptance criteria are recorded in a GitHub issue or pull request.
- The implementation is isolated on a descriptive branch.
- Changes are minimal, reviewed and consistent with the architecture decisions above.
- Unit, integration, security/policy or UI tests are added or updated as appropriate.
- Relevant CI checks pass; failures are investigated rather than waived.
- Data migrations and backward compatibility are considered.
- No credentials, personal contributor data or production data are committed to source control.
- Documentation and operational instructions are updated.
- The pull request explains behavior changes, risks, test evidence and rollout/rollback considerations.
- Merge and deployment happen only after the required checks and approvals.

## 6. Branch and pull-request convention

- Branches: `fix/<area>-<short-description>`, `feat/<area>-<short-description>`, `docs/<short-description>`, `test/<area>-<short-description>`.
- Commits: imperative, focused messages (for example, `Fix media sync metadata error handling`).
- Pull requests: one coherent concern, linked issue, explicit test evidence and risk notes.
- Do not commit directly to `main` for ordinary feature or bug-fix work.
- Do not merge a pull request with failing or pending required checks.
- Do not deploy Firebase or modify production data as part of routine code changes.

## 7. Environments and secrets

- Use a dedicated Firebase development project for development and emulator testing.
- Keep staging and production separated from local development.
- Store credentials in local ignored files or approved GitHub environment secrets.
- Never request or place service-account keys, keystores, debug tokens or contributor exports in commits.
- Production deployment must be explicitly enabled and protected by environment approvals.

## 8. Risks requiring continuous attention

| Risk | Required control |
|---|---|
| Local media loss | Preserve source until remote verification and durable sync confirmation |
| Duplicate submissions | Stable IDs, idempotent server operations and retry tests |
| Cross-account data exposure | UID-scoped queries, sign-out cleanup and account-switch tests |
| Unauthorized role/action | Server-side claims, policy checks and audit records |
| Invalid or withdrawn consent | Consent checks at submission, review, export and release |
| Poor dataset quality | Automated checks plus qualified human review |
| Client/backend drift | Versioned contracts, emulator tests and staged rollout |
| False AI capability claims | Report measured evaluations only |

---

**Working rule:** protect data first, prove correctness with tests, then expand functionality.

## 9. Outbox failure lifecycle

- Record an attempt count, last-attempt timestamp and machine-readable error code for every upload operation.
- Retry transient failures using WorkManager exponential backoff, with an eight-attempt ceiling.
- Stop automatic retries for invalid local data and authorization failures; surface these as `NEEDS_USER_ACTION` in the profile sync panel.
- Keep the original Room record, payload and media available while an operation needs user action. A retry must be scoped to the authenticated owner UID and must reset the attempt counter only after an explicit user action.
- Test permanent failures, transient failures, retry exhaustion and recovery after correction. Do not describe retry behavior as complete until migration and worker lifecycle tests are in CI.
