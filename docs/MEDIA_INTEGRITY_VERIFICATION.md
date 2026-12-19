# Media Integrity Verification

## Purpose

A media object at the expected Storage path is not sufficient proof that it is the file queued by the contributor. The Android sync worker now fingerprints local media and verifies the remote object before submitting dataset metadata.

## Protocol

- The Android client computes SHA-256 and byte length from the app-private local file.
- New uploads include the SHA-256 value as Firebase Storage custom metadata.
- Before submitting a speech or image record, the client confirms that the remote object's byte length, SHA-256 custom metadata, and content type match the local file.
- The callable independently streams the stored object from Cloud Storage and recomputes its byte length and SHA-256; it also checks the Storage metadata. Client-authored custom metadata is not treated as proof of the actual bytes. The integrity envelope is separate from the public dataset record and is not copied into the dataset schema.
- If a remote object is missing or mismatched, the client attempts an upload to the same UID- and record-scoped path. Storage rules allow replacement only while the dataset document does not exist; submitted media remains immutable.
- Local media is not deleted by this workflow. A failed verification leaves the local file available for recovery.

## Compatibility

The callable now requires integrity metadata for speech and image submissions. Clients must be updated before this backend change is deployed. Text-only submissions are unaffected. Existing queued media from earlier app versions can be upgraded by re-uploading from the retained local file while no dataset document exists. If a dataset document already exists and its media fingerprint does not match, the operation fails safely rather than replacing immutable media.

## Verification

Unit tests cover SHA-256 format, positive byte length, matching and mismatching size/checksum, and streaming fingerprint calculation across multiple chunks. CI still needs to verify the complete Android and Functions build. Firebase Emulator integration now covers owner-scoped speech/image uploads, invalid media types, immutability after dataset submission, consent-withdrawal deletion behavior, and callable rejection when client-authored checksum metadata does not match the actual streamed Storage bytes. Manual device tests remain necessary for account switching during an in-flight upload and real-network recovery.

No deployment is performed by this change.

CI checks are required on the pull request before this protocol is considered ready for integration.
