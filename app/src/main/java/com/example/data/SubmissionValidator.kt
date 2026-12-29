package com.example.data

/**
 * Lightweight structural checks for raw community collection.
 * Linguistic completeness and correctness belong to validators/experts.
 */
object SubmissionValidator {
    private const val MAX_SHORT_TEXT = 500
    private const val MAX_LONG_TEXT = 100_000
    private const val MAX_SOURCE = 2_000

    fun validateWord(khowarWord: String, englishMeaning: String, urduMeaning: String, source: String): Result<Unit> =
        validateCommon(source).fold(
            onSuccess = {
                when {
                    khowarWord.trim().isEmpty() -> failure("Khowar word cannot be empty.")
                    khowarWord.trim().length > MAX_SHORT_TEXT -> failure("Khowar word is too long.")
                    englishMeaning.length > MAX_SHORT_TEXT || urduMeaning.length > MAX_SHORT_TEXT -> failure("Meaning is too long.")
                    else -> Result.success(Unit)
                }
            },
            onFailure = { Result.failure(it) }
        )

    fun validateSentence(khowarText: String, englishTranslation: String, urduTranslation: String, source: String): Result<Unit> =
        validateCommon(source).fold(
            onSuccess = {
                when {
                    khowarText.trim().isEmpty() -> failure("Sentence cannot be empty.")
                    khowarText.trim().length > MAX_LONG_TEXT -> failure("Sentence is too long.")
                    englishTranslation.length > MAX_LONG_TEXT || urduTranslation.length > MAX_LONG_TEXT -> failure("Translation is too long.")
                    else -> Result.success(Unit)
                }
            },
            onFailure = { Result.failure(it) }
        )

    fun validateStory(title: String, khowarText: String, englishTranslation: String, urduTranslation: String, source: String): Result<Unit> =
        validateCommon(source).fold(
            onSuccess = {
                when {
                    title.trim().isEmpty() -> failure("Story title cannot be empty.")
                    title.trim().length > MAX_SHORT_TEXT -> failure("Story title is too long.")
                    khowarText.trim().isEmpty() -> failure("Story text cannot be empty.")
                    khowarText.length > MAX_LONG_TEXT -> failure("Story text is too long.")
                    englishTranslation.length > MAX_LONG_TEXT || urduTranslation.length > MAX_LONG_TEXT -> failure("Story translation is too long.")
                    else -> Result.success(Unit)
                }
            },
            onFailure = { Result.failure(it) }
        )

    fun validateKnowledge(title: String, khowarContent: String, englishContent: String, urduContent: String, explanation: String, source: String): Result<Unit> =
        validateCommon(source).fold(
            onSuccess = {
                when {
                    title.trim().isEmpty() -> failure("Knowledge title cannot be empty.")
                    title.trim().length > MAX_SHORT_TEXT -> failure("Knowledge title is too long.")
                    khowarContent.trim().isEmpty() -> failure("Khowar knowledge content cannot be empty.")
                    khowarContent.length > MAX_LONG_TEXT -> failure("Knowledge content is too long.")
                    englishContent.length > MAX_LONG_TEXT || urduContent.length > MAX_LONG_TEXT || explanation.length > MAX_LONG_TEXT -> failure("Knowledge text is too long.")
                    else -> Result.success(Unit)
                }
            },
            onFailure = { Result.failure(it) }
        )

    fun validateImage(title: String, khowarLabel: String, englishLabel: String, description: String, culturalContext: String, localUri: String, source: String): Result<Unit> =
        validateCommon(source).fold(
            onSuccess = {
                when {
                    title.trim().isEmpty() -> failure("Image title cannot be empty.")
                    title.trim().length > MAX_SHORT_TEXT -> failure("Image title is too long.")
                    khowarLabel.trim().isEmpty() -> failure("Khowar image label cannot be empty.")
                    khowarLabel.length > MAX_LONG_TEXT -> failure("Khowar image label is too long.")
                    localUri.trim().isEmpty() -> failure("Image file is required.")
                    englishLabel.length > MAX_LONG_TEXT || description.length > MAX_LONG_TEXT || culturalContext.length > MAX_LONG_TEXT -> failure("Image description is too long.")
                    else -> Result.success(Unit)
                }
            },
            onFailure = { Result.failure(it) }
        )

    fun validateSpeech(audioFilePath: String, durationSeconds: Double, transcriptKhowar: String): Result<Unit> = when {
        audioFilePath.trim().isEmpty() -> failure("Audio file is required.")
        !durationSeconds.isFinite() || durationSeconds <= 0.0 -> failure("Audio duration must be greater than zero.")
        durationSeconds > 60.0 * 60.0 -> failure("A single recording cannot exceed 60 minutes.")
        transcriptKhowar.length > MAX_LONG_TEXT -> failure("Transcript is too long.")
        else -> Result.success(Unit)
    }

    private fun validateCommon(source: String): Result<Unit> = when {
        source.length > MAX_SOURCE -> failure("Source information is too long.")
        else -> Result.success(Unit)
    }

    private fun failure(message: String): Result<Unit> = Result.failure(IllegalArgumentException(message))
}
