# Account and Role Provisioning Policy

## Goal

Make public contribution simple while ensuring that privileges are granted to an existing, verified account and are fully auditable.

## Public account

A person registers once. Public registration always creates the base contributor account:

    Register → shared identity account → CONTRIBUTOR (Level 0)

The registration UI must never expose a role selector, staff invitation option, or administrator registration page.

## Promotion of an existing account

An authorized administrator searches for an existing contributor and promotes that same account through the Admin Website.

    Existing contributor → Admin Panel promotion → same account with new role
    → session/claim refresh → newly authorized workspace

The user's account ID, username/email, and password remain unchanged. Promotion must not create a second staff account or send a password-reset email merely because a role changed.

## Role authority

- ADMIN can promote/demote existing contributors to VALIDATOR, EXPERT, RESEARCHER, MODERATOR, DATA_STEWARD, and AUDITOR.
- SUPER_ADMIN can perform those promotions and appoint/revoke ADMIN accounts.
- ADMIN cannot change ADMIN/SUPER_ADMIN accounts or grant ADMIN/SUPER_ADMIN.
- Initial SUPER_ADMIN creation is a controlled system bootstrap, not an application registration flow.
- No client can grant SUPER_ADMIN.

## Security requirements

1. Public registration always produces CONTRIBUTOR at contributorLevel 0.
2. Role and contributorLevel are server-owned fields; profile updates cannot modify them.
3. Promotion acts on an existing canonical user ID, not an email-only duplicate lookup.
4. The backend verifies actor authority, target identity, requested role, self-change restrictions, and a mandatory meaningful reason.
5. The backend writes role state and an append-only audit event.
6. Clients refresh trusted authorization state after login, token renewal, and promotion.
7. Demotion/revocation is enforced by the backend immediately, independent of cached UI.
8. Permanent passwords are never generated, displayed, or stored by administrators.
9. API access is a capability on the existing account, not a second login.
10. UI restrictions are advisory; backend authorization and database rules are authoritative.

## Transitional implementation

Firebase Authentication currently supplies the KDA Android identity. During the transition, Firebase Auth custom claims are the primary trusted role source, with the protected users/{uid}.role document as fallback when a valid claim is absent. The PostgreSQL-backed canonical identity/API remains the approved target; migration must be staged and must not merge identities by email alone.

The Admin Panel must not call Firebase directly. It will use its own secure server-side session and the canonical API after the shared identity/SSO and API integration gates pass.

## Prohibited legacy behavior

The following patterns are not part of the target design and must be retired safely:

- Creating a second staff account for a person who already has a contributor account.
- Separate Admin or Super Admin passwords and login pages.
- An Android Admin Panel or Android administrator login.
- Client-supplied role or contributor-level changes.
- Automatic role upgrades based only on contribution count.
