# Contribution Validation

KDA collects six contribution categories: lexicon, sentences, speech, stories, knowledge, and images.

## Client-side checks

Client checks provide immediate feedback before a contribution is committed to the local Room database and outbox. They are structural checks only; linguistic quality and cultural correctness remain part of human validation.

- **Lexicon:** non-empty Khowar word; word and translation lengths bounded; source length bounded.
- **Sentences:** non-empty Khowar sentence; sentence and translation lengths bounded; source length bounded.
- **Speech:** local audio path required, duration finite and within 1–3600 seconds, transcript length bounded.
- **Stories:** title and Khowar story text required; title, text, translations, and source lengths bounded.
- **Knowledge:** title and Khowar content required; title, content, translations, explanation, and source lengths bounded.
- **Images:** title, Khowar label, and local image path required; label and descriptive fields bounded; source length bounded.

## Server authority

The Firebase callable remains authoritative. It validates collection-specific payload types, required Khowar text/media, license, dialect, region, and consent before creating a record. Client validation does not replace server validation.

## Testing

SubmissionValidatorTest covers required fields and length boundaries across all six contribution categories. Repository submission methods invoke the matching validator before creating local records, consent entries, audit events, and outbox operations.
