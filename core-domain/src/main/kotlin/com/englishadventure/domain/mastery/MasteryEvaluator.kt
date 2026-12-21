package com.englishadventure.domain.mastery

import com.englishadventure.domain.model.MasteryPolicyConfig
import com.englishadventure.domain.model.OverallWordStatus
import com.englishadventure.domain.model.SkillMasterySnapshot
import com.englishadventure.domain.model.SkillState
import com.englishadventure.domain.model.SkillType
import com.englishadventure.domain.model.VerificationLevel
import com.englishadventure.domain.model.WordMasteryEvaluation

/**
 * Evaluates a word's status with strict non-compensatory ALL-OF rules:
 * - Strong skills NEVER mask a weak required core skill.
 * - NOT_AVAILABLE never counts as MASTERED (conditional missing audio yields MASTERED_PARTIAL).
 * - SELF_REPORTED pronunciation NEVER affects core_measured_status or readiness index.
 */
class MasteryEvaluator(private val policy: MasteryPolicyConfig = MasteryPolicyConfig()) {

    fun evaluateSkillState(
        skillType: SkillType,
        isAvailable: Boolean,
        verificationLevel: VerificationLevel,
        totalCorrect: Int,
        totalAttempts: Int,
        distinctDays: Int,
        lastAssessedWrong: Boolean
    ): SkillState {
        if (!isAvailable) return SkillState.NOT_AVAILABLE
        if (verificationLevel == VerificationLevel.SELF_REPORTED) {
            return if (totalAttempts > 0) SkillState.IN_PROGRESS else SkillState.NOT_ASSESSED
        }
        if (totalAttempts == 0 || verificationLevel != VerificationLevel.ASSESSED) {
            return SkillState.NOT_ASSESSED
        }
        if (lastAssessedWrong) return SkillState.NEEDS_REINFORCEMENT

        val scorePct = (totalCorrect.toDouble() / totalAttempts.toDouble()) * 100.0
        return if (
            scorePct >= policy.minCoreSkillScore &&
            totalAttempts >= policy.minAssessedAttemptsPerSkill &&
            distinctDays >= policy.minDistinctDaysForMastery
        ) {
            SkillState.MASTERED
        } else {
            SkillState.IN_PROGRESS
        }
    }

    fun evaluateWord(
        skills: Map<SkillType, SkillMasterySnapshot>,
        requiredCoreSkills: Set<SkillType> = setOf(
            SkillType.VISUAL_RECOGNITION,
            SkillType.MEANING,
            SkillType.RECALL
        ),
        conditionalSkills: Set<SkillType> = setOf(SkillType.LISTENING),
        maxCoreIntervalDays: Double
    ): WordMasteryEvaluation {
        val coreStates = requiredCoreSkills.map { skill ->
            skills[skill]?.state ?: SkillState.NOT_ASSESSED
        }
        val missingConditional = conditionalSkills.filterTo(mutableSetOf()) { skill ->
            (skills[skill]?.state ?: SkillState.NOT_AVAILABLE) == SkillState.NOT_AVAILABLE
        }
        val activeConditionalStates = conditionalSkills
            .filter { it !in missingConditional }
            .map { skills[it]?.state ?: SkillState.NOT_ASSESSED }

        val allGatedStates = coreStates + activeConditionalStates
        val gatedScores = (requiredCoreSkills + (conditionalSkills - missingConditional)).map { skill ->
            val snap = skills[skill]
            when {
                snap == null || snap.verificationLevel != VerificationLevel.ASSESSED -> 0.0
                else -> (snap.score ?: 0.0).coerceIn(0.0, 100.0)
            }
        }
        val average = if (gatedScores.isNotEmpty()) gatedScores.average() else 0.0
        val weakest = gatedScores.minOrNull() ?: 0.0
        // Cap readiness by the weakest required/active skill so strong skills never hide a weak one.
        val readinessIndex = minOf(average, weakest)

        val status = when {
            allGatedStates.any { it == SkillState.NEEDS_REINFORCEMENT } ->
                OverallWordStatus.NEEDS_REINFORCEMENT
            coreStates.all { it == SkillState.MASTERED } &&
                activeConditionalStates.all { it == SkillState.MASTERED } &&
                maxCoreIntervalDays >= policy.minIntervalDaysForMastery ->
                if (missingConditional.isEmpty()) {
                    OverallWordStatus.MASTERED
                } else {
                    OverallWordStatus.MASTERED_PARTIAL
                }
            allGatedStates.all { it == SkillState.NOT_ASSESSED } ->
                OverallWordStatus.NEW
            coreStates.any { it == SkillState.MASTERED || it == SkillState.IN_PROGRESS } ->
                OverallWordStatus.IN_PROGRESS
            else -> OverallWordStatus.REVIEWING
        }

        return WordMasteryEvaluation(
            overallStatus = status,
            coreReadinessIndex = readinessIndex,
            missingConditionalSkills = missingConditional
        )
    }
}
