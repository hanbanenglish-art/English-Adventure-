package com.example.data.repository

import android.content.Context
import android.os.SystemClock
import com.example.data.db.CurriculumUnitEntity
import com.example.data.db.EnglishAdventureDao
import com.example.data.db.EnglishAdventureDatabase
import com.example.data.db.ReviewEventEntity
import com.example.data.db.SkillMasteryStateEntity
import com.example.data.db.SrsBurstAuditEntity
import com.example.data.db.SrsScheduleStateEntity
import com.example.data.db.UnitSenseRow
import com.example.data.db.WordLearningProfileEntity
import com.example.data.seed.BookContentPackLoader
import com.englishadventure.domain.grading.AnswerGrader
import com.englishadventure.domain.grading.GradeResult
import com.englishadventure.domain.mastery.MasteryEvaluator
import com.englishadventure.domain.model.AnswerOutcome
import com.englishadventure.domain.model.BootClockAnchor
import com.englishadventure.domain.model.ClockInput
import com.englishadventure.domain.model.ClockQuality
import com.englishadventure.domain.model.ContextMode
import com.englishadventure.domain.model.EvidenceChannel
import com.englishadventure.domain.model.MasteryPolicyConfig
import com.englishadventure.domain.model.ReviewEventRecord
import com.englishadventure.domain.model.ScheduleGroup
import com.englishadventure.domain.model.SkillMasterySnapshot
import com.englishadventure.domain.model.SkillState
import com.englishadventure.domain.model.SkillType
import com.englishadventure.domain.model.SourceType
import com.englishadventure.domain.model.SrsConfig
import com.englishadventure.domain.model.SrsRating
import com.englishadventure.domain.model.VerificationLevel
import com.englishadventure.domain.srs.Sm2Scheduler
import com.englishadventure.domain.srs.SrsScheduler
import com.englishadventure.domain.time.TimeNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

data class LearningWordItem(
    val orderIndex: Int = 0,
    val unitId: String = "",
    val unitOrderIndex: Int = 1,
    val unitTitleAr: String = "",
    val domainTag: String = "general",
    val senseId: String,
    val lexemeId: String,
    val surfaceForm: String,
    val partOfSpeech: String,
    val ipa: String?,
    val pronunciationAr: String? = null,
    val contextLabelAr: String,
    val targetDefinition: String,
    val primaryTranslation: String,
    val acceptedTranslations: List<String>,
    val exampleEn: String?,
    val examplePronAr: String? = null,
    val exampleAr: String?,
    val drawableResName: String?,
    val overallStatus: String,
    val coreReadinessIndex: Double,
    val nextDueAtMs: Long?,
    val repetitions: Int,
    val easeFactor: Double,
    val lapses: Int,
    val intervalDays: Double,
    val phase: String,
    val skills: Map<SkillType, SkillMasteryStateEntity>
)

