package com.xiaoxin.cike

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.xiaoxin.cike.data.local.ExportFormat
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.domain.audio.FeedbackEffects
import com.xiaoxin.cike.domain.audio.TtsSpeaker
import com.xiaoxin.cike.system.WordCardShareHelper
import com.xiaoxin.cike.ui.CikeViewModel
import com.xiaoxin.cike.ui.components.AppTab
import com.xiaoxin.cike.ui.components.AiPodcastDialog
import com.xiaoxin.cike.ui.components.AudioLoopDialog
import com.xiaoxin.cike.ui.components.CikeSplashOverlay
import com.xiaoxin.cike.ui.components.FloatingPillNav
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import com.xiaoxin.cike.data.remote.AiProviderPreset
import com.xiaoxin.cike.data.remote.UpdateCheckResult
import com.xiaoxin.cike.data.remote.UpdateChecker
import com.xiaoxin.cike.data.remote.UpdateInfo
import com.xiaoxin.cike.ui.screens.AiSettingsScreen
import com.xiaoxin.cike.ui.screens.BlindListenScreen
import com.xiaoxin.cike.ui.screens.ClozePracticeScreen
import com.xiaoxin.cike.ui.screens.RootConstellationScreen
import com.xiaoxin.cike.ui.screens.HomeScreen
import com.xiaoxin.cike.ui.screens.ImportBookScreen
import com.xiaoxin.cike.ui.screens.SettingsScreen
import com.xiaoxin.cike.ui.screens.StatsScreen
import com.xiaoxin.cike.ui.screens.StudyScreen
import com.xiaoxin.cike.ui.screens.WordListScreen
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.VocabTheme
import com.xiaoxin.cike.ui.theme.vocabBackdrop
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.launch

private enum class SubPage { NONE, WORD_LIST, WRONG_BOOK, STARRED_BOOK, IMPORT_BOOK, AI_SETTINGS, CONSTELLATION, BLIND_LISTEN, CLOZE }

class MainActivity : ComponentActivity() {
    private val vm: CikeViewModel by viewModels()
    private lateinit var speaker: TtsSpeaker
    private lateinit var fx: FeedbackEffects

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        splash.setOnExitAnimationListener { it.remove() }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        speaker = TtsSpeaker(this)
        fx = FeedbackEffects()

        setContent {
            val config by vm.appConfig.collectAsState()
            val state by vm.uiState.collectAsState()
            val gitHubSources by vm.gitHubSources.collectAsState()
            val activeGitHubSourceId by vm.activeGitHubSourceId.collectAsState()
            val selectedGitHubMirror by vm.selectedGitHubMirror.collectAsState()
            val aiConfigs by vm.aiConfigs.collectAsState()
            val activeAiPresetId by vm.activeAiPresetId.collectAsState()
            val aiUsageStats by vm.aiUsageStats.collectAsState()
            val activeAiConfig = aiConfigs[activeAiPresetId] ?: com.xiaoxin.cike.data.remote.AiProviderConfig(presetId = activeAiPresetId)
            var checkingUpdate by remember { mutableStateOf(false) }
            var updateDialogInfo by remember { mutableStateOf<UpdateInfo?>(null) }
            val scope = rememberCoroutineScope()
            val isTabletLandscape = LocalConfiguration.current.screenWidthDp >= 720

            var activeTab by remember { mutableStateOf(AppTab.HOME) }
            var inStudySession by remember { mutableStateOf(false) }
            var isCrossBookSession by remember { mutableStateOf(false) }
            var customStudyCards by remember { mutableStateOf<List<WordCard>?>(null) }
            var subPage by remember { mutableStateOf(SubPage.NONE) }
            var returnToSubPage by remember { mutableStateOf(SubPage.NONE) }
            var showSplash by remember { mutableStateOf(true) }
            var homeRevealed by remember { mutableStateOf(false) }
            var pendingExportText by remember { mutableStateOf<String?>(null) }
            var showAudioLoop by remember { mutableStateOf(false) }
            var showAiPodcast by remember { mutableStateOf(false) }

            BackHandler(enabled = showSplash || showAudioLoop || showAiPodcast || subPage != SubPage.NONE || activeTab != AppTab.HOME) {
                when {
                    showSplash -> { homeRevealed = true; showSplash = false }
                    showAiPodcast -> showAiPodcast = false
                    showAudioLoop -> showAudioLoop = false
                    subPage != SubPage.NONE -> subPage = SubPage.NONE
                    activeTab != AppTab.HOME -> activeTab = AppTab.HOME
                }
            }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    val text = runCatching {
                        contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                    if (!text.isNullOrBlank()) {
                        vm.importWordbookText(text) { activeTab = AppTab.HOME; subPage = SubPage.NONE }
                    }
                }
            }

