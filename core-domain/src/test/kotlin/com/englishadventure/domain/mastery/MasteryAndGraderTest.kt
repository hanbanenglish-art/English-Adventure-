package com.englishadventure.domain.mastery

import com.englishadventure.domain.grading.AnswerGrader
import com.englishadventure.domain.grading.TextNormalizer
import com.englishadventure.domain.model.AnswerOutcome
import com.englishadventure.domain.model.ContextMode
import com.englishadventure.domain.model.MasteryPolicyConfig
import com.englishadventure.domain.model.OverallWordStatus
import com.englishadventure.domain.model.SkillMasterySnapshot
import com.englishadventure.domain.model.SkillState
import com.englishadventure.domain.model.SkillType
import com.englishadventure.domain.model.VerificationLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MasteryAndGraderTest {

    private val evaluator = MasteryEvaluator(MasteryPolicyConfig())
    private val grader = AnswerGrader()

    @Test
    fun strongVisualAndMeaning_cannotHideWeakRecall() {
        val skills = mapOf(
            SkillType.VISUAL_RECOGNITION to SkillMasterySnapshot(
                SkillType.VISUAL_RECOGNITION, SkillState.MASTERED, VerificationLevel.ASSESSED, 100.0, 4, 4, 4, 3
            ),
            SkillType.MEANING to SkillMasterySnapshot(
                SkillType.MEANING, SkillState.MASTERED, VerificationLevel.ASSESSED, 95.0, 4, 4, 4, 3
            ),
            SkillType.RECALL to SkillMasterySnapshot(
                SkillType.RECALL, SkillState.IN_PROGRESS, VerificationLevel.ASSESSED, 30.0, 2, 1, 3, 1
            ),
            SkillType.LISTENING to SkillMasterySnapshot(
                SkillType.LISTENING, SkillState.NOT_ASSESSED, VerificationLevel.UNMEASURED, null, 0, 0, 0, 0
            )
        )
        val resultWithActiveListening = evaluator.evaluateWord(skills = skills, maxCoreIntervalDays = 10.0)
        assertEquals(OverallWordStatus.IN_PROGRESS, resultWithActiveListening.overallStatus)
        assertEquals(0.0, resultWithActiveListening.coreReadinessIndex, 0.01) // unassessed active conditional skill floors at 0

        val skillsNoAudio = skills + (
            SkillType.LISTENING to SkillMasterySnapshot(
                SkillType.LISTENING, SkillState.NOT_AVAILABLE, VerificationLevel.UNMEASURED, null, 0, 0, 0, 0
            )
        )
        val resultNoAudio = evaluator.evaluateWord(skills = skillsNoAudio, maxCoreIntervalDays = 10.0)
        assertEquals(OverallWordStatus.IN_PROGRESS, resultNoAudio.overallStatus)
        assertEquals(30.0, resultNoAudio.coreReadinessIndex, 0.01) // capped strictly by weak RECALL!
    }

    @Test
    fun missingAudio_yieldsMasteredPartial_notSilentFullMastered() {
        val skills = mapOf(
            SkillType.VISUAL_RECOGNITION to SkillMasterySnapshot(
                SkillType.VISUAL_RECOGNITION, SkillState.MASTERED, VerificationLevel.ASSESSED, 100.0, 3, 3, 3, 2
            ),
            SkillType.MEANING to SkillMasterySnapshot(
                SkillType.MEANING, SkillState.MASTERED, VerificationLevel.ASSESSED, 90.0, 3, 3, 3, 2
            ),
            SkillType.RECALL to SkillMasterySnapshot(
                SkillType.RECALL, SkillState.MASTERED, VerificationLevel.ASSESSED, 90.0, 3, 3, 3, 2
            ),
            SkillType.LISTENING to SkillMasterySnapshot(
                SkillType.LISTENING, SkillState.NOT_AVAILABLE, VerificationLevel.UNMEASURED, null, 0, 0, 0, 0
            ),
            SkillType.PRONUNCIATION to SkillMasterySnapshot(
                SkillType.PRONUNCIATION, SkillState.IN_PROGRESS, VerificationLevel.SELF_REPORTED, null, 5, 5, 5, 2
            )
        )
        val result = evaluator.evaluateWord(skills = skills, maxCoreIntervalDays = 10.0)
        assertEquals(OverallWordStatus.MASTERED_PARTIAL, result.overallStatus)
        assertTrue(SkillType.LISTENING in result.missingConditionalSkills)
    }

    @Test
    fun selfReportedPronunciation_neverMarksSkillMastered() {
        val state = evaluator.evaluateSkillState(
            skillType = SkillType.PRONUNCIATION,
            isAvailable = true,
            verificationLevel = VerificationLevel.SELF_REPORTED,
            totalCorrect = 10,
            totalAttempts = 10,
            distinctDays = 5,
            lastAssessedWrong = false
        )
        assertEquals(SkillState.IN_PROGRESS, state)
    }

    @Test
    fun arabicNormalization_matchesWithOrWithoutDiacriticsAndHamza() {
        assertEquals(
            TextNormalizer.normalize("مَصْرِفٌ", "ar"),
            TextNormalizer.normalize("مصرف", "ar")
        )
        assertEquals(
            TextNormalizer.normalize("إجابة", "ar"),
            TextNormalizer.normalize("اجابه", "ar")
        )
    }

    @Test
    fun grader_disambiguatedSingleSense_rejectsOtherValidMeaningAsWrongContext() {
        val result = grader.grade(
            rawUserAnswer = "ضفة نهر",
            supportBcp47 = "ar",
            contextMode = ContextMode.DISAMBIGUATED_SINGLE_SENSE,
            targetSenseId = "sense_bank_finance",
            acceptedAnswersForTarget = listOf("مصرف", "بنك"),
            acceptedAnswersByOtherSense = mapOf("sense_bank_river" to listOf("ضفة", "ضفة نهر"))
        )
        assertEquals(AnswerOutcome.WRONG_CONTEXT_SENSE, result.outcome)
        assertEquals("sense_bank_river", result.matchedSenseId)

        val acceptedSynonym = grader.grade(
            rawUserAnswer = "بَنْك",
            supportBcp47 = "ar",
            contextMode = ContextMode.DISAMBIGUATED_SINGLE_SENSE,
            targetSenseId = "sense_bank_finance",
            acceptedAnswersForTarget = listOf("مصرف", "بنك"),
            acceptedAnswersByOtherSense = mapOf("sense_bank_river" to listOf("ضفة", "ضفة نهر"))
        )
        assertEquals(AnswerOutcome.CORRECT, acceptedSynonym.outcome)
    }

    @Test
    fun grader_noContextAmbiguous_marksOtherValidMeaningAsAmbiguousNotWrong() {
        val result = grader.grade(
            rawUserAnswer = "ضفة",
            supportBcp47 = "ar",
            contextMode = ContextMode.NO_CONTEXT_AMBIGUOUS,
            targetSenseId = "sense_bank_finance",
            acceptedAnswersForTarget = listOf("مصرف", "بنك"),
            acceptedAnswersByOtherSense = mapOf("sense_bank_river" to listOf("ضفة", "ضفة نهر"))
        )
        assertEquals(AnswerOutcome.AMBIGUOUS_VALID_SENSE, result.outcome)
    }
}
