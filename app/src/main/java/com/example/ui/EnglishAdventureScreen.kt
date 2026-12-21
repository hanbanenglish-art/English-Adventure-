package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.LearningWordItem
import com.englishadventure.domain.model.SrsRating

private data class NavItem(
    val tab: AppTab,
    val labelRes: Int,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun EnglishAdventureScreen(
    state: MainUiState,
    onSelectTab: (AppTab) -> Unit,
    onSetQueueFilter: (QueueFilter) -> Unit,
    onToggleMeaning: () -> Unit,
    onNextWord: () -> Unit,
    onPrevWord: () -> Unit,
    onSpeakWord: (LearningWordItem?, Boolean, Boolean) -> Unit,
    onRateWord: (SrsRating) -> Unit,
    onMarkPronunciation: () -> Unit,
    onSelectTestMode: (TestMode) -> Unit,
    onSubmitTestChoice: (LearningWordItem) -> Unit,
    onNextTestQuestion: () -> Unit,
    onRecallInputChanged: (String) -> Unit,
    onCheckRecall: () -> Unit,
    onResetRecall: () -> Unit,
    onSelectGameMode: (GameMode) -> Unit,
    onSubmitGameChoice: (LearningWordItem) -> Unit,
    onNextGameQuestion: () -> Unit,
    onSelectMatchWord: (String) -> Unit,
    onSelectMatchImage: (LearningWordItem) -> Unit,
    onResetMatchBoard: () -> Unit,
    onSelectProgressFilter: (ProgressFilter) -> Unit
) {
    val navItems = listOf(
        NavItem(AppTab.LEARN, R.string.tab_learn, Icons.AutoMirrored.Filled.MenuBook, "tab_learn"),
        NavItem(AppTab.TESTS, R.string.tab_tests, Icons.Filled.Quiz, "tab_tests"),
        NavItem(AppTab.GAMES, R.string.tab_games, Icons.Filled.SportsEsports, "tab_games"),
        NavItem(AppTab.PROGRESS, R.string.tab_progress, Icons.Filled.BarChart, "tab_progress")
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.navigationBars,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            navItems.forEach { item ->
                                NavigationBarItem(
                                    selected = state.selectedTab == item.tab,
                                    onClick = { onSelectTab(item.tab) },
                                    icon = { Icon(item.icon, contentDescription = stringResource(item.labelRes)) },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            navItems.forEach { item ->
                                NavigationRailItem(
                                    selected = state.selectedTab == item.tab,
                                    onClick = { onSelectTab(item.tab) },
                                    icon = { Icon(item.icon, contentDescription = stringResource(item.labelRes)) },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.tag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        when {
                            state.isLoading -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator()
                                    Spacer(Modifier.height(12.dp))
                                    Text(stringResource(R.string.loading_message))
                                }
                            }
                            state.words.isEmpty() -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        modifier = Modifier.size(48.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text(stringResource(R.string.empty_message), textAlign = TextAlign.Center)
                                }
                            }
                            else -> when (state.selectedTab) {
                                AppTab.LEARN -> LearnFlashcardsTab(
                                    state = state,
                                    onSetQueueFilter = onSetQueueFilter,
                                    onToggleMeaning = onToggleMeaning,
                                    onNextWord = onNextWord,
                                    onPrevWord = onPrevWord,
                                    onSpeakWord = { onSpeakWord(state.currentWord, false, false) },
                                    onRateWord = onRateWord,
                                    onMarkPronunciation = onMarkPronunciation,
                                    onOpenTests = { onSelectTab(AppTab.TESTS) }
                                )
                                AppTab.TESTS -> TestsTab(
                                    state = state,
                                    onSelectTestMode = onSelectTestMode,
                                    onSubmitChoice = onSubmitTestChoice,
                                    onNextQuestion = onNextTestQuestion,
                                    onSpeakWord = { onSpeakWord(it, true, false) },
                                    onRecallInputChanged = onRecallInputChanged,
                                    onCheckRecall = onCheckRecall,
                                    onResetRecall = onResetRecall,
                                    onBackToLearn = { onSelectTab(AppTab.LEARN) }
                                )
                                AppTab.GAMES -> GamesTab(
                                    state = state,
                                    onSelectGameMode = onSelectGameMode,
                                    onSubmitGameChoice = onSubmitGameChoice,
                                    onNextGameQuestion = onNextGameQuestion,
                                    onSpeakWord = { onSpeakWord(it, false, true) },
                                    onSelectMatchWord = onSelectMatchWord,
                                    onSelectMatchImage = onSelectMatchImage,
                                    onResetMatchBoard = onResetMatchBoard
                                )
                                AppTab.PROGRESS -> ProgressTab(
                                    words = state.words,
                                    recentReviews = state.recentReviews,
                                    currentTimeMs = state.currentTimeMs,
                                    selectedFilter = state.progressFilter,
                                    onSelectFilter = onSelectProgressFilter
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
