package com.example.ui

import android.app.Application
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.CurriculumUnitEntity
import com.example.data.db.EnglishAdventureDatabase
import com.example.data.db.ReviewEventEntity
import com.example.data.repository.LearningRepository
import com.example.data.repository.LearningWordItem
import com.englishadventure.domain.grading.GradeResult
import com.englishadventure.domain.grading.TextNormalizer
import com.englishadventure.domain.model.EvidenceChannel
import com.englishadventure.domain.model.ScheduleGroup
import com.englishadventure.domain.model.SkillType
import com.englishadventure.domain.model.SrsRating
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class AppTab { LEARN, TESTS, GAMES, PROGRESS }

enum class QueueFilter { ALL, DUE_ONLY }

enum class TestMode { VOCABULARY, IMAGE, LISTENING, RECALL }

enum class GameMode { PICTURE_TO_WORD, WORD_PICTURE_MATCH, LISTEN_TO_WORD }

enum class ProgressFilter { ALL, DUE, NEEDS_WORK, MASTERED }

const val ALL_CHAPTERS_ID = "ALL"

data class ChapterSummary(
    val unitId: String,
    val orderIndex: Int,
    val titleAr: String,
    val titleEn: String,
    val totalWords: Int,
    val startedWords: Int,
    val masteredWords: Int,
    val dueWords: Int
)

data class ChoiceFeedback(
    val targetSenseId: String,
    val selectedSenseId: String,
    val isCorrect: Boolean
)

data class MatchGameState(
    val leftWords: List<LearningWordItem> = emptyList(),
    val rightImages: List<LearningWordItem> = emptyList(),
    val selectedWordSenseId: String? = null,
    val matchedSenseIds: Set<String> = emptySet(),
    val wrongPairPulse: Boolean = false,
    val isComplete: Boolean = false
)

data class MainUiState(
    val isLoading: Boolean = true,
    val selectedTab: AppTab = AppTab.LEARN,
    val chapters: List<CurriculumUnitEntity> = emptyList(),
    val selectedUnitId: String = ALL_CHAPTERS_ID,
    val isChapterSheetOpen: Boolean = false,
    val words: List<LearningWordItem> = emptyList(),
    val currentTimeMs: Long = System.currentTimeMillis(),
    val queueFilter: QueueFilter = QueueFilter.ALL,
    val currentIndex: Int = 0,
    val isMeaningRevealed: Boolean = false,
    // Tests
    val testMode: TestMode = TestMode.VOCABULARY,
    val testQuestionIndex: Int = 0,
    val testOptions: List<LearningWordItem> = emptyList(),
    val testChoiceFeedback: ChoiceFeedback? = null,
    val testHasPlayedAudio: Boolean = false,
    val isSubmittingTest: Boolean = false,
    val recallInput: String = "",
    val lastGrade: GradeResult? = null,
    val isSubmittingRecall: Boolean = false,
    // Games
    val gameMode: GameMode = GameMode.PICTURE_TO_WORD,
    val gameQuestionIndex: Int = 0,
    val gameOptions: List<LearningWordItem> = emptyList(),
    val gameChoiceFeedback: ChoiceFeedback? = null,
    val gameHasPlayedAudio: Boolean = false,
    val isSubmittingGame: Boolean = false,
    val gameScore: Int = 0,
    val gameStreak: Int = 0,
    val matchRoundSeed: Int = 0,
    val matchState: MatchGameState = MatchGameState(),
    // Progress & Feedback
    val progressFilter: ProgressFilter = ProgressFilter.ALL,
    val progressSearchQuery: String = "",
    val feedbackBanner: String? = null,
    val ttsErrorMessage: Boolean = false,
    val recentReviews: List<ReviewEventEntity> = emptyList(),
    val ttsAvailable: Boolean = false
) {
    val activeChapter: CurriculumUnitEntity?
        get() = if (selectedUnitId == ALL_CHAPTERS_ID) null
        else chapters.firstOrNull { it.unitId == selectedUnitId }

    val chapterWords: List<LearningWordItem>
        get() = if (selectedUnitId == ALL_CHAPTERS_ID) words
        else words.filter { it.unitId == selectedUnitId }

    val dueWords: List<LearningWordItem>
        get() = words.filter { w ->
            w.nextDueAtMs == null || w.nextDueAtMs <= currentTimeMs
        }

    val chapterDueWords: List<LearningWordItem>
        get() = chapterWords.filter { w ->
            w.nextDueAtMs == null || w.nextDueAtMs <= currentTimeMs
        }

    val visibleFlashcards: List<LearningWordItem>
        get() = when (queueFilter) {
            QueueFilter.ALL -> chapterWords
            QueueFilter.DUE_ONLY -> chapterDueWords
        }

    val currentWord: LearningWordItem?
        get() = visibleFlashcards.getOrNull(currentIndex) ?: chapterWords.firstOrNull() ?: words.firstOrNull()

    val currentTestWord: LearningWordItem?
        get() = chapterWords.takeIf { it.isNotEmpty() }
            ?.let { it[testQuestionIndex % it.size] }
            ?: words.firstOrNull()

    val currentGameWord: LearningWordItem?
        get() = chapterWords.takeIf { it.isNotEmpty() }
            ?.let { it[gameQuestionIndex % it.size] }
            ?: words.firstOrNull()

    val chapterSummaries: List<ChapterSummary>
        get() = chapters.map { unit ->
            val unitWords = words.filter { it.unitId == unit.unitId }
            ChapterSummary(
                unitId = unit.unitId,
                orderIndex = unit.orderIndex,
                titleAr = unit.titleText,
                titleEn = unit.descriptionText ?: "",
                totalWords = unitWords.size,
                startedWords = unitWords.count { it.overallStatus != "NEW" },
                masteredWords = unitWords.count { it.overallStatus.startsWith("MASTERED") },
                dueWords = unitWords.count { it.nextDueAtMs == null || it.nextDueAtMs <= currentTimeMs }
            )
        }
}