class LearningRepository(
    private val context: Context,
    private val database: EnglishAdventureDatabase,
    private val scheduler: SrsScheduler = Sm2Scheduler(SrsConfig()),
    private val policy: MasteryPolicyConfig = MasteryPolicyConfig(),
    private val timeNormalizer: TimeNormalizer = TimeNormalizer(SrsConfig()),
    private val grader: AnswerGrader = AnswerGrader(),
    private val evaluator: MasteryEvaluator = MasteryEvaluator(policy),
    private val wallClockMs: () -> Long = { System.currentTimeMillis() },
    private val elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val bootSessionId: String = UUID.randomUUID().toString(),
    val profileId: String = BookContentPackLoader.DEFAULT_PROFILE_ID,
    val pathId: String = BookContentPackLoader.BOOK_PATH_ID
) {
    private val dao: EnglishAdventureDao = database.dao()
    private val prefs = context.getSharedPreferences("ea_device_meta", Context.MODE_PRIVATE)

    private val deviceId: String by lazy {
        prefs.getString(KEY_DEVICE_ID, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }
    }

    private var lastAnchor: BootClockAnchor? = null

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        BookContentPackLoader.seedIfMissing(context, database, wallClockMs())
    }

    fun observeUnits(): Flow<List<CurriculumUnitEntity>> = dao.observeUnits(pathId)

    fun observeWords(): Flow<List<LearningWordItem>> = combine(
        dao.observeUnitSenses(pathId),
        dao.observeTranslationsForPath(pathId),
        dao.observeAllExamples(),
        dao.observeWordProfiles(profileId, pathId),
        combine(
            dao.observeSkillStates(profileId, pathId),
            dao.observeSrsSchedules(profileId, pathId)
        ) { skills, schedules -> skills to schedules }
    ) { senses, translations, examples, profiles, (skills, schedules) ->
        val transBySense = translations.groupBy { it.senseId }
        val exBySense = examples.groupBy { it.senseId }
        val profileBySense = profiles.associateBy { it.senseId }
        val skillsBySense = skills.groupBy { it.senseId }
        val schedulesBySense = schedules.groupBy { it.senseId }

        senses.map { row: UnitSenseRow ->
            val senseTrans = transBySense[row.senseId].orEmpty()
            val primary = senseTrans.firstOrNull { it.isPrimary }?.translationText
                ?: senseTrans.firstOrNull()?.translationText
                ?: ""
            val accepted = senseTrans.filter { it.isAcceptedAnswer }.map { it.translationText }
            val ex = exBySense[row.senseId]?.firstOrNull()
            val profile = profileBySense[row.senseId]
            val recallSched = schedulesBySense[row.senseId]
                ?.firstOrNull { it.scheduleGroup == ScheduleGroup.PRODUCTION_RECALL.name }
            val skillMap = skillsBySense[row.senseId]
                .orEmpty()
                .mapNotNull { entity ->
                    runCatching { SkillType.valueOf(entity.skillType) to entity }.getOrNull()
                }
                .toMap()

            LearningWordItem(
                orderIndex = row.orderIndex,
                unitId = row.unitId,
                unitOrderIndex = row.unitOrderIndex,
                unitTitleAr = row.unitTitleAr,
                domainTag = row.domainTag,
                senseId = row.senseId,
                lexemeId = row.lexemeId,
                surfaceForm = row.surfaceForm,
                partOfSpeech = row.partOfSpeech,
                ipa = row.ipa,
                pronunciationAr = row.arabicPronunciation,
                contextLabelAr = row.contextLabelAr,
                targetDefinition = row.targetDefinition,
                primaryTranslation = primary,
                acceptedTranslations = accepted,
                exampleEn = ex?.sentenceText,
                examplePronAr = ex?.arabicPronunciation,
                exampleAr = ex?.supportTranslationAr,
                drawableResName = row.drawableResName,
                overallStatus = profile?.coreMeasuredStatus ?: "NEW",
                coreReadinessIndex = profile?.coreReadinessIndex ?: 0.0,
                nextDueAtMs = recallSched?.nextDueAtMs ?: profile?.nextEarliestDueAtMs,
                repetitions = recallSched?.repetitions ?: 0,
                easeFactor = recallSched?.easeFactor ?: 2.50,
                lapses = recallSched?.lapses ?: 0,
                intervalDays = recallSched?.intervalDays ?: 0.0,
                phase = recallSched?.phase ?: "NEW",
                skills = skillMap
            )
        }
    }

    fun observeRecentReviews(): Flow<List<ReviewEventEntity>> = dao.observeRecentReviews(profileId)

    suspend fun submitRecallAnswer(
        word: LearningWordItem,
        userAnswer: String,
        ttsAvailable: Boolean
    ): GradeResult = withContext(Dispatchers.IO) {
        val targetTrans = dao.getTranslationsForSenseInPath(pathId, word.senseId)
            .filter { it.isAcceptedAnswer }
            .map { it.translationText }
        val otherSenseTrans = dao.getOtherSenseTranslationsForLexeme(pathId, word.lexemeId, word.senseId)
            .filter { it.isAcceptedAnswer }
            .groupBy { it.senseId }
            .mapValues { (_, list) -> list.map { it.translationText } }

        val grade = grader.grade(
            rawUserAnswer = userAnswer,
            supportBcp47 = "ar",
            contextMode = ContextMode.DISAMBIGUATED_SINGLE_SENSE,
            targetSenseId = word.senseId,
            acceptedAnswersForTarget = targetTrans,
            acceptedAnswersByOtherSense = otherSenseTrans
        )

        recordEventAndRecompute(
            senseId = word.senseId,
            lexemeId = word.lexemeId,
            skillType = SkillType.RECALL,
            scheduleGroup = ScheduleGroup.PRODUCTION_RECALL,
            evidenceChannel = EvidenceChannel.ACTIVE_RECALL,
            sourceType = SourceType.TEST,
            outcome = grade.outcome,
            explicitRating = null,
            userAnswerText = userAnswer,
            ttsAvailable = ttsAvailable
        )
        grade
    }

    suspend fun submitFlashcardRating(
        word: LearningWordItem,
        rating: SrsRating,
        ttsAvailable: Boolean
    ) = withContext(Dispatchers.IO) {
        val outcome = if (rating == SrsRating.AGAIN) AnswerOutcome.WRONG else AnswerOutcome.CORRECT
        recordEventAndRecompute(
            senseId = word.senseId,
            lexemeId = word.lexemeId,
            skillType = SkillType.MEANING,
            scheduleGroup = ScheduleGroup.COMPREHENSION_VISUAL_MEANING,
            evidenceChannel = EvidenceChannel.OFFICIAL_ASSESSMENT,
            sourceType = SourceType.FLASHCARD,
            outcome = outcome,
            explicitRating = rating,
            userAnswerText = null,
            ttsAvailable = ttsAvailable
        )
    }

    suspend fun recordSelfPronunciationPractice(
        word: LearningWordItem,
        ttsAvailable: Boolean
    ) = withContext(Dispatchers.IO) {
        recordEventAndRecompute(
            senseId = word.senseId,
            lexemeId = word.lexemeId,
            skillType = SkillType.PRONUNCIATION,
            scheduleGroup = ScheduleGroup.AUDIO_COMPREHENSION,
            evidenceChannel = EvidenceChannel.SELF_REPORTED_PRONUNCIATION,
            sourceType = SourceType.FLASHCARD,
            outcome = AnswerOutcome.SELF_GOOD,
            explicitRating = null,
            userAnswerText = null,
            ttsAvailable = ttsAvailable
        )
    }

    /**
     * Records one of the V1 structured multiple-choice tests (Vocabulary, Image, Listening).
     * Uses SourceType.TEST + eligible EvidenceChannel so it genuinely updates Room skills & SM-2.
     *
     * Guard: LISTENING events are strictly rejected (returns false, zero DB/SRS writes) unless
     * device TTS is available AND audio playback actually succeeded for this question.
     */
    suspend fun submitChoiceTest(
        word: LearningWordItem,
        skillType: SkillType,
        scheduleGroup: ScheduleGroup,
        evidenceChannel: EvidenceChannel,
        isCorrect: Boolean,
        selectedLabel: String,
        ttsAvailable: Boolean,
        audioPlayed: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        if (skillType == SkillType.LISTENING && (!ttsAvailable || !audioPlayed)) {
            return@withContext false
        }
        val outcome = if (isCorrect) AnswerOutcome.CORRECT else AnswerOutcome.WRONG
        recordEventAndRecompute(
            senseId = word.senseId,
            lexemeId = word.lexemeId,
            skillType = skillType,
            scheduleGroup = scheduleGroup,
            evidenceChannel = evidenceChannel,
            sourceType = SourceType.TEST,
            outcome = outcome,
            explicitRating = null,
            userAnswerText = selectedLabel,
            ttsAvailable = ttsAvailable
        )
        true
    }

    /**
     * Records a V1 word game round (Picture->Word, Match, Listen->Word).
     * Strictly uses SourceType.GAME + EvidenceChannel.PRACTICE so SrsEligibilityMapper NEVER lets
     * game rounds corrupt official SM-2 scheduling or measured mastery.
     */
    suspend fun submitGamePractice(
        word: LearningWordItem,
        skillType: SkillType,
        isCorrect: Boolean,
        selectedLabel: String,
        ttsAvailable: Boolean,
        audioPlayed: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        if (skillType == SkillType.LISTENING && (!ttsAvailable || !audioPlayed)) {
            return@withContext false
        }
        val outcome = if (isCorrect) AnswerOutcome.CORRECT else AnswerOutcome.WRONG
        val scheduleGroup = when (skillType) {
            SkillType.LISTENING -> ScheduleGroup.AUDIO_COMPREHENSION
            SkillType.RECALL -> ScheduleGroup.PRODUCTION_RECALL
            else -> ScheduleGroup.COMPREHENSION_VISUAL_MEANING
        }
        recordEventAndRecompute(
            senseId = word.senseId,
            lexemeId = word.lexemeId,
            skillType = skillType,
            scheduleGroup = scheduleGroup,
            evidenceChannel = EvidenceChannel.PRACTICE,
            sourceType = SourceType.GAME,
            outcome = outcome,
            explicitRating = null,
            userAnswerText = selectedLabel,
            ttsAvailable = ttsAvailable
        )
        true
    }

    fun currentTimeMs(): Long = wallClockMs()

    private suspend fun recordEventAndRecompute(
        senseId: String,
        lexemeId: String,
        skillType: SkillType,
        scheduleGroup: ScheduleGroup,
        evidenceChannel: EvidenceChannel,
        sourceType: SourceType,
        outcome: AnswerOutcome,
        explicitRating: SrsRating?,
        userAnswerText: String?,
        ttsAvailable: Boolean
    ) {
        val nowRaw = wallClockMs()
        val elapsedNow = elapsedRealtimeMs()
        val normalizedTime = timeNormalizer.normalize(
            ClockInput(
                rawWallTimeMs = nowRaw,
                elapsedRealtimeMs = elapsedNow,
                bootSessionId = bootSessionId,
                hasSyncedOffset = false,
                serverClockOffsetMs = 0L,
                lastAnchor = lastAnchor
            )
        )
        lastAnchor = BootClockAnchor(
            bootSessionId = bootSessionId,
            lastElapsedRealtimeMs = elapsedNow,
            lastEffectiveReviewedAtMs = normalizedTime.effectiveReviewedAtMs,
            lastRawWallTimeMs = nowRaw
        )

        val settings = dao.getUserSettings(profileId)
        val nextSeq = settings?.nextDeviceSeq ?: 1L
        dao.updateNextDeviceSeq(profileId, nextSeq + 1L, normalizedTime.effectiveReviewedAtMs)

        // Ensure parent word profile exists before inserting dependent FK rows.
        val existingProfile = dao.getWordProfile(profileId, pathId, senseId)
        if (existingProfile == null) {
            dao.upsertWordProfile(
                WordLearningProfileEntity(
                    localProfileId = profileId,
                    pathId = pathId,
                    senseId = senseId,
                    lexemeId = lexemeId,
                    learningBcp47 = "en",
                    coreMeasuredStatus = "NEW",
                    coreReadinessIndex = 0.0,
                    missingConditionalSkillsCsv = if (ttsAvailable) "" else SkillType.LISTENING.name,
                    pronunciationSelfState = SkillState.NOT_ASSESSED.name,
                    distinctDaysPracticed = 0,
                    exposureCount = 0,
                    nextEarliestDueAtMs = null,
                    policyVersion = policy.policyVersion,
                    updatedAt = normalizedTime.effectiveReviewedAtMs
                )
            )
        }

        val event = ReviewEventEntity(
            eventId = UUID.randomUUID().toString(),
            localProfileId = profileId,
            pathId = pathId,
            senseId = senseId,
            lexemeId = lexemeId,
            skillType = skillType.name,
            scheduleGroup = scheduleGroup.name,
            evidenceChannel = evidenceChannel.name,
            sourceType = sourceType.name,
            outcome = outcome.name,
            explicitRating = explicitRating?.value,
            rawClientWallTimeMs = normalizedTime.rawClientWallTimeMs,
            clockOffsetSnapshotMs = normalizedTime.clockOffsetSnapshotMs,
            effectiveReviewedAtMs = normalizedTime.effectiveReviewedAtMs,
            clockQuality = normalizedTime.clockQuality.name,
            hasSyncedOffset = normalizedTime.hasSyncedOffset,
            originDeviceId = deviceId,
            originDeviceSeq = nextSeq,
            historyEpoch = 1L,
            isFrozen = true,
            userAnswerText = userAnswerText
        )
        dao.insertReviewEvent(event)

        // Recompute deterministic SRS state & 5-state skill mastery from immutable event log
        val allEvents = dao.getEventsForSense(profileId, pathId, senseId).map { it.toDomain() }
        val groupEvents = allEvents.filter { it.scheduleGroup == scheduleGroup }
        val srsState = scheduler.replay(groupEvents, activeHistoryEpoch = 1L)

        dao.upsertSrsSchedule(
            SrsScheduleStateEntity(
                localProfileId = profileId,
                pathId = pathId,
                senseId = senseId,
                scheduleGroup = scheduleGroup.name,
                algorithmId = scheduler.algorithmId,
                algorithmVersion = scheduler.algorithmVersion,
                phase = srsState.phase.name,
                repetitions = srsState.repetitions,
                lapses = srsState.lapses,
                easeFactor = srsState.easeFactor,
                intervalDays = srsState.intervalDays,
                preLapseIntervalDays = srsState.preLapseIntervalDays,
                relearnSuccessCount = srsState.relearnSuccessCount,
                hardStepCount = srsState.hardStepCount,
                lastEffectiveReviewedAtMs = srsState.lastEffectiveReviewedAtMs,
                nextDueAtMs = srsState.nextDueAtMs,
                lastAppliedBurstId = srsState.lastAppliedBurstId,
                recomputedDigest = srsState.recomputedDigest
            )
        )

        dao.clearBurstAuditForGroup(profileId, pathId, senseId, scheduleGroup.name)
        for (burst in srsState.appliedBurstHistory) {
            dao.upsertBurstAudit(
                SrsBurstAuditEntity(
                    burstId = burst.burstId,
                    localProfileId = profileId,
                    pathId = pathId,
                    senseId = senseId,
                    scheduleGroup = scheduleGroup.name,
                    anchorEffectiveMs = burst.anchorEffectiveMs,
                    endEffectiveMs = burst.endEffectiveMs,
                    appliedRating = burst.appliedRating.value,
                    memberEventIdsCsv = burst.memberEventIds.joinToString(",")
                )
            )
        }

        // Rebuild all 6 architectural skill states cleanly (SENTENCE_USAGE is deferred in V1).
        val zone = ZoneId.systemDefault()
        val skillSnapshots = mutableMapOf<SkillType, SkillMasterySnapshot>()
        val trackedSkills = listOf(
            SkillType.VISUAL_RECOGNITION,
            SkillType.MEANING,
            SkillType.LISTENING,
            SkillType.PRONUNCIATION,
            SkillType.SENTENCE_USAGE,
            SkillType.RECALL
        )
        for (skill in trackedSkills) {
            val evs = when (skill) {
                SkillType.PRONUNCIATION -> allEvents.filter { it.skillType == skill }
                SkillType.SENTENCE_USAGE -> emptyList() // Deferred in V1 — never falsely assessed
                else -> allEvents.filter {
                    it.skillType == skill &&
                        (it.sourceType == SourceType.TEST || it.sourceType == SourceType.FLASHCARD) &&
                        it.evidenceChannel != EvidenceChannel.PRACTICE &&
                        it.evidenceChannel != EvidenceChannel.EXPOSURE &&
                        it.evidenceChannel != EvidenceChannel.SELF_REPORTED_PRONUNCIATION
                }
            }
            val isAvailable = when (skill) {
                SkillType.LISTENING -> ttsAvailable
                SkillType.SENTENCE_USAGE -> false // Deferred in V1
                else -> true
            }
            val verification = when (skill) {
                SkillType.PRONUNCIATION -> VerificationLevel.SELF_REPORTED
                SkillType.SENTENCE_USAGE -> VerificationLevel.UNMEASURED
                else -> if (evs.isNotEmpty()) VerificationLevel.ASSESSED else VerificationLevel.UNMEASURED
            }
            val correctCount = evs.count {
                it.outcome == AnswerOutcome.CORRECT || it.outcome == AnswerOutcome.SELF_GOOD
            }
            val distinctDays = evs.map {
                Instant.ofEpochMilli(it.effectiveReviewedAtMs).atZone(zone).toLocalDate()
            }.toSet().size
            val lastWrong = evs.lastOrNull()?.let {
                it.outcome == AnswerOutcome.WRONG || it.outcome == AnswerOutcome.WRONG_CONTEXT_SENSE
            } ?: false

            val state = evaluator.evaluateSkillState(
                skillType = skill,
                isAvailable = isAvailable,
                verificationLevel = verification,
                totalCorrect = correctCount,
                totalAttempts = evs.size,
                distinctDays = distinctDays,
                lastAssessedWrong = lastWrong
            )
            val scorePct = if (verification == VerificationLevel.ASSESSED && evs.isNotEmpty()) {
                (correctCount.toDouble() / evs.size.toDouble()) * 100.0
            } else {
                null
            }
            val lastAt = evs.lastOrNull()?.effectiveReviewedAtMs

            dao.upsertSkillState(
                SkillMasteryStateEntity(
                    localProfileId = profileId,
                    pathId = pathId,
                    senseId = senseId,
                    skillType = skill.name,
                    skillState = state.name,
                    verificationLevel = verification.name,
                    score = scorePct,
                    evidenceCount = evs.size,
                    totalCorrect = correctCount,
                    totalAttempts = evs.size,
                    distinctDays = distinctDays,
                    lastPracticedAtMs = lastAt
                )
            )
            skillSnapshots[skill] = SkillMasterySnapshot(
                skillType = skill,
                state = state,
                verificationLevel = verification,
                score = scorePct,
                evidenceCount = evs.size,
                totalCorrect = correctCount,
                totalAttempts = evs.size,
                distinctDays = distinctDays
            )
        }

        val allSchedulesForSense = dao.getSrsSchedulesForSense(profileId, pathId, senseId)
        val earliestDueAtMs = allSchedulesForSense.mapNotNull { it.nextDueAtMs }.minOrNull()
        val maxCoreIntervalDays = allSchedulesForSense.maxOfOrNull { it.intervalDays } ?: 0.0

        val allDistinctDays = allEvents.map {
            Instant.ofEpochMilli(it.effectiveReviewedAtMs).atZone(zone).toLocalDate()
        }.toSet().size
        val eval = evaluator.evaluateWord(
            skills = skillSnapshots,
            maxCoreIntervalDays = maxCoreIntervalDays
        )
        val pronState = skillSnapshots[SkillType.PRONUNCIATION]?.state ?: SkillState.NOT_ASSESSED

        dao.upsertWordProfile(
            WordLearningProfileEntity(
                localProfileId = profileId,
                pathId = pathId,
                senseId = senseId,
                lexemeId = lexemeId,
                learningBcp47 = "en",
                coreMeasuredStatus = eval.overallStatus.name,
                coreReadinessIndex = eval.coreReadinessIndex,
                missingConditionalSkillsCsv = eval.missingConditionalSkills.joinToString(",") { it.name },
                pronunciationSelfState = pronState.name,
                distinctDaysPracticed = allDistinctDays,
                exposureCount = (existingProfile?.exposureCount ?: 0) + 1,
                nextEarliestDueAtMs = earliestDueAtMs,
                policyVersion = policy.policyVersion,
                updatedAt = normalizedTime.effectiveReviewedAtMs
            )
        )
    }

    private fun ReviewEventEntity.toDomain(): ReviewEventRecord = ReviewEventRecord(
        eventId = eventId,
        localProfileId = localProfileId,
        pathId = pathId,
        senseId = senseId,
        lexemeId = lexemeId,
        skillType = SkillType.valueOf(skillType),
        scheduleGroup = ScheduleGroup.valueOf(scheduleGroup),
        evidenceChannel = EvidenceChannel.valueOf(evidenceChannel),
        sourceType = SourceType.valueOf(sourceType),
        outcome = AnswerOutcome.valueOf(outcome),
        explicitRating = explicitRating?.let(SrsRating::fromValue),
        rawClientWallTimeMs = rawClientWallTimeMs,
        clockOffsetSnapshotMs = clockOffsetSnapshotMs,
        effectiveReviewedAtMs = effectiveReviewedAtMs,
        clockQuality = ClockQuality.valueOf(clockQuality),
        hasSyncedOffset = hasSyncedOffset,
        originDeviceId = originDeviceId,
        originDeviceSeq = originDeviceSeq,
        historyEpoch = historyEpoch,
        isFrozen = isFrozen
    )

    companion object {
        private const val KEY_DEVICE_ID = "ea_device_id"
    }
}
