package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.EnglishAdventureScreen
import com.example.ui.LearningViewModel
import com.example.ui.theme.EnglishAdventureTheme

class MainActivity : ComponentActivity() {
    private val viewModel: LearningViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EnglishAdventureTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                EnglishAdventureScreen(
                    state = state,
                    onSelectTab = viewModel::selectTab,
                    onSetQueueFilter = viewModel::setQueueFilter,
                    onToggleMeaning = viewModel::toggleMeaning,
                    onNextWord = viewModel::nextWord,
                    onPrevWord = viewModel::previousWord,
                    onSpeakWord = viewModel::speakWord,
                    onRateWord = viewModel::rateCurrentWord,
                    onMarkPronunciation = viewModel::markSelfPronunciationPracticed,
                    onSelectTestMode = viewModel::selectTestMode,
                    onSubmitTestChoice = viewModel::submitTestChoice,
                    onNextTestQuestion = viewModel::nextTestQuestion,
                    onRecallInputChanged = viewModel::updateRecallInput,
                    onCheckRecall = viewModel::checkRecallAnswer,
                    onResetRecall = viewModel::resetRecallAttempt,
                    onSelectGameMode = viewModel::selectGameMode,
                    onSubmitGameChoice = viewModel::submitGameChoice,
                    onNextGameQuestion = viewModel::nextGameQuestion,
                    onSelectMatchWord = viewModel::selectMatchWord,
                    onSelectMatchImage = viewModel::selectMatchImage,
                    onResetMatchBoard = viewModel::resetMatchBoard,
                    onSelectProgressFilter = viewModel::setProgressFilter
                )
            }
        }
    }
}
