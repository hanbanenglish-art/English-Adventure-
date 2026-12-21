package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.EnglishAdventureDatabase
import com.example.data.repository.LearningRepository
import com.example.data.seed.BookContentPackLoader
import com.englishadventure.domain.model.AnswerOutcome
import com.englishadventure.domain.model.SrsRating
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BookContentPackLoaderTest {

    private lateinit var context: Context
    private lateinit var db: EnglishAdventureDatabase
    private lateinit var repo: LearningRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, EnglishAdventureDatabase::class.java)
            .addCallback(EnglishAdventureDatabase.IntegrityCallback)
            .allowMainThreadQueries()
            .build()
        repo = LearningRepository(
            context = context,
            database = db,
            wallClockMs = { 1_700_000_000_000L },
            elapsedRealtimeMs = { 15_000L },
            bootSessionId = "book-test-boot"
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun loadsAll35ChaptersAnd700DistinctEntriesWithValidSchema() = runBlocking {
        repo.ensureInitialized()
        val units = repo.observeUnits().first()
        val words = repo.observeWords().first()

        assertEquals(35, units.size)
        assertEquals(700, words.size)
        assertEquals(700, words.map { it.senseId }.toSet().size)
        assertEquals(700, words.map { it.lexemeId }.toSet().size)

        // Verify key entries verbatim including #1, #27 (wrapped), #285 (merged), and #700
        val w1 = words.first { it.senseId == "sense_book_001" }
        assertEquals("I", w1.surfaceForm)
        assertEquals("آي", w1.pronunciationAr)
        assertEquals("أَنَا", w1.primaryTranslation)
        assertEquals("I am ready", w1.exampleEn)
        assertEquals("آي أَمْ رِيدِي", w1.examplePronAr)
        assertEquals("أنا جاهز", w1.exampleAr)

        val w27 = words.first { it.senseId == "sense_book_027" }
        assertEquals("Know", w27.surfaceForm)
        assertEquals("أنا أعرف الإجابة", w27.exampleAr)

        val w285 = words.first { it.senseId == "sense_book_285" }
        assertEquals("Website", w285.surfaceForm)
        assertEquals("وِبْسَايْتْ", w285.pronunciationAr)
        assertEquals("An important website", w285.exampleEn)
        assertEquals("موقع إلكتروني مهم", w285.exampleAr)

        val w700 = words.first { it.senseId == "sense_book_700" }
        assertEquals("Future", w700.surfaceForm)
        assertEquals("مستقبل مشرق", w700.exampleAr)
        assertEquals(35, w700.unitOrderIndex)
    }

    @Test
    fun similarMeaningWordsKeepIndependentProgressAndIds() = runBlocking {
        repo.ensureInitialized()
        val words = repo.observeWords().first()

        val library = words.first { it.senseId == "sense_book_439" }
        val bookstore = words.first { it.senseId == "sense_book_621" }
        assertEquals("Library", library.surfaceForm)
        assertEquals("Bookstore", bookstore.surfaceForm)
        assertEquals("مَكْتَبَةٌ", library.primaryTranslation)
        assertEquals("مَكْتَبَةٌ", bookstore.primaryTranslation)

        val grade = repo.submitRecallAnswer(library, "مكتبة", ttsAvailable = true)
        assertEquals(AnswerOutcome.CORRECT, grade.outcome)
        repo.submitFlashcardRating(library, SrsRating.GOOD, ttsAvailable = true)

        val after = repo.observeWords().first()
        val libAfter = after.first { it.senseId == "sense_book_439" }
        val bookAfter = after.first { it.senseId == "sense_book_621" }
        assertNotNull(libAfter.nextDueAtMs)
        assertTrue(libAfter.overallStatus != "NEW")
        // Bookstore MUST remain completely untouched!
        assertEquals("NEW", bookAfter.overallStatus)
        assertEquals(0, bookAfter.repetitions)
    }

    @Test
    fun bookPackAndProgressPersistAcrossFileReopen() = runBlocking<Unit> {
        val dbFile = File(context.cacheDir, "ea_book_restart_test.db")
        if (dbFile.exists()) dbFile.delete()

        val firstDb = Room.databaseBuilder(context, EnglishAdventureDatabase::class.java, dbFile.absolutePath)
            .addCallback(EnglishAdventureDatabase.IntegrityCallback)
            .allowMainThreadQueries()
            .build()
        val firstRepo = LearningRepository(
            context = context,
            database = firstDb,
            wallClockMs = { 1_700_000_000_000L },
            elapsedRealtimeMs = { 10_000L },
            bootSessionId = "book-boot-1"
        )
        val summary = BookContentPackLoader.seedIfMissing(context, firstDb, 1_700_000_000_000L)
        assertNotNull(summary)
        assertEquals(35, summary!!.chaptersImported)
        assertEquals(700, summary.entriesImported)

        val w1 = firstRepo.observeWords().first().first { it.senseId == "sense_book_001" }
        firstRepo.submitFlashcardRating(w1, SrsRating.GOOD, ttsAvailable = true)
        val savedDue = firstRepo.observeWords().first().first { it.senseId == "sense_book_001" }.nextDueAtMs
        assertNotNull(savedDue)
        firstDb.close()

        val secondDb = Room.databaseBuilder(context, EnglishAdventureDatabase::class.java, dbFile.absolutePath)
            .addCallback(EnglishAdventureDatabase.IntegrityCallback)
            .allowMainThreadQueries()
            .build()
        val secondRepo = LearningRepository(
            context = context,
            database = secondDb,
            wallClockMs = { 1_700_000_060_000L },
            elapsedRealtimeMs = { 70_000L },
            bootSessionId = "book-boot-2"
        )
        // Must be idempotent (returns null on second call)
        assertEquals(null, BookContentPackLoader.seedIfMissing(context, secondDb, 1_700_000_060_000L))
        val after = secondRepo.observeWords().first()
        assertEquals(700, after.size)
        val w1After = after.first { it.senseId == "sense_book_001" }
        assertEquals(savedDue, w1After.nextDueAtMs)
        assertTrue(w1After.overallStatus != "NEW")
        secondDb.close()
        dbFile.delete()
    }
}
