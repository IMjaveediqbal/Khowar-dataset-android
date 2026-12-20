# Account Provisioning Policy

## Goal

Keep public contribution simple while keeping privileged access controlled, progressive, and auditable. KDA has one identity system shared by its Android app, public website, and separate Admin Panel website.

## Public account

A person registers once and receives the base role:

Register → Firebase Authentication account → CONTRIBUTOR → Contributor Platform

- Public registration never offers a role selector.
- Every public self-registration is assigned CONTRIBUTOR by trusted backend logic.
- The account can submit and manage its own contributions.
- The user keeps the same Firebase UID, email/username, and password as privileges change.
- The client cannot set or modify its own role or contributor level.

## Common identity and sign-in

The Android app, public website, and Admin Panel use the same Firebase Authentication project. The Admin Panel is a separate web application and may present its own sign-in page, but it must authenticate the same existing account. It must not create separate staff credentials or a second identity directory.

After sign-in, the client obtains trusted authorization state. Promotion becomes effective after a fresh ID token/claims refresh or a new sign-in. The same account and credentials are retained.

## Progressive levels and roles

Contributor progression (for example Level 0, Level 1, Level 2) is separate from security roles. Levels reflect contribution quality and participation; they do not automatically unlock privileged operations. An explicit, audited backend role assignment is required for VALIDATOR, EXPERT, RESEARCHER, MODERATOR, DATA_STEWARD, AUDITOR, or ADMIN.

## Administrative provisioning

- Existing contributor accounts are promoted through the separate Admin Panel.
- ADMIN can assign operational roles: CONTRIBUTOR, VALIDATOR, EXPERT, RESEARCHER, MODERATOR, DATA_STEWARD, and AUDITOR.
- Only SUPER_ADMIN can appoint or change ADMIN accounts.
- SUPER_ADMIN is created through a controlled bootstrap process and cannot be granted by public registration or an ordinary client action.
- Administrators must never know or store a staff member's permanent password. Use an invitation/password-reset process that does not replace the administrator's active session.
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
9. If an invitation email fails after account provisioning, retain the account and support safe invitation resend; do not create duplicate accounts.
10. UI restrictions are advisory; Firebase Functions and Firestore rules are authoritative.

## Implementation boundaries

- Shared backend provisioning and role assignment belong in Firebase Cloud Functions.
- The Android app consumes contributor/reviewer capabilities explicitly granted by backend policy, but does not host the Admin Panel or staff-invitation administration UI.
- The separate Admin Panel web application owns administrator-facing user search, promotion, demotion, invitation, audit, and dataset-governance interfaces.
- The Admin Panel calls shared trusted backend functions; it does not write roles, custom claims, audit records, or protected dataset state directly.
