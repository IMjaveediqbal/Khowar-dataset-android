# Media Integrity Verification

## Purpose

A media object at the expected Storage path is not sufficient proof that it is the file queued by the contributor. The Android sync worker now fingerprints local media and verifies the remote object before submitting dataset metadata.

## Protocol

- The Android client computes SHA-256 and byte length from the app-private local file.
- New uploads include the SHA-256 value as Firebase Storage custom metadata.
- Before submitting a speech or image record, the client confirms that the remote object's byte length, SHA-256 custom metadata, and content type match the local file.
- The callable independently streams the stored object from Cloud Storage and recomputes its byte length and SHA-256; it also checks the Storage metadata. Client-authored custom metadata is not treated as proof of the actual bytes. The integrity envelope is separate from the public dataset record and is not copied into the dataset schema.
- Media objects use a content-addressed path: `collection/uid/recordId/sha256`. Storage rules allow create only and categorically deny update. Client deletion is also blocked until a dataset record exists and consent has been withdrawn. Concurrent uploads to the same path cannot replace the first committed bytes; different content produces a different path.
- The server requires the path digest to equal the client fingerprint and independently hashes the actual Storage stream. This closes the verification-to-Firestore time-of-check/time-of-use window: after a successful create, no client can replace or delete the bytes during the verification-to-Firestore window.
- If the content-addressed object already exists, the client reuses it only when size, checksum metadata, and content type match. A mismatched immutable object fails safely; the local media is retained.
- Local media is not deleted by this workflow. A failed verification leaves the local file available for recovery.

## Compatibility

The callable now requires integrity metadata for speech and image submissions. Clients must be updated before this backend change is deployed. Text-only submissions are unaffected. Existing queued media from earlier app versions can be upgraded by re-uploading from the retained local file to its new content-addressed path. Existing legacy three-segment Storage objects are not overwritten by this protocol. If an immutable object at the expected fingerprint path does not match, the operation fails safely rather than replacing it.

## Verification

Unit tests cover SHA-256 format, positive byte length, matching and mismatching size/checksum, and streaming fingerprint calculation across multiple chunks. CI still needs to verify the complete Android and Functions build. Firebase Emulator integration now covers owner-scoped speech/image uploads, invalid media types, immutability after dataset submission, consent-withdrawal deletion behavior, and callable rejection when client-authored checksum metadata does not match the actual streamed Storage bytes. Manual device tests remain necessary for account switching during an in-flight upload and real-network recovery.

No deployment is performed by this change.

CI checks are required on the pull request before this protocol is considered ready for integration.
