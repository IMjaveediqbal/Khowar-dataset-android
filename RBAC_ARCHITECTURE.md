# Khowar Dataset RBAC Architecture

## 1. Product architecture

KDA uses one identity system, one shared backend, and two separate user-facing applications:

1. **KDA Contributor Platform** — the Android app and public website. It supports public registration, common sign-in, contribution workflows, personal progress, and contributor-facing features.
2. **KDA Admin Panel** — an independent web application with its own deployment and interface. It is the only administrative control centre for user promotion, moderation administration, dataset governance, releases, and audit oversight.

The Admin Panel is not an Android screen, hidden Android route, or second identity system. It authenticates through the shared canonical identity/session service and calls the canonical HTTPS API. Firebase remains transitional during staged migration; the Admin Panel must not create a separate AdminUser identity or connect directly to Firebase production resources. A person uses the same account credentials in each application; the server grants access only when that account has the required trusted permissions.

## 2. Authentication and account provisioning

### Public registration
- Public self-registration always creates a CONTRIBUTOR account.
- Registration never asks the user to select a role, rank, or privilege.
- Promotion never creates a replacement account. The same canonical account ID, email/username, and password remain in use. Existing Firebase UIDs are preserved as linked provider identities during migration.
- Contributors can submit words, sentences, speech, stories, cultural knowledge, and images, and manage their own drafts and submissions.
- Users cannot self-escalate by editing a profile, local database, client state, token payload, or request body.

### Common sign-in
- The target is one canonical KDA account and credential authority shared by Android, the public website, and the Admin Panel.
- The Admin Panel may have its own sign-in route, but it must authenticate the same existing account through the shared identity/session service—not a separate staff account system.
- Firebase identity links remain transitional until staged migration gates pass; do not assume Firebase and Website accounts are already unified.
- After authentication, each client obtains a fresh ID token and trusted authorization state.
- After promotion, the user refreshes their ID token or signs in again. The application then unlocks only the workspace/features allowed by server-authoritative permissions.
- A contributor cannot access Admin Panel data or privileged callable operations merely by knowing the Admin Panel URL.

### Privileged account provisioning
- Public registration creates contributors only.
- Operational staff roles are assigned to existing accounts through the Admin Panel using trusted backend functions.
- ADMIN and SUPER_ADMIN accounts are provisioned through controlled administrative procedures. SUPER_ADMIN bootstrap is not exposed as a public or ordinary client action.
- Administrators never create or receive another person's permanent password. Use the shared identity service's account-recovery flow; do not create a separate staff account or password.
- If a privileged account is created with a temporary credential, privileged actions remain blocked until the required password change is completed.

## 3. Progressive contributor levels versus authorization roles

KDA keeps contributor progression separate from security authorization.

- contributorLevel is a progress indicator (for example Level 0, Level 1, Level 2). It may be earned through quality, consistency, approved contributions, and transparent criteria.
- role is a security assignment that controls access to protected actions.
- Reaching a numerical level must never automatically grant VALIDATOR, EXPERT, RESEARCHER, MODERATOR, DATA_STEWARD, AUDITOR, or ADMIN privileges.
- An administrator explicitly approves role changes. The backend validates and audits every assignment.
- The same account remains in use throughout all progression and role changes.

## 4. Roles

- VISITOR — unauthenticated/public read-only state; retained for compatibility.
- CONTRIBUTOR — default public account; submits and manages own contributions.
- VALIDATOR — peer validation and quality review.
- EXPERT — linguistic and cultural expert verification.
- RESEARCHER — approved research-ready dataset and API access.
- MODERATOR — community safety, reports, and moderation.
- DATA_STEWARD — metadata, data quality, and governance.
- AUDITOR — audit history and oversight without ordinary mutation authority.
- ADMIN — operational user management and dataset governance through the separate Admin Panel.
- SUPER_ADMIN — controlled root authority over administrator governance and system-wide configuration.

A user's role is not a login type. It is trusted authorization metadata attached to the same canonical KDA account.

## 5. Permission matrix

