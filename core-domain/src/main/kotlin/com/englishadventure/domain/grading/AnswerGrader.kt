package com.englishadventure.domain.grading

import com.englishadventure.domain.model.AnswerOutcome
import com.englishadventure.domain.model.ContextMode
import java.text.Normalizer

/**
 * Language-aware normalization utility for recall grading and search matching.
 * Supports Arabic diacritics removal, hamza unification, Latin lowercasing, and whitespace collapsing.
 */
object TextNormalizer {
    private val ARABIC_DIACRITICS = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val MULTIPLE_SPACES = Regex("\\s+")

    fun normalize(input: String, bcp47: String): String {
        var result = Normalizer.normalize(input.trim(), Normalizer.Form.NFC)
        if (bcp47.startsWith("ar", ignoreCase = true)) {
            result = result.replace(ARABIC_DIACRITICS, "")
                .replace('أ', 'ا')
                .replace('إ', 'ا')
                .replace('آ', 'ا')
                .replace('ى', 'ي')
                .replace('ة', 'ه')
        }
        result = result.lowercase()
            .replace(MULTIPLE_SPACES, " ")
            .trim()
        return result
    }
}

data class GradeResult(
    val outcome: AnswerOutcome,
    val normalizedUserAnswer: String,
    val matchedSenseId: String? = null
)

/**
 * Grades free-text recall answers while distinguishing all four multi-meaning context cases.
 */
class AnswerGrader {

    fun grade(
        rawUserAnswer: String,
        supportBcp47: String,
        contextMode: ContextMode,
        targetSenseId: String,
        acceptedAnswersForTarget: List<String>,
        acceptedAnswersByOtherSense: Map<String, List<String>> = emptyMap(),
        explicitAcceptedSenseIds: Set<String> = setOf(targetSenseId)
    ): GradeResult {
        val normalizedInput = TextNormalizer.normalize(rawUserAnswer, supportBcp47)
        if (normalizedInput.isEmpty()) {
            return GradeResult(AnswerOutcome.WRONG, normalizedInput, null)
        }

        val normalizedTarget = acceptedAnswersForTarget
            .map { TextNormalizer.normalize(it, supportBcp47) }
            .toSet()

        if (normalizedInput in normalizedTarget) {
            return GradeResult(AnswerOutcome.CORRECT, normalizedInput, targetSenseId)
        }

        // Check whether user entered a valid translation belonging to a DIFFERENT sense of the same lexeme.
        val matchingOtherSense = acceptedAnswersByOtherSense.entries.firstOrNull { (_, answers) ->
            answers.any { TextNormalizer.normalize(it, supportBcp47) == normalizedInput }
        }?.key

        if (matchingOtherSense != null) {
            return when (contextMode) {
                ContextMode.NO_CONTEXT_AMBIGUOUS ->
                    GradeResult(AnswerOutcome.AMBIGUOUS_VALID_SENSE, normalizedInput, matchingOtherSense)
                ContextMode.MULTI_SENSE_ACCEPTED ->
                    if (matchingOtherSense in explicitAcceptedSenseIds) {
                        GradeResult(AnswerOutcome.CORRECT, normalizedInput, matchingOtherSense)
                    } else {
                        GradeResult(AnswerOutcome.WRONG_CONTEXT_SENSE, normalizedInput, matchingOtherSense)
                    }
                ContextMode.DISAMBIGUATED_SINGLE_SENSE ->
                    // Strict rule: never accept another meaning when image/sentence/context disambiguates.
                    GradeResult(AnswerOutcome.WRONG_CONTEXT_SENSE, normalizedInput, matchingOtherSense)
            }
        }

        return GradeResult(AnswerOutcome.WRONG, normalizedInput, null)
    }
}
