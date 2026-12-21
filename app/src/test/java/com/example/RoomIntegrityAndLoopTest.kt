package com.example

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.EnglishAdventureDatabase
import com.example.data.db.LanguageEntity
import com.example.data.db.LanguagePackEntity
import com.example.data.db.ReviewEventEntity
import com.example.data.db.SenseTranslationEntity
import com.example.data.db.UnitVocabularyRefEntity
import com.example.data.repository.LearningRepository
import com.example.data.seed.DemoArchitecturePack
import com.englishadventure.domain.model.AnswerOutcome
import com.englishadventure.domain.model.EvidenceChannel
import com.englishadventure.domain.model.ScheduleGroup
import com.englishadventure.domain.model.SkillType
import com.englishadventure.domain.model.SourceType
import com.englishadventure.domain.model.SrsRating
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomIntegrityAndLoopTest {

    private lateinit var context: Context
    private lateinit var db: EnglishAdventureDatabase
    private lateinit var repository: LearningRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, EnglishAdventureDatabase::class.java)
            .addCallback(EnglishAdventureDatabase.IntegrityCallback)
            .allowMainThreadQueries()
            .build()
        repository = LearningRepository(
            context = context,
            database = db,
            wallClockMs = { 1_700_000_000_000L },
            elapsedRealtimeMs = { 10_000L },
            bootSessionId = "test-boot-1",
            profileId = DemoArchitecturePack.DEFAULT_PROFILE_ID,
            pathId = DemoArchitecturePack.DEMO_PATH_ID
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun sqliteRejectsUnitVocabRefUsingMediaPackType() = runBlocking {
        DemoArchitecturePack.seedIfEmpty(db.dao())
        try {
            db.dao().insertUnitVocabRefStrict(
                UnitVocabularyRefEntity(
                    unitId = DemoArchitecturePack.DEMO_UNIT_ID,
                    pathId = DemoArchitecturePack.DEMO_PATH_ID,
                    packId = DemoArchitecturePack.DEMO_MEDIA_PACK_ID,
                    basePackType = "MEDIA",
                    learningBcp47 = "en",
                    senseId = "sense_water_drink",
                    orderIndex = 99
                )
            )
            fail("Expected SQLiteConstraintException when inserting MEDIA pack into unit_vocabulary_refs")
        } catch (_: SQLiteConstraintException) {
            // Expected!
        }
    }

    @Test
    fun sqliteRejectsTranslationWithWrongTargetLanguage() = runBlocking {
        DemoArchitecturePack.seedIfEmpty(db.dao())
        db.dao().insertLanguage(
            LanguageEntity(
                bcp47 = "fr",
                englishName = "French",
                nativeName = "Français",
                script = "Latn",
                textDirection = "LTR",
                hasDiacritics = true,
                supportsDeviceTts = true
            )
        )
        db.dao().insertPack(
            LanguagePackEntity(
                packId = "fake_gloss_fr_ar",
                packType = "GLOSSARY",
                targetBcp47 = "fr",
                supportBcp47 = "ar",
                version = 1,
                schemaVersion = 1,
                sha256 = "fake",
                installState = "INSTALLED",
                installedAt = 1L
            )
        )
        try {
            db.dao().insertTranslationStrict(
                SenseTranslationEntity(
                    translationId = "bad_tr",
                    senseId = "sense_bank_finance", // belongs to 'en', NOT 'fr'!
                    packId = "fake_gloss_fr_ar",
                    packType = "GLOSSARY",
                    targetBcp47 = "fr",
                    supportBcp47 = "ar",
                    translationText = "بنك",
                    normalizedText = "بنك",
                    isPrimary = false,
                    isAcceptedAnswer = true
                )
            )
            fail("Expected SQLiteConstraintException for mismatched sense target_bcp47")
        } catch (_: SQLiteConstraintException) {
            // Expected!
        }
    }

    @Test
    fun frozenReviewEventTimeCannotBeMutated() = runBlocking {
        DemoArchitecturePack.seedIfEmpty(db.dao())
        db.dao().insertReviewEvent(
            ReviewEventEntity(
                eventId = "ev-frozen-1",
                localProfileId = DemoArchitecturePack.DEFAULT_PROFILE_ID,
                pathId = DemoArchitecturePack.DEMO_PATH_ID,
                senseId = "sense_water_drink",
                lexemeId = "lex_en_water",
                skillType = "RECALL",
                scheduleGroup = "PRODUCTION_RECALL",
                evidenceChannel = "ACTIVE_RECALL",
                sourceType = "TEST",
                outcome = "CORRECT",
                explicitRating = null,
                rawClientWallTimeMs = 1_000L,
                clockOffsetSnapshotMs = 0L,
                effectiveReviewedAtMs = 1_000L,
                clockQuality = "UNVERIFIED_OFFLINE",
                hasSyncedOffset = false,
                originDeviceId = "dev-1",
                originDeviceSeq = 1L,
                historyEpoch = 1L,
                isFrozen = true
            )
        )
        try {
            db.dao().attemptMutateFrozenEventTime("ev-frozen-1", 999_999L)
            fail("Expected SQLiteConstraintException from freeze trigger")
        } catch (_: SQLiteConstraintException) {
            // Expected!
        }
    }

    @Test
    fun fullLearningLoopPersistsRecallAndPolysemySeparately() = runBlocking {
        DemoArchitecturePack.seedIfEmpty(db.dao())
        val initialWords = repository.observeWords().first()
        assertEquals(3, initialWords.size)

        val bankFinance = initialWords.first { it.senseId == "sense_bank_finance" }
        val bankRiver = initialWords.first { it.senseId == "sense_bank_river" }

        // Wrong context meaning for finance bank -> WRONG_CONTEXT_SENSE!
        val wrongCtx = repository.submitRecallAnswer(bankFinance, "ضفة نهر", ttsAvailable = false)
        assertEquals(AnswerOutcome.WRONG_CONTEXT_SENSE, wrongCtx.outcome)

        // Accepted synonym for finance bank -> CORRECT!
        val correct = repository.submitRecallAnswer(bankFinance, "بنك", ttsAvailable = false)
        assertEquals(AnswerOutcome.CORRECT, correct.outcome)

        // Rate flashcard on finance bank
        repository.submitFlashcardRating(bankFinance, SrsRating.GOOD, ttsAvailable = false)

        val afterWords = repository.observeWords().first()
        val financeAfter = afterWords.first { it.senseId == "sense_bank_finance" }
        val riverAfter = afterWords.first { it.senseId == "sense_bank_river" }

        assertNotNull(financeAfter.nextDueAtMs)
        assertTrue(financeAfter.overallStatus != "NEW")
        // Verify polysemy isolation: river bank MUST remain untouched NEW!
        assertEquals("NEW", riverAfter.overallStatus)
        assertEquals(0, riverAfter.repetitions)
    }

    @Test
    fun progressPersistsAcrossDatabaseCloseAndReopen() = runBlocking<Unit> {
        val dbFile = File(context.cacheDir, "ea_restart_test.db")
        if (dbFile.exists()) dbFile.delete()

        val firstDb = Room.databaseBuilder(context, EnglishAdventureDatabase::class.java, dbFile.absolutePath)
            .addCallback(EnglishAdventureDatabase.IntegrityCallback)
            .allowMainThreadQueries()
            .build()
        val firstRepo = LearningRepository(
            context = context,
            database = firstDb,
            wallClockMs = { 1_700_000_000_000L },
            elapsedRealtimeMs = { 12_000L },
            bootSessionId = "boot-a",
            profileId = DemoArchitecturePack.DEFAULT_PROFILE_ID,
            pathId = DemoArchitecturePack.DEMO_PATH_ID
        )
        DemoArchitecturePack.seedIfEmpty(firstDb.dao())
        val water = firstRepo.observeWords().first().first { it.senseId == "sense_water_drink" }
        val bankFin = firstRepo.observeWords().first().first { it.senseId == "sense_bank_finance" }
        val grade = firstRepo.submitRecallAnswer(bankFin, "مصرف", ttsAvailable = true)
        assertEquals(AnswerOutcome.CORRECT, grade.outcome)
        firstRepo.submitFlashcardRating(water, SrsRating.GOOD, ttsAvailable = true)
        val savedDueBefore = firstRepo.observeWords().first().first { it.senseId == "sense_water_drink" }.nextDueAtMs
        assertNotNull(savedDueBefore)
        firstDb.close()

        // Simulate app restart by reopening the exact SQLite file in a brand-new Room instance.
        val reopenedDb = Room.databaseBuilder(context, EnglishAdventureDatabase::class.java, dbFile.absolutePath)
            .addCallback(EnglishAdventureDatabase.IntegrityCallback)
            .allowMainThreadQueries()
            .build()
        val reopenedRepo = LearningRepository(
            context = context,
            database = reopenedDb,
            wallClockMs = { 1_700_000_060_000L },
            elapsedRealtimeMs = { 72_000L },
            bootSessionId = "boot-b",
            profileId = DemoArchitecturePack.DEFAULT_PROFILE_ID,
            pathId = DemoArchitecturePack.DEMO_PATH_ID
        )
        val afterRestart = reopenedRepo.observeWords().first()
        val finAfter = afterRestart.first { it.senseId == "sense_bank_finance" }
        val riverAfter = afterRestart.first { it.senseId == "sense_bank_river" }
        val waterAfter = afterRestart.first { it.senseId == "sense_water_drink" }
        val eventsAfter = reopenedRepo.observeRecentReviews().first()

        assertTrue(finAfter.overallStatus != "NEW")
        assertEquals("NEW", riverAfter.overallStatus)
        assertEquals(savedDueBefore, waterAfter.nextDueAtMs)
        assertTrue(eventsAfter.size >= 2)
        reopenedDb.close()
        dbFile.delete()
    }

    @Test
    fun gameEventsDoNotMutateSrsOrMeasuredMastery() = runBlocking {
        DemoArchitecturePack.seedIfEmpty(db.dao())
        val water = repository.observeWords().first().first { it.senseId == "sense_water_drink" }

        repository.submitGamePractice(
            word = water,
            skillType = SkillType.VISUAL_RECOGNITION,
            isCorrect = true,
            selectedLabel = "water",
            ttsAvailable = false
        )

        val afterWord = repository.observeWords().first().first { it.senseId == "sense_water_drink" }
        val reviews = repository.observeRecentReviews().first()
        assertEquals(1, reviews.count { it.sourceType == SourceType.GAME.name })
        // Must remain unscheduled & unmeasured by SRS / mastery
        assertEquals("NEW", afterWord.overallStatus)
        assertEquals(0, afterWord.repetitions)
        org.junit.Assert.assertNull(afterWord.nextDueAtMs)
    }

    @Test
    fun allFourV1TestsPersistDistinctSkills() = runBlocking {
        DemoArchitecturePack.seedIfEmpty(db.dao())
        val water = repository.observeWords().first().first { it.senseId == "sense_water_drink" }

        repository.submitChoiceTest(water, SkillType.MEANING, ScheduleGroup.COMPREHENSION_VISUAL_MEANING, EvidenceChannel.OFFICIAL_ASSESSMENT, true, "ماء", true)
        repository.submitChoiceTest(water, SkillType.VISUAL_RECOGNITION, ScheduleGroup.COMPREHENSION_VISUAL_MEANING, EvidenceChannel.OFFICIAL_ASSESSMENT, true, "water", true)
        repository.submitChoiceTest(water, SkillType.LISTENING, ScheduleGroup.AUDIO_COMPREHENSION, EvidenceChannel.AUDIO_COMPREHENSION, true, "water", true)
        repository.submitRecallAnswer(water, "ماء", ttsAvailable = true)

        val after = repository.observeWords().first().first { it.senseId == "sense_water_drink" }
        assertEquals("ASSESSED", after.skills[SkillType.MEANING]?.verificationLevel)
        assertEquals("ASSESSED", after.skills[SkillType.VISUAL_RECOGNITION]?.verificationLevel)
        assertEquals("ASSESSED", after.skills[SkillType.LISTENING]?.verificationLevel)
        assertEquals("ASSESSED", after.skills[SkillType.RECALL]?.verificationLevel)
        assertEquals("SELF_REPORTED", after.skills[SkillType.PRONUNCIATION]?.verificationLevel)
        assertEquals("NOT_AVAILABLE", after.skills[SkillType.SENTENCE_USAGE]?.skillState)
        assertEquals("UNMEASURED", after.skills[SkillType.SENTENCE_USAGE]?.verificationLevel)
    }

    @Test
    fun listeningTestRejectedWhenAudioUnavailableOrNotPlayed() = runBlocking {
        DemoArchitecturePack.seedIfEmpty(db.dao())
        val water = repository.observeWords().first().first { it.senseId == "sense_water_drink" }

        val savedNoTts = repository.submitChoiceTest(
            word = water,
            skillType = SkillType.LISTENING,
            scheduleGroup = ScheduleGroup.AUDIO_COMPREHENSION,
            evidenceChannel = EvidenceChannel.AUDIO_COMPREHENSION,
            isCorrect = true,
            selectedLabel = "water",
            ttsAvailable = false,
            audioPlayed = false
        )
        val savedNotPlayed = repository.submitChoiceTest(
            word = water,
            skillType = SkillType.LISTENING,
            scheduleGroup = ScheduleGroup.AUDIO_COMPREHENSION,
            evidenceChannel = EvidenceChannel.AUDIO_COMPREHENSION,
            isCorrect = true,
            selectedLabel = "water",
            ttsAvailable = true,
            audioPlayed = false
        )
        val savedGameNoAudio = repository.submitGamePractice(
            word = water,
            skillType = SkillType.LISTENING,
            isCorrect = true,
            selectedLabel = "water",
            ttsAvailable = true,
            audioPlayed = false
        )

        assertEquals(false, savedNoTts)
        assertEquals(false, savedNotPlayed)
        assertEquals(false, savedGameNoAudio)
        val after = repository.observeWords().first().first { it.senseId == "sense_water_drink" }
        val events = repository.observeRecentReviews().first()
        assertEquals(0, events.size)
        assertEquals("NEW", after.overallStatus)
        assertEquals(0, after.repetitions)
        org.junit.Assert.assertNull(after.nextDueAtMs)
    }

    @Test
    fun sentenceUsageTrackedAsDeferredNotAvailableInV1() = runBlocking {
        DemoArchitecturePack.seedIfEmpty(db.dao())
        val bankFin = repository.observeWords().first().first { it.senseId == "sense_bank_finance" }
        repository.submitRecallAnswer(bankFin, "مصرف", ttsAvailable = true)

        val after = repository.observeWords().first().first { it.senseId == "sense_bank_finance" }
        assertEquals(6, after.skills.size)
        val sentenceSkill = after.skills[SkillType.SENTENCE_USAGE]
        assertNotNull(sentenceSkill)
        assertEquals("NOT_AVAILABLE", sentenceSkill!!.skillState)
        assertEquals("UNMEASURED", sentenceSkill.verificationLevel)
        assertEquals(0, sentenceSkill.evidenceCount)
    }
}
