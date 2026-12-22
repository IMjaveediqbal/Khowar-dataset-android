# KDA Admin Panel — Web Application Architecture

## Purpose

The KDA Admin Panel is a standalone web application for trusted administrators and operational staff. It is separate from the KDA Android Contributor Platform and the public contributor website.

It uses the shared canonical identity/session service and canonical HTTPS API. It does not create a second user directory, separate staff passwords, or duplicate role records. Firebase remains transitional until migration gates pass.

## Application boundaries

### Contributor Platform (Android + public website)

- Public registration always creates a CONTRIBUTOR.
- One canonical identity and credential set, with explicit provider links during migration.
- Contribution submission and personal contribution management.
- Contributor progress, profile, consent, and sync status.
- No administrator account provisioning, role-management console, dataset-release console, or audit-ledger console in the Android app.

### Admin Panel (separate web application)

- Restricted administrator sign-in using the same existing KDA account through the shared identity/session service.
- Role-aware routing after sign-in.
- User search and contributor quality/statistics review.
- Promotion/demotion through trusted Cloud Functions.
- Moderation administration.
- Dataset governance and release management.
- Audit history and oversight, restricted to AUDITOR, ADMIN, and SUPER_ADMIN.
- System configuration reserved for Super Admin.

## Identity and authorization flow

1. User signs in with their existing Firebase account.
2. Admin Panel obtains a server-side session through the shared canonical identity/session exchange.
3. Admin Panel calls the canonical HTTPS API server-to-server through its Next.js BFF.
4. Backend resolves the trusted role and checks the required permission.
5. Only ADMIN and SUPER_ADMIN receive ACCESS_ADMIN_PANEL.
6. Unauthorized accounts are denied even if they manually navigate to an admin URL or modify browser state.

The Admin Panel must never trust role values from local storage, URL parameters, browser state, or client-side profile fields as authorization proof.

## Backend responsibilities

- The canonical backend is the target identity and authorization authority.
- During the Firebase transition, custom claims are primary for Firebase callable authorization and the protected users/{uid}.role record is the fallback; conflicts fail closed.
- The canonical backend uses stable account IDs and explicit provider identity links; never merge by email alone.
- The canonical API owns role assignment, audit writes, moderation authority, release transitions, and protected data mutations.
- Firestore and Storage rules deny direct client writes to protected records.
- Admin Panel never writes role records, identity links, audit entries, or release state directly from the browser.

## Role administration boundaries

- ADMIN can manage operational roles: CONTRIBUTOR, VALIDATOR, EXPERT, RESEARCHER, MODERATOR, DATA_STEWARD, and AUDITOR.
- Only SUPER_ADMIN can appoint or change ADMIN accounts.
- SUPER_ADMIN is established through secure bootstrap, not public registration or ordinary role selection.
- Every role mutation requires an audit reason and an immutable audit event.
- The interface must display only actions the current administrator is allowed to perform; the backend remains authoritative.

## Suggested web stack

Use the existing KDA Admin Panel Next.js application with TypeScript, a server-side BFF, and a typed client for verified canonical API operations. Keep session secrets and privileged credentials exclusively on trusted server infrastructure; never ship them to the browser.

## Deployment and environments

- Separate web deployment and environment configuration from the Android app.
- Use the matching canonical API environment (development, staging, production) as the corresponding contributor clients. Firebase remains transitional until its migration gates pass.
- Restrict production deployment and privileged configuration to authorized maintainers.
- Never commit service-account keys, backend credentials, session secrets, or API key plaintext.
- Use HTTPS, secure session handling, appropriate Content Security Policy, dependency scanning, and audit logging.

## Initial implementation sequence

1. Confirm the canonical identity/session API contract and deployment origin.
2. Establish the Admin Panel BFF, shared-account authentication flow, and role-aware access guard.
3. Implement user search and contributor profile/statistics views.
4. Integrate trusted role promotion/demotion with mandatory audit reasons.
5. Add moderation, dataset governance, release, and audit modules.
6. Add permission-boundary tests and end-to-end tests for unauthorized access.
7. Connect CI/CD and deploy independently from Android.

## Non-negotiable invariants

- One account and one credential set across KDA.
- Public signup is Contributor-only.
- Contributor levels are not authorization roles.
- Admin Panel is a separate web application.
- Android remains contributor-focused.
- Backend authorization is authoritative.
- No self-escalation and no client-side privilege grants.
- All privileged operations are auditable.
