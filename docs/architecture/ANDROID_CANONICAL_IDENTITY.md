# Android canonical identity exchange

## Scope

This is a staged bridge between the existing Firebase Authentication identity and the canonical KDA account service. It does not replace Firebase Authentication, migrate Room primary keys, or change contribution ownership.

## Build configuration

Provide the canonical API origin as a Gradle property or environment variable:

```bash
./gradlew :app:assembleDebug -PKDA_CANONICAL_API_BASE_URL=https://your-api-host
```

The value is an origin only; the client appends `/api/v1`. Release builds accept HTTPS only. Debug builds may also use Android Emulator's `http://10.0.2.2` host for a local API.

The canonical backend must have `FIREBASE_PROJECT_ID` configured and Firebase Admin Application Default Credentials available to its server runtime. Never put Firebase Admin service-account credentials in the Android app.

## Sign-in lifecycle

1. Firebase Authentication remains the login provider.
2. Android obtains a Firebase ID token and sends it over HTTPS to `POST /api/v1/auth/firebase/exchange`.
3. The backend verifies the token, including revocation and verified-email status, and returns the canonical opaque session.
4. Android encrypts the canonical token and account mapping using AES-GCM with a key held by Android Keystore.
5. On app startup and Firebase ID-token refresh, Android validates a cached canonical session with `GET /api/v1/auth/me`. If it is expired or revoked, it exchanges a fresh Firebase ID token.
6. Logout clears local canonical credentials immediately and best-effort revokes the server session.

## Compatibility and safety

- The Firebase UID remains the Room `User.id` and existing contribution/outbox owner. No local contribution, audio file, queue, or sync record is rewritten or deleted.
- The canonical account ID is stored inside the encrypted session envelope; it is not yet a Room foreign key.
- The current Firebase Functions role lookup remains the Android UI role source during this transition. Canonical role information is validated and cached but does not yet replace the existing RBAC provider.
- Firebase email verification is requested at registration because the canonical backend rejects unverified Firebase identities.
- A matching email address is not proof that two accounts belong to the same person. If a canonical account already exists without the Firebase UID link, the backend returns `identity_link_required`; the Android app must not merge or rewrite account data.
- If the backend URL is not configured, the app's existing Firebase-only behavior remains unchanged.
- The Android client does not log or persist raw Firebase ID tokens. The canonical bearer token is stored only as AES-GCM ciphertext protected by Android Keystore.
