package com.xiaoxin.cike

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.xiaoxin.cike.ui.components.CikeSplashOverlay
import com.xiaoxin.cike.domain.audio.TtsSpeaker
import com.xiaoxin.cike.ui.CikeViewModel
import com.xiaoxin.cike.ui.components.AppTab
import com.xiaoxin.cike.ui.components.FloatingPillNav
import com.xiaoxin.cike.ui.screens.HomeScreen
import com.xiaoxin.cike.ui.screens.SettingsScreen
import com.xiaoxin.cike.ui.screens.StudyScreen
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.VocabTheme
import com.xiaoxin.cike.ui.theme.vocabBackdrop
import com.xiaoxin.cike.ui.theme.vocabSurface

class MainActivity : ComponentActivity() {
    private val vm: CikeViewModel by viewModels()
    private lateinit var speaker: TtsSpeaker

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        speaker = TtsSpeaker(this)

        setContent {
            val config by vm.appConfig.collectAsState()
            val state by vm.uiState.collectAsState()
            var activeTab by remember { mutableStateOf(AppTab.HOME) }
            var inStudySession by remember { mutableStateOf(false) }
            var showSplash by remember { mutableStateOf(true) }
            var homeRevealed by remember { mutableStateOf(false) }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    val text = runCatching {
                        contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                    if (!text.isNullOrBlank()) {
                        vm.importWordbookText(text) { activeTab = AppTab.HOME }
                    }
                }
            }

            VocabTheme(
                palette = config.palette,
                material = config.material,
                mode = config.mode
            ) {
                val t = LocalVocabTokens.current
                val view = LocalView.current
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !t.isDark
                    controller.isAppearanceLightNavigationBars = !t.isDark
                }

                val contentScale by animateFloatAsState(
                    targetValue = if (homeRevealed) 1f else 0.98f,
                    animationSpec = tween(920),
                    label = "home-entrance-scale"
                )
                val contentAlpha by animateFloatAsState(
                    targetValue = if (homeRevealed) 1f else 0.25f,
                    animationSpec = tween(840),
                    label = "home-entrance-alpha"
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .vocabBackdrop()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .graphicsLayer {
                                scaleX = contentScale
                                scaleY = contentScale
                                alpha = contentAlpha
                            }
                    ) {
                    if (inStudySession) {
                        val bookTitle = state.books.firstOrNull { it.id == state.activeBookId }?.title ?: "复习"
                        StudyScreen(
                            bookTitle = bookTitle,
                            card = state.activeBookCards.getOrNull(state.currentIndex),
                            allCards = state.activeBookCards,
                            progressIndex = (state.currentIndex + 1).coerceAtMost(state.activeBookCards.size),
                            totalCount = state.activeBookCards.size,
                            autoSpeak = config.autoSpeak,
                            onBack = { inStudySession = false },
                            onRate = { vm.rateCurrentCard(it) },
                            onSpeak = { speaker.speak(it) }
                        )
                    } else {
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = {
                                val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                                (slideInHorizontally { dir * it / 4 } + fadeIn())
                                    .togetherWith(slideOutHorizontally { -dir * it / 4 } + fadeOut())
                            },
                            label = "tab-transition"
                        ) { tab ->
                            when (tab) {
                                AppTab.HOME -> HomeScreen(
                                    books = state.books,
                                    activeBookId = state.activeBookId,
                                    dueCount = state.dueCount,
                                    masteredCount = state.masteredCount,
                                    todayReviews = state.todayReviews,
                                    last7DaysPace = state.last7DaysPace,
                                    dailyGoal = config.dailyGoal,
                                    onSelectBook = { vm.selectBook(it) },
                                    onStartBookStudy = { bookId ->
                                        vm.selectBook(bookId)
                                        inStudySession = true
                                    },
                                    onDeleteBook = { vm.deleteBook(it) },
                                    onImportBook = { importLauncher.launch(arrayOf("*/*")) }
                                )
                                AppTab.SETTINGS -> SettingsScreen(
                                    palette = config.palette,
                                    material = config.material,
                                    mode = config.mode,
                                    dailyGoal = config.dailyGoal,
                                    autoSpeak = config.autoSpeak,
                                    onPaletteChange = { vm.setPalette(it) },
                                    onMaterialChange = { vm.setMaterial(it) },
                                    onModeChange = { vm.setMode(it) },
                                    onDailyGoalChange = { vm.setDailyGoal(it) },
                                    onAutoSpeakChange = { vm.setAutoSpeak(it) },
                                    onImportBook = { importLauncher.launch(arrayOf("*/*")) },
                                    onResetProgress = { vm.resetProgress() }
                                )
                            }
                        }

                        FloatingPillNav(
                            activeTab = activeTab,
                            onSelect = { activeTab = it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 14.dp)
                        )
                    }

                    // Minimal top toast banner for import/delete/reset feedback
                    AnimatedVisibility(
                        visible = state.bannerMessage != null,
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .vocabSurface(shape = RoundedCornerShape(999.dp), useTonalFill = true)
                                .padding(horizontal = 18.dp, vertical = 9.dp)
                        ) {
                            BasicText(
                                text = state.bannerMessage ?: "",
                                style = TextStyle(color = t.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                    }

                    if (showSplash) {
                        CikeSplashOverlay(
                            onHomeRevealStart = { homeRevealed = true },
                            onFinished = {
                                homeRevealed = true
                                showSplash = false
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            vm.flushPendingIconSwitch()
        }
        super.onStop()
    }

    override fun onDestroy() {
        speaker.release()
        super.onDestroy()
    }
}