| Permission | Allowed roles |
|---|---|
| CONTRIBUTE | CONTRIBUTOR, VALIDATOR, EXPERT, RESEARCHER, MODERATOR, ADMIN, SUPER_ADMIN |
| VALIDATE | VALIDATOR, EXPERT, ADMIN, SUPER_ADMIN |
| EXPERT_VERIFY | EXPERT, ADMIN, SUPER_ADMIN |
| RESEARCH_ACCESS | RESEARCHER, ADMIN, SUPER_ADMIN |
| MODERATE | MODERATOR, ADMIN, SUPER_ADMIN |
| ACCESS_ADMIN_PANEL | ADMIN, SUPER_ADMIN |
| MANAGE_USERS | ADMIN, SUPER_ADMIN |
| MANAGE_DATASET | ADMIN, SUPER_ADMIN |
| RELEASE_DATASET | ADMIN, SUPER_ADMIN |
| VIEW_AUDIT_LOGS | AUDITOR, ADMIN, SUPER_ADMIN |

Permissions are enforced by backend policy. Hiding a button or route is only a user-experience measure.

## 6. Admin Panel and role assignment

- The Admin Panel is a separate web application/repository and deployment, not part of the Android application.
- Only accounts whose trusted authorization includes ACCESS_ADMIN_PANEL can enter administrative routes or retrieve administrative data.
- Admins find contributors by account UID and verified profile information, review contribution statistics and quality history, and assign approved roles.
- Role changes use the trusted setUserRole callable (or its successor) and require a mandatory, meaningful audit reason.
- ADMIN can manage operational roles: CONTRIBUTOR, VALIDATOR, EXPERT, RESEARCHER, MODERATOR, DATA_STEWARD, and AUDITOR.
- Only SUPER_ADMIN can appoint or change ADMIN accounts.
- SUPER_ADMIN is bootstrap-controlled. No public signup, Android client, or ordinary Admin Panel role selector may grant SUPER_ADMIN.
- The backend verifies actor authority, target account, requested role, self-change restrictions, role boundaries, and audit reason before mutation.
- Role changes update the authoritative role record and Firebase Auth custom claims, and append an immutable audit event. Partial failures must be recoverable and must fail closed.

## 7. Trusted role resolution and backend enforcement

- In the transitional Firebase callable layer, Firebase Auth custom claims are the primary role source and the protected users/{uid}.role record is the fallback; mismatches fail closed.
- In the target canonical backend, PostgreSQL account/role records are authoritative and all three applications call the versioned HTTPS API.
- Stable canonical account IDs and explicit provider identity links preserve Firebase UID and migration provenance; never merge accounts by email alone.
- Conflicting, malformed, unknown, or missing role data must never produce elevated access. Resolve safely to the least-privileged state and log operational inconsistencies.
- Privileged functions verify authentication, App Check where configured, role/permission, ownership, self-review restrictions, state transitions, and required audit context.
- Firestore client rules deny direct client writes to protected dataset, role, release, and audit records. Trusted Cloud Functions perform privileged mutations.
- The Android and web clients are untrusted. Local role caches and client-side route guards are advisory only.

## 8. API access

API access uses the same authenticated identity and authorization policy. API key creation is available to RESEARCHER, ADMIN, and SUPER_ADMIN by default. Keys must be revocable, rate-limited, scoped where practical, and stored hashed at rest. A key is a credential for a defined API capability, not a second user account.

## 9. Dataset lifecycle

RAW → QUALITY_CHECKED → COMMUNITY_VERIFIED → EXPERT_VERIFIED → RESEARCH_READY → RELEASED

The server validates transitions, role authority, ownership and self-review restrictions, moderation holds, approval state, provenance, licensing, confidence, and release authority.

## 10. Governance invariants

1. Deny by default.
2. One Firebase identity and one credential set across KDA applications.
3. Public self-registration always creates CONTRIBUTOR.
4. No self-escalation.
5. Contributor levels never automatically grant security roles.
6. No self-validation or self-expert-verification.
7. Admin Panel is a separate web application; Android remains contributor-focused.
8. No direct client authorization of dataset release or privileged mutation.
9. ADMIN cannot grant ADMIN or SUPER_ADMIN; only SUPER_ADMIN appoints ADMIN.
10. Privileged actions are audited.
11. UI RBAC is advisory; backend RBAC is authoritative.
12. No role change may create a new identity or require new credentials.