            val backupSaveLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val json = vm.exportBackupJson()
                        runCatching {
                            contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
                        }
                    }
                }
            }

            val exportSaveLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("*/*")
            ) { uri ->
                val payload = pendingExportText
                pendingExportText = null
                if (uri != null && payload != null) {
                    runCatching {
                        contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(payload) }
                    }.onSuccess {
                        vm.notifyBanner("已导出词表")
                    }
                }
            }

            val backupRestoreLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    val text = runCatching {
                        contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                    if (!text.isNullOrBlank()) vm.restoreBackupJson(text)
                }
            }

            val speak: (String) -> Unit = { txt -> speaker.speak(txt, config.accentUs, config.speechRate) }
            val playSound: (String) -> Unit = { kind ->
                if (config.soundEnabled) {
                    when (kind) {
                        "correct" -> fx.playCorrect()
                        "wrong" -> fx.playWrong()
                        "complete" -> fx.playComplete()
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

                val shareCard: (WordCard) -> Unit = { card ->
                    WordCardShareHelper.shareWordCard(this@MainActivity, card, t.accent.toArgb(), t.isDark)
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

                val studyOverlay = @Composable {
                    val sessionKey = when {
                        customStudyCards != null -> "custom_filtered"
                        isCrossBookSession -> "cross_book_due"
                        else -> state.activeBookId ?: "starter_core"
                    }
                    val bookTitle = when {
                        isCrossBookSession -> "跨词书混合复习"
                        customStudyCards != null -> "专项特训"
                        else -> state.books.firstOrNull { it.id == state.activeBookId }?.title ?: "复习"
                    }
                    val cardsForRound = when {
                        customStudyCards != null -> customStudyCards!!
                        isCrossBookSession -> state.allDueRoundCards
                        else -> state.roundCards
                    }
                    StudyScreen(
                        sessionKey = sessionKey,
                        bookTitle = bookTitle,
                        roundCards = cardsForRound,
                        allBookCards = state.allCards.ifEmpty { state.activeBookCards },
                        autoSpeak = config.autoSpeak,
                        fontScale = config.fontScale,
                        hapticsEnabled = config.hapticsEnabled,
                        initialSnapshot = vm.getSessionSnapshot(sessionKey),
                        onSnapshotChange = { vm.saveSessionSnapshot(it) },
                        onBack = {
                            inStudySession = false
                            isCrossBookSession = false
                            customStudyCards = null
                            if (returnToSubPage != SubPage.NONE) {
                                subPage = returnToSubPage
                                returnToSubPage = SubPage.NONE
                            }
                        },
                        onToggleStar = { k, s -> vm.toggleStar(k, s) },
                        onSlashWord = { k -> vm.slashWord(k) },
                        aiConfig = activeAiConfig,
                        aiUsageStore = vm.aiUsageStore,
                        charErrorCounts = state.charErrorCounts.mapValues { it.value },
                        onAiUsageUpdated = { vm.refreshAiUsage() },
                        onUpdateMnemonic = { k, mn -> vm.updateMnemonic(k, mn) },
                        onShareCard = shareCard,
                        onPlaySound = playSound,
                        confusionOpponentMap = state.confusionOpponentMap,
                        onRecordConfusion = { targetKey, wrongKey -> vm.recordConfusionPair(targetKey, wrongKey) },
                        onSpellingCharError = { chars -> vm.recordSpellingCharErrors(chars) },
                        onRecordOutcome = { key, ok, responseMs -> vm.recordOutcome(key, ok, responseMs) },
                        onCompleteRound = { results, durationSec ->
                            vm.completeRound(bookTitle, results, durationSec, sessionKey)
                            inStudySession = false
                            isCrossBookSession = false
                            customStudyCards = null
                            returnToSubPage = SubPage.NONE
                        },
                        onSpeak = speak
                    )
                }

                val homePane = @Composable {
                    HomeScreen(
                        books = state.books,
                        activeBookId = state.activeBookId,
                        dueCount = state.dueCount,
                        masteredCount = state.masteredCount,
                        wrongCount = state.wrongBookCards.size,
                        starredCount = state.starredCards.size,
                        pausedBookIds = state.pausedBookIds,
                        onSelectBook = { vm.selectBook(it) },
                        onStartBookStudy = { bookId ->
                            vm.selectBook(bookId)
                            isCrossBookSession = false
                            returnToSubPage = SubPage.NONE
                            customStudyCards = null
                            inStudySession = true
                        },
                        onStartAllDueStudy = {
                            isCrossBookSession = true
                            returnToSubPage = SubPage.NONE
                            customStudyCards = null
                            inStudySession = true
                        },
                        onDeleteBook = { vm.deleteBook(it) },
                        onRenameBook = { id, newTitle -> vm.renameBook(id, newTitle) },
                        onOpenWordList = { id -> vm.selectBook(id); subPage = SubPage.WORD_LIST },
                        onOpenWrongBook = { subPage = SubPage.WRONG_BOOK },
                        onOpenStarredBook = { subPage = SubPage.STARRED_BOOK },
                        onOpenAudioLoop = { showAudioLoop = true },
                        onOpenConstellation = { subPage = SubPage.CONSTELLATION },
                        onOpenBlindListen = { subPage = SubPage.BLIND_LISTEN },
                        onOpenCloze = { subPage = SubPage.CLOZE },
                        onOpenAiPodcast = { showAiPodcast = true },
                        onImportBook = { subPage = SubPage.IMPORT_BOOK }
                    )
                }

                Box(modifier = Modifier.fillMaxSize().vocabBackdrop()) {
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
                        when {
                            inStudySession && !isTabletLandscape -> studyOverlay()
                            subPage == SubPage.AI_SETTINGS -> {
                                AiSettingsScreen(
                                    configs = aiConfigs,
                                    activePresetId = activeAiPresetId,
                                    usageStats = aiUsageStats,
                                    onResetUsage = { vm.resetAiUsage() },
                                    onUpdateConfigs = { map, activeId -> vm.updateAiConfigs(map, activeId) },
                                    onNotify = { vm.notifyBanner(it) },
                                    onBack = { subPage = SubPage.NONE }
                                )
                            }
                            subPage == SubPage.CONSTELLATION -> {
                                val poolCards = state.activeBookCards.ifEmpty { state.allCards }
                                RootConstellationScreen(
                                    cards = poolCards,
                                    onSpeak = speak,
                                    onBack = { subPage = SubPage.NONE }
                                )
                            }
                            subPage == SubPage.BLIND_LISTEN -> {
                                val drillCards = state.roundCards.ifEmpty { state.activeBookCards.ifEmpty { state.allCards } }
                                val poolCards = state.allCards.ifEmpty { drillCards }
                                BlindListenScreen(
                                    cards = drillCards,
                                    pool = poolCards,
                                    onSpeak = speak,
                                    onRecordOutcome = { key, ok, ms -> vm.recordOutcome(key, ok, ms) },
                                    onRecordConfusion = { targetKey, wrongKey -> vm.recordConfusionPair(targetKey, wrongKey) },
                                    onBack = { subPage = SubPage.NONE }
                                )
                            }
                            subPage == SubPage.CLOZE -> {
                                val drillCards = state.activeBookCards.ifEmpty { state.allCards }
                                ClozePracticeScreen(
                                    cards = drillCards,
                                    onSpeak = speak,
                                    onRecordOutcome = { key, ok, ms -> vm.recordOutcome(key, ok, ms) },
                                    onBack = { subPage = SubPage.NONE }
                                )
                            }
                            subPage == SubPage.IMPORT_BOOK -> {
                                ImportBookScreen(
                                    sources = gitHubSources,
                                    activeSourceId = activeGitHubSourceId,
                                    selectedMirror = selectedGitHubMirror,
                                    onSelectSource = { vm.selectGitHubSource(it) },
                                    onAddSource = { name, url, branch -> vm.addGitHubSource(name, url, branch) },
                                    onDeleteSource = { vm.deleteGitHubSource(it) },
                                    onSelectMirror = { vm.selectGitHubMirror(it) },
                                    onPickLocalFile = { importLauncher.launch(arrayOf("*/*")) },
                                    aiConfig = activeAiConfig,
                                    aiUsageStore = vm.aiUsageStore,
                                    knownWords = state.allCards.filter { it.reps >= 2 || it.isSlashed }.map { it.word.lowercase() }.toSet(),
                                    onImportGeneratedBook = { tStr, list, cb ->
                                        vm.importGeneratedWordbook(tStr, list) { cnt ->
                                            vm.refreshAiUsage()
                                            cb(cnt)
                                        }
                                    },
                                    onImportRawText = { raw, onDone -> vm.importWordbookText(raw, onDone) },
                                    onNotify = { vm.notifyBanner(it) },
                                    onBack = { subPage = SubPage.NONE }
                                )
                            }
                            subPage != SubPage.NONE -> {
                                val (title, list) = when (subPage) {
                                    SubPage.WORD_LIST -> (state.books.firstOrNull { it.id == state.activeBookId }?.title ?: "词表") to state.activeBookCards
                                    SubPage.WRONG_BOOK -> "错词本" to state.wrongBookCards
                                    else -> "收藏本" to state.starredCards
                                }
                                WordListScreen(
                                    title = title,
                                    cards = list,
                                    onBack = { subPage = SubPage.NONE },
                                    onSpeak = speak,
                                    onToggleStar = { k, s -> vm.toggleStar(k, s) },
                                    onSaveWord = { existing, w, ph, m, ex, exZh, mn ->
                                        val bId = state.activeBookId ?: state.books.firstOrNull()?.id ?: "starter_core"
                                        vm.saveWord(bId, existing, w, ph, m, ex, exZh, mn)
                                    },
                                    onDeleteWord = { vm.deleteWord(it) },
                                    onResetWordProgress = { vm.resetWordProgress(it) },
                                    onBatchStar = { keys, st -> vm.batchStar(keys, st) },
                                    onBatchDelete = { keys -> vm.batchDelete(keys) },
                                    onBatchResetProgress = { keys -> vm.batchResetProgress(keys) },
                                    onExportCards = { exportTitle, exportList, fmt ->
                                        pendingExportText = vm.buildExportContent(exportTitle, exportList, fmt)
                                        val safeName = exportTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                        exportSaveLauncher.launch("${safeName}.${fmt.ext}")
                                    },
                                    aiConfig = activeAiConfig,
                                    aiUsageStore = vm.aiUsageStore,
                                    onUpdateCardAiFields = { k, exEn, exZh, mn -> vm.updateCardAiFields(k, exEn, exZh, mn) },
                                    onAiUsageUpdated = { vm.refreshAiUsage() },
                                    onNotify = { vm.notifyBanner(it) },
                                    onShareCard = shareCard,
                                    onSplitToBook = { newTitle, splitCards ->
                                        vm.splitFilteredToBook(newTitle, splitCards) { count ->
                                            if (count > 0) {
                                                subPage = SubPage.NONE
                                                activeTab = AppTab.HOME
                                            }
                                        }
                                    },
                                    onStartStudyFiltered = { filtered ->
                                        vm.clearSessionSnapshot("custom_filtered")
                                        returnToSubPage = subPage
                                        isCrossBookSession = false
                                        customStudyCards = filtered
                                        subPage = SubPage.NONE
                                        inStudySession = true
                                    }
                                )
                            }
                            isTabletLandscape && activeTab == AppTab.HOME -> {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(modifier = Modifier.weight(0.46f).fillMaxHeight()) {
                                        homePane()
                                        FloatingPillNav(
                                            activeTab = activeTab,
                                            onSelect = { activeTab = it },
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .navigationBarsPadding()
                                                .padding(bottom = 14.dp)
                                        )
                                    }
                                    Box(modifier = Modifier.weight(0.54f).fillMaxHeight()) { studyOverlay() }
                                }
                            }
                            else -> {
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
                                        AppTab.HOME -> homePane()
                                        AppTab.STATS -> StatsScreen(
                                            todayReviews = state.todayReviews,
                                            todayFocusSec = state.todayFocusSec,
                                            dailyGoal = config.dailyGoal,
                                            streakDays = state.streakDays,
                                            dueCount = state.dueCount,
                                            masteredCount = state.masteredCount,
                                            last7DaysPace = state.last7DaysPace,
                                            dailyCounts70 = state.dailyCounts70,
                                            sessionRecords = state.sessionRecords,
                                            confusionPairs = state.confusionPairs,
                                            fastCount = state.fastCount,
                                            hesitantCount = state.hesitantCount,
                                            stubbornCount = state.stubbornCount,
                                            examReport = state.examReport,
                                            charErrorCounts = state.charErrorCounts
                                        )
                                        AppTab.SETTINGS -> SettingsScreen(
                                            palette = config.palette,
                                            material = config.material,
                                            mode = config.mode,
                                            dailyGoal = config.dailyGoal,
                                            roundSize = config.roundSize,
                                            fontScale = config.fontScale,
                                            hapticsEnabled = config.hapticsEnabled,
                                            soundEnabled = config.soundEnabled,
                                            autoSpeak = config.autoSpeak,
                                            accentUs = config.accentUs,
                                            speechRate = config.speechRate,
                                            examDateEpochMs = config.examDateEpochMs,
                                            reminderEnabled = config.reminderEnabled,
                                            reminderHour = config.reminderHour,
                                            onPaletteChange = { vm.setPalette(it) },
                                            onMaterialChange = { vm.setMaterial(it) },
                                            onModeChange = { vm.setMode(it) },
                                            onDailyGoalChange = { vm.setDailyGoal(it) },
                                            onRoundSizeChange = { vm.setRoundSize(it) },
                                            onFontScaleChange = { vm.setFontScale(it) },
                                            onHapticsChange = { vm.setHapticsEnabled(it) },
                                            onSoundChange = { vm.setSoundEnabled(it) },
                                            onAutoSpeakChange = { vm.setAutoSpeak(it) },
                                            onAccentChange = { vm.setAccentUs(it) },
                                            onSpeechRateChange = { vm.setSpeechRate(it) },
                                            onExamDaysChange = { vm.setExamDays(it) },
                                            onReminderToggle = { vm.setReminderEnabled(it) },
                                            onReminderHourChange = { vm.setReminderHour(it) },
                                            appVersion = "1.7.0",
                                            aiSummary = aiConfigs[activeAiPresetId]?.let { cfg ->
                                                if (cfg.enabled) AiProviderPreset.fromId(cfg.presetId).label else "未启用"
                                            } ?: "未启用",
                                            checkingUpdate = checkingUpdate,
                                            onOpenAiSettings = { subPage = SubPage.AI_SETTINGS },
                                            onCheckUpdate = {
                                                if (!checkingUpdate) {
                                                    checkingUpdate = true
                                                    scope.launch {
                                                        when (val res = UpdateChecker.checkForUpdate("1.7.0", selectedGitHubMirror)) {
                                                            is UpdateCheckResult.Success -> {
                                                                updateDialogInfo = res.info
                                                            }
                                                            is UpdateCheckResult.Error -> {
                                                                vm.notifyBanner("检测更新失败：${res.message}")
                                                            }
                                                        }
                                                        checkingUpdate = false
                                                    }
                                                }
                                            },
                                            onBackupData = { backupSaveLauncher.launch("cike-backup.json") },
                                            onRestoreBackup = { backupRestoreLauncher.launch(arrayOf("application/json", "*/*")) },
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
                        }

                        AnimatedVisibility(
                            visible = state.bannerMessage != null,
                            enter = slideInVertically { -it } + fadeIn(),
                            exit = slideOutVertically { -it } + fadeOut(),
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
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

                    if (showAiPodcast) {
                        val podTitle = state.books.firstOrNull { it.id == state.activeBookId }?.title ?: "当前词库"
                        val podCards = state.roundCards.ifEmpty { state.activeBookCards.ifEmpty { state.allCards } }
                        AiPodcastDialog(
                            title = podTitle,
                            cards = podCards,
                            aiConfig = activeAiConfig,
                            usageStore = vm.aiUsageStore,
                            onSpeakLine = { text, isSpeakerB ->
                                speaker.speak(text, config.accentUs, if (isSpeakerB) config.speechRate * 0.94f else config.speechRate * 1.04f)
                            },
                            onDismiss = {
                                vm.refreshAiUsage()
                                showAiPodcast = false
                            }
                        )
                    }

                    if (showAudioLoop) {
                        val loopTitle = state.books.firstOrNull { it.id == state.activeBookId }?.title ?: "待复习"
                        val loopCards = state.roundCards.ifEmpty { state.allCards }
                        AudioLoopDialog(
                            title = loopTitle,
                            cards = loopCards,
                            onSpeakEn = speak,
                            onSpeakZh = { zh -> speaker.speakZh(zh, config.speechRate) },
                            onMarkFuzzy = { keyHash -> vm.recordOutcome(keyHash, false, 0L) },
                            onDismiss = { showAudioLoop = false }
                        )
                    }

                    if (updateDialogInfo != null) {
                        val info = updateDialogInfo!!
                        Dialog(onDismissRequest = { updateDialogInfo = null }) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .vocabSurface(shape = RoundedCornerShape(22.dp), isModal = true)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BasicText(
                                    text = if (info.hasUpdate) "发现新版本 v${info.latestVersion}" else "已是最新版本",
                                    style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                )
                                BasicText(
                                    text = "来源：${info.sourceLabel} · 当前 v${info.currentVersion}",
                                    style = TextStyle(color = t.muted, fontSize = 12.sp)
                                )
                                BasicText(
                                    text = info.releaseNotes.take(360),
                                    style = TextStyle(color = t.inkSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(t.surfaceTonal)
                                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { updateDialogInfo = null }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        BasicText("关闭", style = TextStyle(color = t.ink, fontSize = 13.sp))
                                    }
                                    val targetUrl = info.apkDownloadUrl ?: info.htmlUrl
                                    if (info.hasUpdate && targetUrl.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(t.accent)
                                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                    runCatching {
                                                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                                                    }
                                                    updateDialogInfo = null
                                                }
                                                .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            BasicText("前往下载", style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
                                        }
                                    }
                                }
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
        if (!isChangingConfigurations) vm.flushPendingIconSwitch()
        super.onStop()
    }

    override fun onDestroy() {
        speaker.release()
        fx.release()
        super.onDestroy()
    }
}
