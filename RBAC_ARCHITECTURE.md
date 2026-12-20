# Khowar Dataset Identity and RBAC Architecture

## Product architecture

**One person = one account = one credential identity.**

KDA Android, KD Website, and KDA Admin Panel use the same canonical person identity. A user keeps the same account ID, username/email, and password after promotion.

- **KDA Android:** contributor-first mobile app; offline capture and sync remain its primary responsibilities. Promoted Validator/Expert/Researcher capabilities may be exposed where the mobile workflow needs them.
- **KD Website:** public website, one public registration/sign-in experience, and contributor-facing workflows.
- **KDA Admin Panel:** completely separate website application and deployment, maintained in the Kd-admin-panel repository. It is not an Admin screen, hidden route, or separate login identity inside Android.
- **Canonical backend:** authoritative identity, roles, permissions, dataset, audit, and API. Firebase callable functions are the current transitional enforcement layer; the PostgreSQL-backed canonical API is the approved target. Do not create parallel sources of truth or perform a big-bang migration.

Each web application may issue its own secure, host-only session. Those sessions represent the same person identity; they are not separate accounts or passwords. Cross-application SSO must use a trusted identity authority and authorization-code + PKCE. Never share cookies across domains, pass passwords between apps, or expose bearer tokens to browser storage.

## Security model

RBAC is deny-by-default and enforced in layers:

1. Client UX hides unavailable actions and routes users to permitted experiences. It is advisory only.
2. Trusted backend services resolve the current role and permissions and enforce every privileged operation.
3. Database rules prevent direct client writes to protected dataset, role, audit, and release records. Trusted backend operations perform privileged mutations and append audit events.

## Authentication and public registration

- There is one public registration flow and one common sign-in experience.
- Public registration never asks the user to choose a role.
- Every newly registered account starts as CONTRIBUTOR with contributorLevel = 0.
- Public users cannot self-escalate or create staff accounts.
- A promoted user signs in with the exact same account and password.
- On login, session renewal, or explicit permission refresh, clients retrieve the current trusted role and permission set.
- Promotion does not require a new account, a new username, or a new password.
- ADMIN and SUPER_ADMIN accounts are not created through public registration. The initial SUPER_ADMIN is provisioned only through controlled system bootstrap.

## Contributor level versus authorization role

These are separate fields with different purposes.

- contributorLevel is a progress/achievement indicator. It starts at 0 and may increase according to transparent, server-calculated contribution metrics such as approved submissions, review quality, and sustained activity.
- role is an authorization assignment. It is granted only by an authorized administrator and determines capabilities.
- Reaching a higher contributorLevel never automatically grants validation, expert verification, research, moderation, audit, or administrative permissions.
- Initial implementation uses one primary role per account. Permissions are derived server-side from that role. Multi-role assignment is deferred until justified by a concrete use case.

Example: a contributor can reach Level 4 and remain a CONTRIBUTOR. A different contributor can be promoted to VALIDATOR while remaining at Level 1.

## Roles

- VISITOR — unauthenticated/public read-only state; not a registered account role.
- CONTRIBUTOR — Level 0 default; submit and manage own contributions.
- VALIDATOR — peer validation and quality review.
- EXPERT — linguistic and cultural verification.
- RESEARCHER — approved research-ready dataset and API access.
- MODERATOR — community safety, reports, and moderation.
- DATA_STEWARD — metadata, data quality, and governance.
- AUDITOR — read-only audit history and oversight.
- ADMIN — operational administration, contributor promotion, and permitted dataset governance.
- SUPER_ADMIN — administrator lifecycle and system-wide security governance.

## Permission matrix

| Permission | Allowed roles |
|---|---|
| CONTRIBUTE | CONTRIBUTOR, VALIDATOR, EXPERT, RESEARCHER, MODERATOR, ADMIN, SUPER_ADMIN |
| VALIDATE | VALIDATOR, EXPERT, ADMIN, SUPER_ADMIN |
| EXPERT_VERIFY | EXPERT, ADMIN, SUPER_ADMIN |
| RESEARCH_ACCESS / API key generation | RESEARCHER, ADMIN, SUPER_ADMIN |
| MODERATE | MODERATOR, ADMIN, SUPER_ADMIN |
| MANAGE_USERS / role promotion | ADMIN, SUPER_ADMIN |
| MANAGE_DATASET / RELEASE_DATASET | ADMIN, SUPER_ADMIN |
| VIEW_AUDIT_LOGS | AUDITOR, ADMIN, SUPER_ADMIN |

## Promotion and authority boundaries

- ADMIN may promote or demote existing contributors to VALIDATOR, EXPERT, RESEARCHER, MODERATOR, DATA_STEWARD, and AUDITOR.
- SUPER_ADMIN may perform those promotions and appoint or revoke operational ADMIN accounts.
- ADMIN cannot modify ADMIN or SUPER_ADMIN accounts and cannot grant ADMIN or SUPER_ADMIN.
- SUPER_ADMIN is bootstrap-only for initial root creation. No client application can grant SUPER_ADMIN.
- Promotion changes the existing user's role; it must not create a new staff account.
- Every role change requires a meaningful reason and an append-only audit event containing actor, target, previous role, new role, timestamp, request ID, and outcome.
- No self-promotion, self-validation, or self-expert-verification.
- Role revocation/demotion must take effect server-side even if a client still displays stale UI.

## Admin Panel boundary

The KDA Admin Panel is a separate web application in https://github.com/IMjaveediqbal/Kd-admin-panel.

It provides contributor management, promotion/demotion, review governance, moderation oversight, dataset release management, and audit access according to the permission matrix.

The Admin Panel must use a trusted server-side session adapter and the canonical backend API. It must never connect directly to Firestore, PostgreSQL, or object storage. Android must not contain the Admin Panel or a separate administrator login.

## Trusted role resolution

During the Firebase transition, Firebase Auth custom claims are the primary trusted role source; the protected users/{uid}.role document is the fallback when a valid role claim is absent. A role claim is validated against the allow-listed role set. Unknown or malformed roles fail closed to CONTRIBUTOR.

The profile save path must never let user-supplied profile fields set or overwrite role or contributorLevel. The backend initializes contributorLevel to 0 and changes it only through trusted progression logic.

When role changes are written to both custom claims and the protected user document, the update path must be retry-safe and audited. Clients refresh their token/session after a role change. The canonical backend will own role state after the approved migration gates pass.

## API access

API access uses the same authenticated identity. By default, API key generation is available to RESEARCHER, ADMIN, and SUPER_ADMIN. Keys must be revocable, rate-limited, scoped, and hashed at rest. API keys are not a second user login.

## Dataset lifecycle

RAW → QUALITY_CHECKED → COMMUNITY_VERIFIED → EXPERT_VERIFIED → RESEARCH_READY → RELEASED

The server validates transitions, role authority, ownership/self-review restrictions, moderation holds, approval state, provenance, licensing, confidence, and release authority.

## Governance

- Deny by default.
- No self-escalation.
- No self-validation or self-expert-verification.
- No direct client authorization of release.
- Privileged actions are audited.
- UI RBAC is advisory; backend RBAC is authoritative.
- Research release follows research-readiness and expert-verification governance.
- Never delete local audio until server verification and local sync confirmation.