class LearningViewModel(application: Application) : AndroidViewModel(application), TextToSpeech.OnInitListener {

    private val database = EnglishAdventureDatabase.getInstance(application)
    private val repository = LearningRepository(application, database)
    private var tts: TextToSpeech? = null

    private val _uiState = MutableStateFlow(MainUiState(currentTimeMs = repository.currentTimeMs()))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        tts = TextToSpeech(application, this)
        viewModelScope.launch {
            repository.ensureInitialized()
            launch {
                repository.observeUnits().collect { units ->
                    _uiState.update { state ->
                        val initialUnit = if (state.isLoading && state.selectedUnitId == ALL_CHAPTERS_ID && units.isNotEmpty()) {
                            units.first().unitId
                        } else {
                            state.selectedUnitId
                        }
                        state.copy(
                            chapters = units,
                            selectedUnitId = initialUnit
                        )
                    }
                }
            }
            launch {
                repository.observeWords().collect { words ->
                    _uiState.update { state ->
                        val now = repository.currentTimeMs()
                        val selectedUnit = if (state.selectedUnitId == ALL_CHAPTERS_ID && state.isLoading && state.chapters.isNotEmpty()) {
                            state.chapters.first().unitId
                        } else if (state.selectedUnitId == ALL_CHAPTERS_ID && state.isLoading && words.isNotEmpty()) {
                            words.first().unitId
                        } else {
                            state.selectedUnitId
                        }
                        val scoped = if (selectedUnit == ALL_CHAPTERS_ID) words else words.filter { it.unitId == selectedUnit }
                        val pool = if (state.queueFilter == QueueFilter.DUE_ONLY) {
                            scoped.filter { it.nextDueAtMs == null || it.nextDueAtMs <= now }
                        } else scoped
                        val safeIndex = if (pool.isEmpty()) 0 else state.currentIndex.coerceIn(0, pool.lastIndex)

                        val testTarget = scoped.takeIf { it.isNotEmpty() }?.let { it[state.testQuestionIndex % it.size] }
                        val gameTarget = scoped.takeIf { it.isNotEmpty() }?.let { it[state.gameQuestionIndex % it.size] }

                        // Keep existing choice options synchronized with fresh DB progress rows
                        val tOpts = if (state.testOptions.isEmpty() && testTarget != null) {
                            buildChoiceOptions(testTarget, scoped, words)
                        } else {
                            refreshOptions(state.testOptions, words)
                        }
                        val gOpts = if (state.gameOptions.isEmpty() && gameTarget != null) {
                            buildChoiceOptions(gameTarget, scoped, words)
                        } else {
                            refreshOptions(state.gameOptions, words)
                        }
                        val match = if (state.matchState.leftWords.isEmpty() && scoped.isNotEmpty()) {
                            buildMatchBoard(scoped, state.matchRoundSeed)
                        } else {
                            state.matchState.copy(
                                leftWords = refreshOptions(state.matchState.leftWords, words),
                                rightImages = refreshOptions(state.matchState.rightImages, words)
                            )
                        }

                        state.copy(
                            isLoading = false,
                            selectedUnitId = selectedUnit,
                            words = words,
                            currentTimeMs = now,
                            currentIndex = safeIndex,
                            testOptions = tOpts,
                            gameOptions = gOpts,
                            matchState = match
                        )
                    }
                }
            }
            launch {
                repository.observeRecentReviews().collect { reviews ->
                    _uiState.update { it.copy(recentReviews = reviews) }
                }
            }
        }
    }

    override fun onInit(status: Int) {
        val ready = if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale.US) ?: TextToSpeech.LANG_MISSING_DATA
            res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
        } else {
            false
        }
        _uiState.update { it.copy(ttsAvailable = ready) }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update {
            it.copy(
                selectedTab = tab,
                feedbackBanner = null,
                ttsErrorMessage = false,
                currentTimeMs = repository.currentTimeMs()
            )
        }
    }

    fun setChapterSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isChapterSheetOpen = open) }
    }

    fun selectChapter(unitId: String) {
        _uiState.update { state ->
            val scoped = if (unitId == ALL_CHAPTERS_ID) state.words else state.words.filter { it.unitId == unitId }
            val nextTestTarget = scoped.firstOrNull()
            val nextGameTarget = scoped.firstOrNull()
            state.copy(
                selectedUnitId = unitId,
                isChapterSheetOpen = false,
                queueFilter = QueueFilter.ALL,
                currentIndex = 0,
                isMeaningRevealed = false,
                testQuestionIndex = 0,
                testOptions = nextTestTarget?.let { buildChoiceOptions(it, scoped, state.words) }.orEmpty(),
                testChoiceFeedback = null,
                testHasPlayedAudio = false,
                isSubmittingTest = false,
                recallInput = "",
                lastGrade = null,
                isSubmittingRecall = false,
                gameQuestionIndex = 0,
                gameOptions = nextGameTarget?.let { buildChoiceOptions(it, scoped, state.words) }.orEmpty(),
                gameChoiceFeedback = null,
                gameHasPlayedAudio = false,
                isSubmittingGame = false,
                matchRoundSeed = 0,
                matchState = buildMatchBoard(scoped, 0),
                feedbackBanner = null,
                ttsErrorMessage = false,
                currentTimeMs = repository.currentTimeMs()
            )
        }
    }

    // --- Flashcards & Smart Review ---
    fun setQueueFilter(filter: QueueFilter) {
        _uiState.update {
            it.copy(
                queueFilter = filter,
                currentIndex = 0,
                isMeaningRevealed = false,
                feedbackBanner = null,
                currentTimeMs = repository.currentTimeMs()
            )
        }
    }

    fun toggleMeaning() {
        _uiState.update { it.copy(isMeaningRevealed = !it.isMeaningRevealed) }
    }

    fun nextWord() {
        _uiState.update { state ->
            val list = state.visibleFlashcards
            if (list.isEmpty()) return@update state
            state.copy(
                currentIndex = (state.currentIndex + 1) % list.size,
                isMeaningRevealed = false,
                feedbackBanner = null
            )
        }
    }

    fun previousWord() {
        _uiState.update { state ->
            val list = state.visibleFlashcards
            if (list.isEmpty()) return@update state
            val prev = if (state.currentIndex == 0) list.lastIndex else state.currentIndex - 1
            state.copy(
                currentIndex = prev,
                isMeaningRevealed = false,
                feedbackBanner = null
            )
        }
    }

    fun rateCurrentWord(rating: SrsRating) {
        val current = _uiState.value.currentWord ?: return
        val ttsReady = _uiState.value.ttsAvailable
        viewModelScope.launch {
            repository.submitFlashcardRating(current, rating, ttsReady)
            _uiState.update {
                it.copy(
                    isMeaningRevealed = true,
                    feedbackBanner = "saved",
                    currentTimeMs = repository.currentTimeMs()
                )
            }
        }
    }

    fun markSelfPronunciationPracticed() {
        val current = _uiState.value.currentWord ?: return
        val ttsReady = _uiState.value.ttsAvailable
        viewModelScope.launch {
            repository.recordSelfPronunciationPractice(current, ttsReady)
            _uiState.update { it.copy(feedbackBanner = "pron_saved") }
        }
    }

    fun speakWord(word: LearningWordItem?, forTest: Boolean = false, forGame: Boolean = false) {
        if (word == null || !_uiState.value.ttsAvailable) {
            _uiState.update { it.copy(ttsErrorMessage = true) }
            return
        }
        val result = tts?.speak(word.surfaceForm, TextToSpeech.QUEUE_FLUSH, null, word.senseId) ?: TextToSpeech.ERROR
        val ok = result == TextToSpeech.SUCCESS
        _uiState.update {
            it.copy(
                ttsErrorMessage = !ok,
                testHasPlayedAudio = if (forTest && ok) true else it.testHasPlayedAudio,
                gameHasPlayedAudio = if (forGame && ok) true else it.gameHasPlayedAudio
            )
        }
    }

    fun speakExample(word: LearningWordItem?) {
        val text = word?.exampleEn ?: return
        if (!_uiState.value.ttsAvailable) {
            _uiState.update { it.copy(ttsErrorMessage = true) }
            return
        }
        val result = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "${word.senseId}_ex") ?: TextToSpeech.ERROR
        _uiState.update { it.copy(ttsErrorMessage = result != TextToSpeech.SUCCESS) }
    }

    // --- 4 Structured V1 Tests ---
    fun selectTestMode(mode: TestMode) {
        _uiState.update { state ->
            val scoped = state.chapterWords
            val target = scoped.takeIf { it.isNotEmpty() }?.let { it[state.testQuestionIndex % it.size] }
            state.copy(
                testMode = mode,
                testChoiceFeedback = null,
                testHasPlayedAudio = false,
                isSubmittingTest = false,
                ttsErrorMessage = false,
                recallInput = "",
                lastGrade = null,
                isSubmittingRecall = false,
                testOptions = target?.let { buildChoiceOptions(it, scoped, state.words) }.orEmpty()
            )
        }
    }

    fun submitTestChoice(selected: LearningWordItem) {
        val state = _uiState.value
        val target = state.currentTestWord ?: return
        if (state.isSubmittingTest || state.testChoiceFeedback != null) return
        if (state.testMode == TestMode.LISTENING && (!state.ttsAvailable || !state.testHasPlayedAudio)) return

        val isCorrect = selected.senseId == target.senseId
        val (skill, group, channel) = when (state.testMode) {
            TestMode.VOCABULARY -> Triple(SkillType.MEANING, ScheduleGroup.COMPREHENSION_VISUAL_MEANING, EvidenceChannel.OFFICIAL_ASSESSMENT)
            TestMode.IMAGE -> Triple(SkillType.VISUAL_RECOGNITION, ScheduleGroup.COMPREHENSION_VISUAL_MEANING, EvidenceChannel.OFFICIAL_ASSESSMENT)
            TestMode.LISTENING -> Triple(SkillType.LISTENING, ScheduleGroup.AUDIO_COMPREHENSION, EvidenceChannel.AUDIO_COMPREHENSION)
            TestMode.RECALL -> Triple(SkillType.RECALL, ScheduleGroup.PRODUCTION_RECALL, EvidenceChannel.ACTIVE_RECALL)
        }
        _uiState.update { it.copy(isSubmittingTest = true) }
        viewModelScope.launch {
            val saved = repository.submitChoiceTest(
                word = target,
                skillType = skill,
                scheduleGroup = group,
                evidenceChannel = channel,
                isCorrect = isCorrect,
                selectedLabel = selected.surfaceForm,
                ttsAvailable = state.ttsAvailable,
                audioPlayed = state.testHasPlayedAudio
            )
            _uiState.update {
                it.copy(
                    isSubmittingTest = false,
                    testChoiceFeedback = if (saved) ChoiceFeedback(target.senseId, selected.senseId, isCorrect) else null,
                    currentTimeMs = repository.currentTimeMs()
                )
            }
        }
    }

    fun nextTestQuestion() {
        _uiState.update { state ->
            val scoped = state.chapterWords
            if (scoped.isEmpty()) return@update state
            val nextIdx = (state.testQuestionIndex + 1) % scoped.size
            val nextTarget = scoped[nextIdx]
            state.copy(
                testQuestionIndex = nextIdx,
                testOptions = buildChoiceOptions(nextTarget, scoped, state.words),
                testChoiceFeedback = null,
                testHasPlayedAudio = false,
                isSubmittingTest = false,
                ttsErrorMessage = false,
                recallInput = "",
                lastGrade = null,
                isSubmittingRecall = false
            )
        }
    }

    fun updateRecallInput(text: String) {
        _uiState.update { it.copy(recallInput = text) }
    }

    fun resetRecallAttempt() {
        _uiState.update { it.copy(recallInput = "", lastGrade = null, isSubmittingRecall = false, feedbackBanner = null) }
    }

    fun checkRecallAnswer() {
        val state = _uiState.value
        val current = state.currentTestWord ?: return
        if (state.isSubmittingRecall || state.lastGrade != null || state.recallInput.isBlank()) return
        val answer = state.recallInput
        val ttsReady = state.ttsAvailable
        _uiState.update { it.copy(isSubmittingRecall = true) }
        viewModelScope.launch {
            val result = repository.submitRecallAnswer(current, answer, ttsReady)
            _uiState.update {
                it.copy(
                    isSubmittingRecall = false,
                    lastGrade = result,
                    feedbackBanner = "saved",
                    currentTimeMs = repository.currentTimeMs()
                )
            }
        }
    }

    // --- 3 Word Games (PRACTICE only — never mutates SRS or measured mastery!) ---
    fun selectGameMode(mode: GameMode) {
        _uiState.update { state ->
            val scoped = state.chapterWords
            val target = scoped.takeIf { it.isNotEmpty() }?.let { it[state.gameQuestionIndex % it.size] }
            state.copy(
                gameMode = mode,
                gameChoiceFeedback = null,
                gameHasPlayedAudio = false,
                isSubmittingGame = false,
                ttsErrorMessage = false,
                gameOptions = target?.let { buildChoiceOptions(it, scoped, state.words) }.orEmpty(),
                matchState = buildMatchBoard(scoped, state.matchRoundSeed)
            )
        }
    }

    fun submitGameChoice(selected: LearningWordItem) {
        val state = _uiState.value
        val target = state.currentGameWord ?: return
        if (state.isSubmittingGame || state.gameChoiceFeedback != null) return
        if (state.gameMode == GameMode.LISTEN_TO_WORD && (!state.ttsAvailable || !state.gameHasPlayedAudio)) return

        val isCorrect = selected.senseId == target.senseId
        val skill = if (state.gameMode == GameMode.LISTEN_TO_WORD) SkillType.LISTENING else SkillType.VISUAL_RECOGNITION
        _uiState.update { it.copy(isSubmittingGame = true) }
        viewModelScope.launch {
            val saved = repository.submitGamePractice(
                word = target,
                skillType = skill,
                isCorrect = isCorrect,
                selectedLabel = selected.surfaceForm,
                ttsAvailable = state.ttsAvailable,
                audioPlayed = state.gameHasPlayedAudio
            )
            _uiState.update {
                it.copy(
                    isSubmittingGame = false,
                    gameChoiceFeedback = if (saved) ChoiceFeedback(target.senseId, selected.senseId, isCorrect) else null,
                    gameScore = if (saved && isCorrect) it.gameScore + 10 else it.gameScore,
                    gameStreak = if (!saved) it.gameStreak else if (isCorrect) it.gameStreak + 1 else 0
                )
            }
        }
    }

    fun nextGameQuestion() {
        _uiState.update { state ->
            val scoped = state.chapterWords
            if (scoped.isEmpty()) return@update state
            val nextIdx = (state.gameQuestionIndex + 1) % scoped.size
            val nextTarget = scoped[nextIdx]
            state.copy(
                gameQuestionIndex = nextIdx,
                gameOptions = buildChoiceOptions(nextTarget, scoped, state.words),
                gameChoiceFeedback = null,
                gameHasPlayedAudio = false,
                isSubmittingGame = false,
                ttsErrorMessage = false
            )
        }
    }

    fun selectMatchWord(senseId: String) {
        _uiState.update { state ->
            if (senseId in state.matchState.matchedSenseIds) return@update state
            state.copy(
                matchState = state.matchState.copy(
                    selectedWordSenseId = senseId,
                    wrongPairPulse = false
                )
            )
        }
    }

    fun selectMatchImage(imageWord: LearningWordItem) {
        val state = _uiState.value
        val selectedWordId = state.matchState.selectedWordSenseId ?: return
        if (state.isSubmittingGame || imageWord.senseId in state.matchState.matchedSenseIds) return
        val isCorrect = selectedWordId == imageWord.senseId
        val targetWord = state.words.firstOrNull { it.senseId == selectedWordId } ?: imageWord
        _uiState.update { s ->
            if (isCorrect) {
                val updatedMatched = s.matchState.matchedSenseIds + selectedWordId
                s.copy(
                    isSubmittingGame = true,
                    gameScore = s.gameScore + 15,
                    gameStreak = s.gameStreak + 1,
                    matchState = s.matchState.copy(
                        selectedWordSenseId = null,
                        matchedSenseIds = updatedMatched,
                        wrongPairPulse = false,
                        isComplete = updatedMatched.size == s.matchState.leftWords.size
                    )
                )
            } else {
                s.copy(
                    isSubmittingGame = true,
                    gameStreak = 0,
                    matchState = s.matchState.copy(
                        selectedWordSenseId = null,
                        wrongPairPulse = true
                    )
                )
            }
        }
        viewModelScope.launch {
            repository.submitGamePractice(
                word = targetWord,
                skillType = SkillType.VISUAL_RECOGNITION,
                isCorrect = isCorrect,
                selectedLabel = imageWord.surfaceForm,
                ttsAvailable = state.ttsAvailable
            )
            _uiState.update { it.copy(isSubmittingGame = false) }
        }
    }

    fun resetMatchBoard() {
        _uiState.update { state ->
            val nextSeed = state.matchRoundSeed + 1
            state.copy(
                isSubmittingGame = false,
                matchRoundSeed = nextSeed,
                matchState = buildMatchBoard(state.chapterWords, nextSeed)
            )
        }
    }

    fun setProgressFilter(filter: ProgressFilter) {
        _uiState.update { it.copy(progressFilter = filter) }
    }

    fun updateProgressSearchQuery(query: String) {
        _uiState.update { it.copy(progressSearchQuery = query) }
    }

    /**
     * Generates up to 4 fair multiple-choice options: the target sense plus 3 distinct
     * distractors prioritizing the same chapter while excluding identical normalized primary
     * Arabic meanings (e.g., Library #439 vs Bookstore #621).
     */
    private fun buildChoiceOptions(
        target: LearningWordItem,
        chapterPool: List<LearningWordItem>,
        allWords: List<LearningWordItem>
    ): List<LearningWordItem> {
        val targetNorm = TextNormalizer.normalize(target.primaryTranslation, "ar")
        val usedNorms = mutableSetOf(targetNorm)
        val usedIds = mutableSetOf(target.senseId)
        val distractors = mutableListOf<LearningWordItem>()

        val sameChapterCandidates = chapterPool.filter { it.senseId != target.senseId }.shuffled()
        for (c in sameChapterCandidates) {
            if (distractors.size >= 3) break
            val norm = TextNormalizer.normalize(c.primaryTranslation, "ar")
            if (c.senseId !in usedIds && norm !in usedNorms) {
                distractors.add(c)
                usedIds.add(c.senseId)
                usedNorms.add(norm)
            }
        }
        if (distractors.size < 3) {
            val fallbackCandidates = allWords.filter { it.senseId !in usedIds }.shuffled()
            for (c in fallbackCandidates) {
                if (distractors.size >= 3) break
                val norm = TextNormalizer.normalize(c.primaryTranslation, "ar")
                if (norm !in usedNorms) {
                    distractors.add(c)
                    usedIds.add(c.senseId)
                    usedNorms.add(norm)
                }
            }
        }
        return (listOf(target) + distractors).shuffled()
    }

    private fun refreshOptions(existing: List<LearningWordItem>, latest: List<LearningWordItem>): List<LearningWordItem> {
        if (existing.isEmpty() || latest.isEmpty()) return existing
        val byId = latest.associateBy { it.senseId }
        return existing.mapNotNull { byId[it.senseId] }
    }

    /**
     * Picks 4 unambiguous word-meaning pairs rotating across the active chapter.
     */
    private fun buildMatchBoard(pool: List<LearningWordItem>, roundSeed: Int): MatchGameState {
        if (pool.isEmpty()) return MatchGameState()
        val start = ((roundSeed * 4) % pool.size).coerceAtLeast(0)
        val rotated = pool.drop(start) + pool.take(start)
        val picked = mutableListOf<LearningWordItem>()
        val usedNorms = mutableSetOf<String>()
        for (w in rotated) {
            if (picked.size >= 4) break
            val norm = TextNormalizer.normalize(w.primaryTranslation, "ar")
            if (norm !in usedNorms) {
                picked.add(w)
                usedNorms.add(norm)
            }
        }
        return MatchGameState(
            leftWords = picked,
            rightImages = picked.shuffled(),
            selectedWordSenseId = null,
            matchedSenseIds = emptySet(),
            wrongPairPulse = false,
            isComplete = false
        )
    }

    override fun onCleared() {
        tts?.stop()
        tts?.shutdown()
        super.onCleared()
    }
}
