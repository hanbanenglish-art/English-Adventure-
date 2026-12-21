package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R

private data class NavTabItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun EnglishAdventureScreen(viewModel: LearningViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val navItems = listOf(
        NavTabItem(AppTab.LEARN, R.string.tab_learn, Icons.Filled.Style, Icons.Outlined.Style, "nav_learn"),
        NavTabItem(AppTab.TESTS, R.string.tab_tests, Icons.Filled.Quiz, Icons.Outlined.Quiz, "nav_tests"),
        NavTabItem(AppTab.GAMES, R.string.tab_games, Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, "nav_games"),
        NavTabItem(AppTab.PROGRESS, R.string.tab_progress, Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_progress")
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail && !uiState.isLoading) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            navItems.forEach { item ->
                                val selected = uiState.selectedTab == item.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            maxLines = 1,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = stringResource(R.string.loading_message),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(Modifier.height(12.dp))
                                navItems.forEach { item ->
                                    val selected = uiState.selectedTab == item.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = stringResource(item.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(item.labelRes),
                                                maxLines = 1
                                            )
                                        },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 680.dp)
                            ) {
                                AppTopHeader(
                                    uiState = uiState,
                                    onOpenChapterPicker = { viewModel.setChapterSheetOpen(true) }
                                )

                                AnimatedContent(
                                    targetState = uiState.selectedTab,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    modifier = Modifier.weight(1f),
                                    label = "main_tab_transition"
                                ) { tab ->
                                    when (tab) {
                                        AppTab.LEARN -> LearnFlashcardsTab(
                                            uiState = uiState,
                                            onSetQueueFilter = viewModel::setQueueFilter,
                                            onToggleMeaning = viewModel::toggleMeaning,
                                            onPreviousWord = viewModel::previousWord,
                                            onNextWord = viewModel::nextWord,
                                            onSpeakWord = { viewModel.speakWord(uiState.currentWord) },
                                            onSpeakExample = { viewModel.speakExample(uiState.currentWord) },
                                            onRateWord = viewModel::rateCurrentWord,
                                            onMarkPronunciation = viewModel::markSelfPronunciationPracticed
                                        )

                                        AppTab.TESTS -> TestsTab(
                                            uiState = uiState,
                                            onSelectMode = viewModel::selectTestMode,
                                            onSpeakWord = { viewModel.speakWord(uiState.currentTestWord, forTest = true) },
                                            onSubmitChoice = viewModel::submitTestChoice,
                                            onUpdateRecallInput = viewModel::updateRecallInput,
                                            onCheckRecall = viewModel::checkRecallAnswer,
                                            onResetRecall = viewModel::resetRecallAttempt,
                                            onNextQuestion = viewModel::nextTestQuestion
                                        )

                                        AppTab.GAMES -> GamesTab(
                                            uiState = uiState,
                                            onSelectMode = viewModel::selectGameMode,
                                            onSpeakWord = { viewModel.speakWord(uiState.currentGameWord, forGame = true) },
                                            onSubmitChoice = viewModel::submitGameChoice,
                                            onNextQuestion = viewModel::nextGameQuestion,
                                            onSelectMatchWord = viewModel::selectMatchWord,
                                            onSelectMatchImage = viewModel::selectMatchImage,
                                            onResetMatchBoard = viewModel::resetMatchBoard
                                        )

                                        AppTab.PROGRESS -> ProgressTab(
                                            uiState = uiState,
                                            onSetFilter = viewModel::setProgressFilter,
                                            onSearchChange = viewModel::updateProgressSearchQuery,
                                            onJumpToChapter = { unitId ->
                                                viewModel.selectChapter(unitId)
                                                viewModel.selectTab(AppTab.LEARN)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.isChapterSheetOpen) {
                val mastered = uiState.words.count { it.overallStatus.startsWith("MASTERED") }
                ChapterPickerSheet(
                    chapters = uiState.chapterSummaries,
                    selectedUnitId = uiState.selectedUnitId,
                    totalWordsCount = uiState.words.size,
                    totalMasteredCount = mastered,
                    totalDueCount = uiState.dueWords.size,
                    onSelectChapter = viewModel::selectChapter,
                    onDismiss = { viewModel.setChapterSheetOpen(false) }
                )
            }
        }
    }
}
