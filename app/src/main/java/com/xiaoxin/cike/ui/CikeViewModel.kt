package com.xiaoxin.cike.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.xiaoxin.cike.data.local.BackupManager
import com.xiaoxin.cike.data.local.ConfusionPairEntity
import com.xiaoxin.cike.data.local.ExportFormat
import com.xiaoxin.cike.data.local.ExportManager
import com.xiaoxin.cike.data.local.ReviewLogEntity
import com.xiaoxin.cike.data.local.SessionRecordEntity
import com.xiaoxin.cike.data.local.SessionSnapshotStore
import com.xiaoxin.cike.data.local.StoredAppConfig
import com.xiaoxin.cike.data.local.ThemePreferences
import com.xiaoxin.cike.data.local.VocabDatabase
import com.xiaoxin.cike.data.local.WordBookEntity
import com.xiaoxin.cike.data.local.WordCardEntity
import com.xiaoxin.cike.data.local.WordProgressEntity
import com.xiaoxin.cike.data.local.toDomain
import com.xiaoxin.cike.data.local.toEntity
import com.xiaoxin.cike.data.local.toSummary
import com.xiaoxin.cike.data.model.WordBookSummary
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.data.parser.XxtParser
import com.xiaoxin.cike.domain.fsrs.FsrsScheduler
import com.xiaoxin.cike.domain.fsrs.FsrsState
import com.xiaoxin.cike.domain.fsrs.ReviewRating
import com.xiaoxin.cike.domain.study.ActiveStudySnapshot
import com.xiaoxin.cike.domain.study.ConfusionAnalyzer
import com.xiaoxin.cike.domain.study.ConfusionDisplayItem
import com.xiaoxin.cike.domain.study.ExamCrunchPlanner
import com.xiaoxin.cike.domain.study.ExamCrunchReport
import com.xiaoxin.cike.system.CikeWidgetProvider
import com.xiaoxin.cike.system.ReminderScheduler
import com.xiaoxin.cike.ui.theme.AppIconManager
import com.xiaoxin.cike.ui.theme.AppMaterialStyle
import com.xiaoxin.cike.ui.theme.AppThemePalette
import com.xiaoxin.cike.ui.theme.ThemeMode
import com.xiaoxin.cike.data.remote.GitHubMirror
import com.xiaoxin.cike.data.remote.GitHubSourceEntry
import com.xiaoxin.cike.data.remote.AiConfigStore
import com.xiaoxin.cike.data.remote.AiGeneratedWordItem
import com.xiaoxin.cike.data.remote.AiUsageStats
import com.xiaoxin.cike.data.remote.AiUsageStore
import com.xiaoxin.cike.data.remote.AiProviderConfig
import com.xiaoxin.cike.data.remote.GitHubWordbookClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class CikeUiState(
    val books: List<WordBookSummary> = emptyList(),
    val activeBookId: String? = null,
    val allCards: List<WordCard> = emptyList(),
    val activeBookCards: List<WordCard> = emptyList(),
    val wrongBookCards: List<WordCard> = emptyList(),
    val starredCards: List<WordCard> = emptyList(),
    val roundCards: List<WordCard> = emptyList(),
    val allDueRoundCards: List<WordCard> = emptyList(),
    val todayReviews: Int = 0,
    val todayFocusSec: Int = 0,
    val streakDays: Int = 0,
    val last7DaysPace: List<Float> = List(7) { 0f },
    val dailyCounts70: List<Int> = List(70) { 0 },
    val sessionRecords: List<SessionRecordEntity> = emptyList(),
    val dueCount: Int = 0,
    val masteredCount: Int = 0,
    val pausedBookIds: Set<String> = emptySet(),
    val confusionPairs: List<ConfusionDisplayItem> = emptyList(),
    val confusionOpponentMap: Map<String, Set<String>> = emptyMap(),
    val fastCount: Int = 0,
    val hesitantCount: Int = 0,
    val stubbornCount: Int = 0,
    val examReport: ExamCrunchReport? = null,
    val charErrorCounts: Map<String, Int> = emptyMap(),
    val bannerMessage: String? = null
)

class CikeViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = VocabDatabase.getInstance(application).vocabDao()
    private val prefs = ThemePreferences(application)
    private val snapshotStore = SessionSnapshotStore(application)
    private val analyticsPrefs = application.getSharedPreferences("cike_analytics_cache", Context.MODE_PRIVATE)
    private val aiConfigStore = AiConfigStore(application)
    private val _aiConfigs = MutableStateFlow(aiConfigStore.loadAll())
    val aiConfigs: StateFlow<Map<String, AiProviderConfig>> = _aiConfigs
    private val _activeAiPresetId = MutableStateFlow(aiConfigStore.loadActivePresetId())
    val activeAiPresetId: StateFlow<String> = _activeAiPresetId
    val aiUsageStore = AiUsageStore(application)
    private val _aiUsageStats = MutableStateFlow(aiUsageStore.load())
    val aiUsageStats: StateFlow<AiUsageStats> = _aiUsageStats

    private val activeBookId = MutableStateFlow<String?>(null)
    private val bannerMessage = MutableStateFlow<String?>(null)
    private val activeSnapshots = MutableStateFlow<Map<String, ActiveStudySnapshot>>(snapshotStore.loadAll())
    private val charErrorCounts = MutableStateFlow<Map<String, Int>>(loadCharErrorCounts())
    private val repoJson = Json { ignoreUnknownKeys = true }
    private val _gitHubSources = MutableStateFlow(loadGitHubSources())
    val gitHubSources: StateFlow<List<GitHubSourceEntry>> = _gitHubSources
    private val _activeGitHubSourceId = MutableStateFlow(
        analyticsPrefs.getString("github_active_source", GitHubWordbookClient.DEFAULT_SOURCE.id)
            ?: GitHubWordbookClient.DEFAULT_SOURCE.id
    )
    val activeGitHubSourceId: StateFlow<String> = _activeGitHubSourceId
    private val _selectedGitHubMirror = MutableStateFlow(
        GitHubMirror.fromId(analyticsPrefs.getString("github_mirror", GitHubMirror.JSDELIVR.id))
    )
    val selectedGitHubMirror: StateFlow<GitHubMirror> = _selectedGitHubMirror
    private var bannerJob: Job? = null
    private var pendingIconPalette: AppThemePalette? = null

    private val seventyDaysAgoMs: Long = dayStartMs(offsetDays = -69)
    private val sevenDaysAgoMs: Long = dayStartMs(offsetDays = -6)

    val appConfig: StateFlow<StoredAppConfig> = prefs.config
        .stateIn(viewModelScope, SharingStarted.Eagerly, prefs.readCachedConfig())

    private var latestProgressMap: Map<String, WordProgressEntity> = emptyMap()

    val uiState: StateFlow<CikeUiState> = combine(
        dao.observeBooks(),
        dao.observeAllCards(),
        dao.observeAllProgress(),
        dao.observeLogsSince(seventyDaysAgoMs),
        dao.observeSessionRecords(30),
        activeBookId,
        bannerMessage,
        activeSnapshots,
        dao.observeConfusionPairs(),
        charErrorCounts
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val books = arr[0] as List<WordBookEntity>
        @Suppress("UNCHECKED_CAST")
        val cardEntities = arr[1] as List<WordCardEntity>
        @Suppress("UNCHECKED_CAST")
        val progressEntities = arr[2] as List<WordProgressEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = arr[3] as List<ReviewLogEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = arr[4] as List<SessionRecordEntity>
        val selectedBookId = arr[5] as String?
        val banner = arr[6] as String?
        @Suppress("UNCHECKED_CAST")
        val snapshots = arr[7] as Map<String, ActiveStudySnapshot>
        @Suppress("UNCHECKED_CAST")
        val confusionEntities = arr[8] as List<ConfusionPairEntity>
        @Suppress("UNCHECKED_CAST")
        val charErrs = arr[9] as Map<String, Int>

        val now = System.currentTimeMillis()
        val progressMap = progressEntities.associateBy { it.keyHash }
        latestProgressMap = progressMap
        val summaries = books.map { it.toSummary(cardEntities, progressMap, now) }

        val resolvedBookId = selectedBookId?.takeIf { id -> books.any { it.id == id } } ?: books.firstOrNull()?.id
        val allDomainCards = cardEntities.map { it.toDomain(progressMap[it.keyHash]) }
        val scopedCards = cardEntities
            .filter { resolvedBookId == null || it.bookId == resolvedBookId }
            .map { it.toDomain(progressMap[it.keyHash]) }
        val wrongCards = allDomainCards.filter { !it.isSlashed && ((progressMap[it.keyHash]?.errorCountTotal ?: 0) > 0 || progressMap[it.keyHash]?.needsRequeueNextRound == true) }
        val starredList = allDomainCards.filter { it.isStarred }

        val examReport = ExamCrunchPlanner.evaluate(allDomainCards, appConfig.value.examDateEpochMs, now)
        val highRiskKeys = examReport?.highRiskKeys.orEmpty()

        val roundLimit = appConfig.value.roundSize.coerceIn(5, 100)
        fun pickRound(source: List<WordCard>): List<WordCard> {
            val alive = source.filter { !it.isSlashed }
            if (alive.isEmpty()) return emptyList()
            val priorityRequeue = alive.filter { progressMap[it.keyHash]?.needsRequeueNextRound == true }
            val examPriority = alive.filter { it.keyHash in highRiskKeys }
            val dueByCurve = alive.filter {
                val p = progressMap[it.keyHash]
                p != null && !p.needsRequeueNextRound && p.dueAtEpochMs <= now
            }
            val unseen = alive.filter { progressMap[it.keyHash] == null }
            return (priorityRequeue + examPriority + dueByCurve + unseen).distinctBy { it.keyHash }.ifEmpty { alive }.take(roundLimit)
        }
        val roundList = pickRound(scopedCards)
        val crossDueList = pickRound(allDomainCards)

        // 70-day heatmap + 7-day pace + streak days
        val buckets70 = IntArray(70)
        val buckets7 = FloatArray(7)
        val todayStart = dayStartMs(0)
        var todayCount = 0
        logs.forEach { log ->
            if (log.reviewedAtMs >= todayStart) todayCount++
            val idx70 = ((log.reviewedAtMs - seventyDaysAgoMs) / 86_400_000L).toInt()
            if (idx70 in 0..69) buckets70[idx70] += 1
            if (log.reviewedAtMs >= sevenDaysAgoMs) {
                val idx7 = ((log.reviewedAtMs - sevenDaysAgoMs) / 86_400_000L).toInt()
                if (idx7 in 0..6) buckets7[idx7] += 1f
            }
        }
        val todayFocus = sessions.filter { it.finishedAtMs >= todayStart }.sumOf { it.durationSec }

        var streak = 0
        for (i in 69 downTo 0) {
            if (buckets70[i] > 0) streak++ else if (i < 69) break
        }

        val allDue = cardEntities.count {
            val p = progressMap[it.keyHash]
            p?.isSlashed != true && (p == null || p.needsRequeueNextRound || p.dueAtEpochMs <= now)
        }
        val allMastered = cardEntities.count {
            val p = progressMap[it.keyHash]
            p != null && (p.isSlashed || (p.reps >= 2 && !p.needsRequeueNextRound))
        }

        val sampleWord = roundList.firstOrNull() ?: allDomainCards.firstOrNull()
        if (sampleWord != null) {
            CikeWidgetProvider.pushUpdate(
                getApplication(),
                "$todayCount / ${appConfig.value.dailyGoal}",
                sampleWord.word,
                sampleWord.coreMeanings.joinToString(" · ").ifBlank { sampleWord.explanation }
            )
        }

        val confusionDisplay = ConfusionAnalyzer.buildDisplayPairs(allDomainCards, confusionEntities, limit = 8)
        val opponentMap = mutableMapOf<String, MutableSet<String>>()
        confusionEntities.forEach { p ->
            opponentMap.getOrPut(p.keyA) { mutableSetOf() }.add(p.keyB)
            opponentMap.getOrPut(p.keyB) { mutableSetOf() }.add(p.keyA)
        }

        var fastCnt = 0
        var hesitantCnt = 0
        var stubbornCnt = 0
        progressEntities.forEach { p ->
            when {
                p.errorCountTotal >= 2 || p.avgResponseMs > 4500L -> stubbornCnt++
                p.avgResponseMs in 1800L..4500L -> hesitantCnt++
                p.reps > 0 || p.avgResponseMs in 1L..1799L -> fastCnt++
            }
        }

        CikeUiState(
            books = summaries,
            activeBookId = resolvedBookId,
            allCards = allDomainCards,
            activeBookCards = scopedCards,
            wrongBookCards = wrongCards,
            starredCards = starredList,
            roundCards = roundList,
            allDueRoundCards = crossDueList,
            todayReviews = todayCount,
            todayFocusSec = todayFocus,
            streakDays = streak,
            last7DaysPace = buckets7.toList(),
            dailyCounts70 = buckets70.toList(),
            sessionRecords = sessions,
            dueCount = allDue,
            masteredCount = allMastered,
            pausedBookIds = snapshots.keys,
            confusionPairs = confusionDisplay,
            confusionOpponentMap = opponentMap.mapValues { it.value.toSet() },
            fastCount = fastCnt,
            hesitantCount = hesitantCnt,
            stubbornCount = stubbornCnt,
            examReport = examReport,
            charErrorCounts = charErrs,
            bannerMessage = banner
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, CikeUiState())

    init {
        viewModelScope.launch { seedStarterBooksIfEmpty() }
    }

    private fun dayStartMs(offsetDays: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return cal.timeInMillis
    }

    private fun showBanner(message: String) {
        bannerMessage.value = message
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            delay(2400L)
            bannerMessage.value = null
        }
    }

    private suspend fun seedStarterBooksIfEmpty() {
        val seedFlagKey = "starter_books_seeded_v1"
        if (analyticsPrefs.getBoolean(seedFlagKey, false)) return

        val existingBooks = dao.getAllBooksOnce()
        if (existingBooks.isNotEmpty()) {
            // Existing user upgrading from an older version: preserve their library and never re-inject starter books
            analyticsPrefs.edit().putBoolean(seedFlagKey, true).apply()
            return
        }

        // Truly fresh install with zero wordbooks
        suspend fun ensureBook(id: String, title: String, cards: List<WordCard>) {
            dao.upsertBook(WordBookEntity(id, title, ""))
            dao.upsertCards(cards.map { it.toEntity(id) })
        }

        val coreId = "starter_core"
        ensureBook(
            coreId,
            "核心高频词",
            listOf(
                WordCard(XxtParser.stableKeyHash("serendipity", "List 1", coreId), "serendipity", "/ˌser.ənˈdɪp.ə.ti/", listOf("缘分", "意外之喜"), "n. 缘分；意外发现珍奇事物的机缘", "Finding this quiet library was pure serendipity.", "找到这座安静的图书馆真是意外之喜。", "seren + dip + ity", "List 1", listOf("高频", "雅思")),
                WordCard(XxtParser.stableKeyHash("resilient", "List 1", coreId), "resilient", "/rɪˈzɪl.jənt/", listOf("有韧性的", "能迅速恢复的"), "adj. 有弹性的；能迅速恢复适应的", "Materials with high strength are more resilient.", "高强度材料更具韧性。", "re(再) + sili(跳) → 弹回来", "List 1", listOf("高频", "考研")),
                WordCard(XxtParser.stableKeyHash("pragmatic", "List 1", coreId), "pragmatic", "/præɡˈmæt.ɪk/", listOf("务实的", "实用的"), "adj. 务实的；讲究实际的", "We took a pragmatic approach to the design.", "我们在设计上采取了务实的方法。", "pragm(行动) → 重实际行动", "List 1", listOf("四六级", "考研")),
                WordCard(XxtParser.stableKeyHash("ephemeral", "List 1", coreId), "ephemeral", "/ɪˈfem.ər.əl/", listOf("短暂的", "转瞬即逝的"), "adj. 短暂的；瞬息的", "Morning mist over the lake is ephemeral.", "湖面的晨雾转瞬即逝。", "epi + hemer(一天) → 朝生暮死", "List 1", listOf("雅思", "高频"))
            )
        )

        val writingId = "starter_writing"
        ensureBook(
            writingId,
            "写作进阶词",
            listOf(
                WordCard(XxtParser.stableKeyHash("coherent", "Unit 1", writingId), "coherent", "/koʊˈhɪr.ənt/", listOf("连贯的", "有条理的"), "adj. 连贯的；逻辑一致的", "She presented a clear and coherent plan.", "她提出了一个清晰连贯的方案。", "co(共同) + her(粘) → 连在一起", "Unit 1", listOf("六级", "写作")),
                WordCard(XxtParser.stableKeyHash("substantiate", "Unit 1", writingId), "substantiate", "/səbˈstæn.ʃi.eɪt/", listOf("证实", "证明"), "v. 证实；提供证据支持", "Please substantiate your argument with data.", "请用数据证实你的论点。", "sub + stant(站立) → 让观点站住脚", "Unit 1", listOf("考研", "写作")),
                WordCard(XxtParser.stableKeyHash("mitigate", "Unit 1", writingId), "mitigate", "/ˈmɪt.ɪ.ɡeɪt/", listOf("缓解", "减轻"), "v. 减轻；缓和负面影响", "New policies aim to mitigate urban traffic.", "新政策旨在缓解城市交通拥堵。", "mit(温和) + ig + ate → 使缓和", "Unit 1", listOf("雅思", "写作")),
                WordCard(XxtParser.stableKeyHash("concise", "Unit 1", writingId), "concise", "/kənˈsaɪs/", listOf("简洁的", "简明的"), "adj. 简洁的；言简意赅的", "Keep the summary concise and direct.", "保持摘要简洁直接。", "con + cise(切) → 切掉多余部分", "Unit 1", listOf("写作", "高频"))
            )
        )

        val ieltsId = "starter_ielts"
        ensureBook(
            ieltsId,
            "雅思核心词汇",
            listOf(
                WordCard(XxtParser.stableKeyHash("ubiquitous", "List 1", ieltsId), "ubiquitous", "/juːˈbɪk.wɪ.təs/", listOf("无处不在的", "普遍存在的"), "adj. 无处不在的；到处都有的", "Smartphones have become ubiquitous in daily life.", "智能手机在日常生活中已经无处不在。", "ubique(到处) + ous", "List 1", listOf("雅思", "阅读")),
                WordCard(XxtParser.stableKeyHash("alleviate", "List 1", ieltsId), "alleviate", "/əˈliː.vi.eɪt/", listOf("减轻", "缓解"), "v. 减轻痛苦或压力", "Parks help alleviate stress in crowded cities.", "公园有助于缓解拥挤城市的压力。", "ad + levi(轻) + ate → 使变轻", "List 1", listOf("雅思", "同义替换")),
                WordCard(XxtParser.stableKeyHash("sustainable", "List 1", ieltsId), "sustainable", "/səˈsteɪ.nə.bəl/", listOf("可持续的", "环保的"), "adj. 能够长期维持的；可持续发展的", "Solar energy is a sustainable power source.", "太阳能是一种可持续的能源。", "sus + tain(保持) + able", "List 1", listOf("雅思", "环境")),
                WordCard(XxtParser.stableKeyHash("nuance", "List 1", ieltsId), "nuance", "/ˈnuː.ɑːns/", listOf("细微差别", "微妙之处"), "n. 含义、语气或色彩上的细微差别", "Good translators capture every nuance of the text.", "优秀的译者能捕捉文本的每一处细微差别。", "nu(云) → 如云层般细腻的渐变", "List 1", listOf("雅思", "写作")),
                WordCard(XxtParser.stableKeyHash("deteriorate", "List 1", ieltsId), "deteriorate", "/dɪˈtɪr.i.ə.reɪt/", listOf("恶化", "变坏"), "v. 情况或质量逐渐变差", "Air quality may deteriorate during dry winters.", "干燥的冬季空气质量可能会恶化。", "deterior(更差) + ate", "List 1", listOf("雅思", "高频"))
            )
        )

        val cetId = "starter_cet"
        ensureBook(
            cetId,
            "四六级高频词",
            listOf(
                WordCard(XxtParser.stableKeyHash("ambiguous", "Unit 1", cetId), "ambiguous", "/æmˈbɪɡ.ju.əs/", listOf("模棱两可的", "含糊的"), "adj. 有歧义的；意思不明确的", "The instructions were somewhat ambiguous.", "说明文字有些含糊不清。", "ambi(两边) + ig(驱赶) → 两边都能说通", "Unit 1", listOf("四六级", "阅读")),
                WordCard(XxtParser.stableKeyHash("comprehensive", "Unit 1", cetId), "comprehensive", "/ˌkɑːm.prɪˈhen.sɪv/", listOf("全面的", "综合的"), "adj. 内容详尽而全面的", "The book offers a comprehensive guide to grammar.", "这本书提供了一份全面的语法指南。", "com + prehens(抓住) + ive → 全抓住", "Unit 1", listOf("四六级", "高频")),
                WordCard(XxtParser.stableKeyHash("inevitable", "Unit 1", cetId), "inevitable", "/ɪnˈev.ɪ.tə.bəl/", listOf("不可避免的", "必然的"), "adj. 无法避免或阻止的", "Change is an inevitable part of growing up.", "变化是成长中不可避免的一部分。", "in(不) + evit(躲避) + able", "Unit 1", listOf("四六级", "听力")),
                WordCard(XxtParser.stableKeyHash("reluctant", "Unit 1", cetId), "reluctant", "/rɪˈlʌk.tənt/", listOf("不情愿的", "勉强的"), "adj. 不愿意的；犹豫的", "He was reluctant to leave his hometown.", "他不情愿离开家乡。", "re(反) + luct(挣扎) + ant", "Unit 1", listOf("四六级", "高频")),
                WordCard(XxtParser.stableKeyHash("verify", "Unit 1", cetId), "verify", "/ˈver.ə.faɪ/", listOf("核实", "验证"), "v. 证实某事是否真实准确", "Please verify your email before continuing.", "请先验证你的邮箱再继续。", "ver(真实) + ify → 使成真", "Unit 1", listOf("四六级", "实用"))
            )
        )

        val kaoyanId = "starter_kaoyan"
        ensureBook(
            kaoyanId,
            "考研阅读核心",
            listOf(
                WordCard(XxtParser.stableKeyHash("paradigm", "Part 1", kaoyanId), "paradigm", "/ˈper.ə.daɪm/", listOf("范式", "典范"), "n. 典型模式；思维或研究范式", "This discovery shifted the scientific paradigm.", "这一发现改变了科学研究的范式。", "para(旁) + digm(显示) → 摆在旁边的模板", "Part 1", listOf("考研", "学术")),
                WordCard(XxtParser.stableKeyHash("skeptical", "Part 1", kaoyanId), "skeptical", "/ˈskep.tɪ.kəl/", listOf("怀疑的", "持保留态度的"), "adj. 对说法持怀疑态度的", "Reviewers remain skeptical about the claim.", "评审人对该说法仍持怀疑态度。", "skept(看/审视) + ical", "Part 1", listOf("考研", "态度题")),
                WordCard(XxtParser.stableKeyHash("undermine", "Part 1", kaoyanId), "undermine", "/ˌʌn.dərˈmaɪn/", listOf("削弱", "暗中破坏"), "v. 逐渐削弱信任、基础或效果", "Constant delays can undermine team morale.", "持续延误会削弱团队士气。", "under(下面) + mine(挖) → 挖墙脚", "Part 1", listOf("考研", "高频")),
                WordCard(XxtParser.stableKeyHash("empirical", "Part 1", kaoyanId), "empirical", "/ɪmˈpɪr.ɪ.kəl/", listOf("实证的", "经验主义的"), "adj. 基于观察或实验而非理论的", "We need empirical evidence to support this theory.", "我们需要实证证据来支持这一理论。", "em + pir(尝试/经验) + ical", "Part 1", listOf("考研", "学术")),
                WordCard(XxtParser.stableKeyHash("plausible", "Part 1", kaoyanId), "plausible", "/ˈplɔː.zə.bəl/", listOf("看似合理的", "可信的"), "adj. 听起来有道理的；说得通的", "That sounds like a plausible explanation.", "这听起来像是一个合理的解释。", "plaus(鼓掌) + ible → 值得鼓掌赞同的", "Part 1", listOf("考研", "阅读"))
            )
        )

        val dailyId = "starter_daily"
        ensureBook(
            dailyId,
            "日常地道表达",
            listOf(
                WordCard(XxtParser.stableKeyHash("spontaneous", "Day 1", dailyId), "spontaneous", "/spɑːnˈteɪ.ni.əs/", listOf("自发的", "一时兴起的"), "adj. 自然而然发生或临时起意的", "We took a spontaneous weekend trip to the coast.", "我们临时起意去海边度了个周末。", "spont(自愿) + aneous", "Day 1", listOf("口语", "生活")),
                WordCard(XxtParser.stableKeyHash("cozy", "Day 1", dailyId), "cozy", "/ˈkoʊ.zi/", listOf("舒适的", "温馨惬意的"), "adj. 温暖、舒适且令人放松的", "It feels cozy reading by the window on rainy days.", "雨天坐在窗边看书真惬意。", "发音像'抠着被窝' → 温馨舒适", "Day 1", listOf("口语", "高频")),
                WordCard(XxtParser.stableKeyHash("versatile", "Day 1", dailyId), "versatile", "/ˈvɝː.sə.təl/", listOf("多才多艺的", "多用途的"), "adj. 能胜任多种任务或用途的", "This canvas bag is simple and versatile.", "这个帆布包简约又百搭。", "vers(转) + atile → 能灵活转换用途", "Day 1", listOf("口语", "实用")),
                WordCard(XxtParser.stableKeyHash("mindful", "Day 1", dailyId), "mindful", "/ˈmaɪnd.fəl/", listOf("留心的", "专注当下的"), "adj. 意识到并谨慎注意的", "Be mindful of your posture while studying.", "学习时注意保持坐姿。", "mind(心) + ful(满) → 用心的", "Day 1", listOf("口语", "生活")),
                WordCard(XxtParser.stableKeyHash("unwind", "Day 1", dailyId), "unwind", "/ʌnˈwaɪnd/", listOf("放松", "解乏"), "v. 在忙碌后慢慢松弛下来", "A quiet walk helps me unwind after class.", "下课后安静地散散步能帮我放松下来。", "un(解开) + wind(缠绕) → 松开紧绷的弦", "Day 1", listOf("口语", "日常"))
            )
        )
        analyticsPrefs.edit().putBoolean(seedFlagKey, true).apply()
    }

    fun selectBook(bookId: String) { activeBookId.value = bookId }

    fun getSessionSnapshot(sessionKey: String): ActiveStudySnapshot? = activeSnapshots.value[sessionKey]

    fun saveSessionSnapshot(snapshot: ActiveStudySnapshot) {
        val next = activeSnapshots.value + (snapshot.sessionKey to snapshot)
        activeSnapshots.value = next
        viewModelScope.launch { snapshotStore.saveAll(next) }
    }

    fun clearSessionSnapshot(sessionKey: String) {
        if (sessionKey in activeSnapshots.value) {
            val next = activeSnapshots.value - sessionKey
            activeSnapshots.value = next
            viewModelScope.launch { snapshotStore.saveAll(next) }
        }
    }

    fun renameBook(bookId: String, newTitle: String) {
        viewModelScope.launch {
            dao.renameBook(bookId, newTitle)
            showBanner("已重命名词书")
        }
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            dao.deleteCardsByBook(bookId)
            dao.deleteBook(bookId)
            clearSessionSnapshot(bookId)
            if (activeBookId.value == bookId) activeBookId.value = null
            showBanner("已删除词书")
        }
    }

    fun toggleStar(keyHash: String, starred: Boolean) {
        viewModelScope.launch { dao.setCardStarred(keyHash, starred) }
    }

    fun slashWord(keyHash: String) {
        viewModelScope.launch {
            val prev = latestProgressMap[keyHash]
            if (prev == null) {
                dao.upsertProgress(WordProgressEntity(keyHash = keyHash, isSlashed = true, needsRequeueNextRound = false))
            } else {
                dao.setSlashed(keyHash, true)
            }
            showBanner("已斩掉该词，后续不再出现")
        }
    }

    fun splitFilteredToBook(newTitle: String, cards: List<WordCard>, onDone: (Int) -> Unit = {}) {
        if (cards.isEmpty()) return
        val safeTitle = newTitle.trim().ifBlank { "拆分词书" }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val bookId = XxtParser.stableKeyHash(safeTitle, "split_${System.currentTimeMillis()}", "cike")
                    dao.upsertBook(WordBookEntity(id = bookId, title = safeTitle, summary = "从词书标签拆分 · ${cards.size} 词"))
                    val copied = cards.map { c ->
                        val freshKey = XxtParser.stableKeyHash(c.word, c.chapter, bookId)
                        c.copy(
                            keyHash = freshKey,
                            stability = 0.0,
                            difficulty = 5.0,
                            reps = 0,
                            lapses = 0,
                            dueAtEpochMs = 0L,
                            errorCountTotal = 0,
                            avgResponseMs = 0L,
                            isSlashed = false
                        ).toEntity(bookId)
                    }
                    copied.chunked(400).forEach { chunk -> dao.upsertCards(chunk) }
                    runCatching {
                        val booksDir = File(getApplication<Application>().filesDir, "wordbooks").apply { if (!exists()) mkdirs() }
                        val ckeText = ExportManager.exportCards(safeTitle, cards, ExportFormat.CKE)
                        File(booksDir, "$bookId.cke").writeText(ckeText, Charsets.UTF_8)
                    }
                    bookId to copied.size
                }
            }
            res.onSuccess { (bookId, count) ->
                activeBookId.value = bookId
                showBanner("已拆分「$safeTitle」（$count 词）")
                onDone(count)
            }.onFailure {
                showBanner("拆分词书失败")
                onDone(0)
            }
        }
    }

    fun updateAiConfigs(configs: Map<String, AiProviderConfig>, activePresetId: String) {
        _aiConfigs.value = configs
        _activeAiPresetId.value = activePresetId
        aiConfigStore.saveAll(configs, activePresetId)
    }

    fun activeAiConfig(): AiProviderConfig {
        val id = _activeAiPresetId.value
        return _aiConfigs.value[id] ?: AiProviderConfig(presetId = id)
    }

    fun refreshAiUsage() {
        _aiUsageStats.value = aiUsageStore.load()
    }

    fun resetAiUsage() {
        aiUsageStore.reset()
        _aiUsageStats.value = AiUsageStats()
        showBanner("已清空 AI 用量统计")
    }

    fun updateCardAiFields(keyHash: String, exampleEn: String, exampleZh: String, mnemonic: String) {
        viewModelScope.launch {
            dao.updateCardAiFields(keyHash, exampleEn, exampleZh, mnemonic)
        }
    }

    fun importGeneratedWordbook(title: String, items: List<AiGeneratedWordItem>, onDone: (Int) -> Unit) {
        if (items.isEmpty()) { onDone(0); return }
        val safeTitle = title.trim().ifBlank { "AI 定制词书" }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val bookId = XxtParser.stableKeyHash(safeTitle, "ai_${System.currentTimeMillis()}", "cike")
                    dao.upsertBook(WordBookEntity(id = bookId, title = safeTitle, summary = "AI 生成词书 · ${items.size} 词"))
                    val domainCards = items.map { item ->
                        val meanings = item.meaning.split("；", ";", "，", ",").map { it.trim() }.filter { it.isNotBlank() }
                        WordCard(
                            keyHash = XxtParser.stableKeyHash(item.word, item.chapter, bookId),
                            word = item.word,
                            phonetic = item.phonetic,
                            coreMeanings = meanings.ifEmpty { listOf(item.meaning) },
                            explanation = item.meaning,
                            exampleEn = item.exampleEn,
                            exampleZh = item.exampleZh,
                            mnemonic = item.mnemonic,
                            chapter = item.chapter.ifBlank { "List 1" },
                            tags = listOf("AI生成")
                        )
                    }
                    val entities = domainCards.map { it.toEntity(bookId) }
                    entities.chunked(400).forEach { chunk -> dao.upsertCards(chunk) }
                    runCatching {
                        val booksDir = File(getApplication<Application>().filesDir, "wordbooks").apply { if (!exists()) mkdirs() }
                        val ckeText = ExportManager.exportCards(safeTitle, domainCards, ExportFormat.CKE)
                        File(booksDir, "$bookId.cke").writeText(ckeText, Charsets.UTF_8)
                    }
                    bookId to entities.size
                }
            }
            res.onSuccess { (bookId, count) ->
                activeBookId.value = bookId
                showBanner("已生成「$safeTitle」（$count 词）")
                onDone(count)
            }.onFailure {
                showBanner("保存 AI 词书失败")
                onDone(0)
            }
        }
    }

    fun updateMnemonic(keyHash: String, mnemonic: String) {
        viewModelScope.launch {
            dao.updateCardMnemonic(keyHash, mnemonic)
            showBanner("已保存助记")
        }
    }

    fun saveWord(
        bookId: String,
        existingKey: String?,
        word: String,
        phonetic: String,
        meaning: String,
        example: String,
        exampleZh: String,
        mnemonic: String
    ) {
        viewModelScope.launch {
            val key = existingKey ?: XxtParser.stableKeyHash(word, "Custom", bookId)
            dao.upsertCard(
                WordCardEntity(
                    keyHash = key,
                    bookId = bookId,
                    word = word,
                    phonetic = phonetic,
                    coreMeaningsJoined = meaning.split("；", ";", "，", ",").map { it.trim() }.filter { it.isNotBlank() }.joinToString("||"),
                    explanation = meaning,
                    exampleEn = example,
                    exampleZh = exampleZh,
                    mnemonic = mnemonic,
                    chapter = "自定义",
                    tagsJoined = ""
                )
            )
            showBanner(if (existingKey == null) "已添加单词" else "已保存修改")
        }
    }

    fun deleteWord(keyHash: String) {
        viewModelScope.launch {
            dao.deleteCard(keyHash)
            dao.deleteProgress(keyHash)
            showBanner("已删除单词")
        }
    }

    fun resetWordProgress(keyHash: String) {
        viewModelScope.launch {
            dao.deleteProgress(keyHash)
            showBanner("已重置该词进度")
        }
    }

    fun batchStar(keys: List<String>, starred: Boolean) {
        viewModelScope.launch {
            if (keys.isNotEmpty()) dao.setCardsStarred(keys, starred)
            showBanner("已批量标星 ${keys.size} 词")
        }
    }

    fun batchDelete(keys: List<String>) {
        viewModelScope.launch {
            if (keys.isNotEmpty()) {
                dao.deleteCards(keys)
                dao.deleteProgressBatch(keys)
            }
            showBanner("已删除 ${keys.size} 词")
        }
    }

    fun batchResetProgress(keys: List<String>) {
        viewModelScope.launch {
            if (keys.isNotEmpty()) dao.deleteProgressBatch(keys)
            showBanner("已重置 ${keys.size} 词进度")
        }
    }

    fun buildExportContent(title: String, cards: List<WordCard>, format: ExportFormat): String {
        return ExportManager.exportCards(title, cards, format)
    }

    fun notifyBanner(message: String) { showBanner(message) }

    private fun loadGitHubSources(): List<GitHubSourceEntry> {
        val raw = analyticsPrefs.getString("github_sources_json", "").orEmpty()
        val custom = if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching { repoJson.decodeFromString<List<GitHubSourceEntry>>(raw) }
                .getOrDefault(emptyList())
                .filter { !it.isDefault && it.id != GitHubWordbookClient.DEFAULT_SOURCE.id }
        }
        return listOf(GitHubWordbookClient.DEFAULT_SOURCE) + custom
    }

    private fun saveGitHubSources(list: List<GitHubSourceEntry>) {
        val custom = list.filter { !it.isDefault && it.id != GitHubWordbookClient.DEFAULT_SOURCE.id }
        val encoded = repoJson.encodeToString(custom)
        analyticsPrefs.edit().putString("github_sources_json", encoded).apply()
    }

    fun selectGitHubSource(id: String) {
        _activeGitHubSourceId.value = id
        analyticsPrefs.edit().putString("github_active_source", id).apply()
    }

    fun addGitHubSource(name: String, url: String, branch: String) {
        val entry = GitHubSourceEntry(
            id = "custom_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "自定义源" },
            url = url.trim(),
            branch = branch.trim(),
            isDefault = false
        )
        val next = _gitHubSources.value + entry
        _gitHubSources.value = next
        saveGitHubSources(next)
        selectGitHubSource(entry.id)
        showBanner("已添加源「${entry.name}」")
    }

    fun deleteGitHubSource(id: String) {
        if (id == GitHubWordbookClient.DEFAULT_SOURCE.id) return
        val next = _gitHubSources.value.filterNot { it.id == id }
        _gitHubSources.value = next.ifEmpty { listOf(GitHubWordbookClient.DEFAULT_SOURCE) }
        saveGitHubSources(_gitHubSources.value)
        if (_activeGitHubSourceId.value == id) {
            selectGitHubSource(GitHubWordbookClient.DEFAULT_SOURCE.id)
        }
        showBanner("已删除自定义源")
    }

    fun selectGitHubMirror(mirror: GitHubMirror) {
        _selectedGitHubMirror.value = mirror
        analyticsPrefs.edit().putString("github_mirror", mirror.id).apply()
        showBanner("已切换至 ${mirror.label}")
    }

    private fun loadCharErrorCounts(): Map<String, Int> {
        val raw = analyticsPrefs.getString("char_errors", "").orEmpty()
        if (raw.isBlank()) return emptyMap()
        return raw.split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val k = parts[0].trim()
                    val v = parts[1].toIntOrNull()
                    if (k.length == 1 && v != null && v > 0) k to v else null
                } else null
            }
            .toMap()
    }

    private fun saveCharErrorCounts(map: Map<String, Int>) {
        val encoded = map.entries.joinToString(",") { "${it.key}:${it.value}" }
        analyticsPrefs.edit().putString("char_errors", encoded).apply()
    }

    fun recordSpellingCharErrors(chars: List<Char>) {
        if (chars.isEmpty()) return
        val next = charErrorCounts.value.toMutableMap()
        chars.forEach { ch ->
            val k = ch.lowercaseChar().toString()
            if (k.length == 1 && k[0] in 'a'..'z') {
                next[k] = (next[k] ?: 0) + 1
            }
        }
        charErrorCounts.value = next
        saveCharErrorCounts(next)
    }

    fun recordConfusionPair(targetKey: String, wrongOptionKey: String) {
        if (targetKey == wrongOptionKey) return
        val kA = if (targetKey < wrongOptionKey) targetKey else wrongOptionKey
        val kB = if (targetKey < wrongOptionKey) wrongOptionKey else targetKey
        val pk = ConfusionAnalyzer.pairKey(kA, kB)
        viewModelScope.launch {
            val existing = dao.getConfusionPair(pk)
            dao.upsertConfusionPair(
                ConfusionPairEntity(
                    pairKey = pk,
                    keyA = kA,
                    keyB = kB,
                    wrongPicks = (existing?.wrongPicks ?: 0) + 1,
                    lastMissedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun recordOutcome(keyHash: String, isCorrect: Boolean, responseMs: Long = 0L) {
        viewModelScope.launch {
            val rating = when {
                !isCorrect -> ReviewRating.AGAIN
                responseMs in 1L..1799L -> ReviewRating.EASY
                responseMs > 4500L -> ReviewRating.HARD
                else -> ReviewRating.GOOD
            }
            dao.insertLog(ReviewLogEntity(keyHash = keyHash, rating = rating.code))

            if (responseMs > 0L) {
                val prev = latestProgressMap[keyHash] ?: WordProgressEntity(keyHash = keyHash)
                val blendedMs = if (prev.avgResponseMs <= 0L) {
                    responseMs
                } else {
                    ((prev.avgResponseMs * 3L) + responseMs) / 4L
                }
                val updated = prev.copy(avgResponseMs = blendedMs)
                latestProgressMap = latestProgressMap + (keyHash to updated)
                dao.upsertProgress(updated)
            }
        }
    }

    fun completeRound(bookTitle: String, roundErrorsByKey: Map<String, Int>, durationSec: Int, sessionKey: String? = null) {
        viewModelScope.launch {
            val updates = roundErrorsByKey.map { (keyHash, errorsInRound) ->
                val prev = latestProgressMap[keyHash] ?: WordProgressEntity(keyHash = keyHash)
                val hadError = errorsInRound > 0
                val rating = if (hadError) ReviewRating.AGAIN else ReviewRating.GOOD
                val nextFsrs = FsrsScheduler.schedule(
                    FsrsState(prev.stability, prev.difficulty, prev.reps, prev.lapses, 0.0, prev.dueAtEpochMs),
                    rating
                )
                val totalErrors = prev.errorCountTotal + errorsInRound
                val cleanRounds = if (hadError) 0 else prev.consecutiveCleanRounds + 1
                val requeue = hadError || (prev.needsRequeueNextRound && cleanRounds < 1)
                WordProgressEntity(
                    keyHash = keyHash,
                    stability = nextFsrs.stability,
                    difficulty = nextFsrs.difficulty,
                    reps = nextFsrs.reps,
                    lapses = nextFsrs.lapses,
                    dueAtEpochMs = if (requeue) System.currentTimeMillis() else nextFsrs.dueAtEpochMs,
                    errorCountTotal = totalErrors,
                    consecutiveCleanRounds = cleanRounds,
                    needsRequeueNextRound = requeue,
                    avgResponseMs = prev.avgResponseMs,
                    isSlashed = prev.isSlashed
                )
            }
            if (updates.isNotEmpty()) dao.upsertProgressBatch(updates)

            val wordCount = roundErrorsByKey.size
            val errCount = roundErrorsByKey.values.count { it > 0 }
            val accuracy = if (wordCount > 0) (((wordCount - errCount).toFloat() / wordCount) * 100f).toInt().coerceIn(0, 100) else 100
            if (wordCount > 0) {
                dao.insertSessionRecord(
                    SessionRecordEntity(
                        bookTitle = bookTitle,
                        wordCount = wordCount,
                        errorCount = errCount,
                        accuracyPct = accuracy,
                        durationSec = durationSec.coerceAtLeast(1)
                    )
                )
            }
            if (sessionKey != null) clearSessionSnapshot(sessionKey)
            showBanner("本轮学习已完成")
        }
    }

    suspend fun exportBackupJson(): String = BackupManager.exportJson(dao)

    fun restoreBackupJson(rawJson: String) {
        viewModelScope.launch {
            runCatching {
                val count = BackupManager.restoreJson(dao, rawJson)
                showBanner("已恢复 $count 词备份")
            }.onFailure {
                showBanner("备份文件无效")
            }
        }
    }

    fun importWordbookText(rawText: String, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val banks = XxtParser.parseBanks(rawText)
                    if (banks.isEmpty()) throw IllegalArgumentException("词书内容为空")

                    val booksDir = File(getApplication<Application>().filesDir, "wordbooks").apply {
                        if (!exists()) mkdirs()
                    }
                    var totalImported = 0
                    var lastBookId: String? = null
                    banks.forEach { bank ->
                        val safeTitle = bank.title.ifBlank { "未命名词书" }
                        val bookId = XxtParser.stableKeyHash(safeTitle, "book", "cike")
                        dao.upsertBook(WordBookEntity(id = bookId, title = safeTitle, summary = bank.summary))
                        val entities = XxtParser.bankToCards(bank, bookId).map { it.toEntity(bookId) }
                        // Chunked insert prevents SQLite bind/transaction overflow on large 4000+ word books
                        entities.chunked(400).forEach { chunk ->
                            dao.upsertCards(chunk)
                        }
                        // Persist actual .cke copy locally in app storage for durable offline ownership
                        runCatching {
                            val localFile = File(booksDir, "$bookId.cke")
                            localFile.writeText(rawText, Charsets.UTF_8)
                        }
                        lastBookId = bookId
                        totalImported += entities.size
                    }
                    lastBookId to totalImported
                }
            }
            result.onSuccess { (lastBookId, totalImported) ->
                if (lastBookId != null) activeBookId.value = lastBookId
                showBanner("已导入并保存 $totalImported 词到本地")
                onDone(totalImported)
            }.onFailure { err ->
                showBanner("导入失败：${err.message?.take(24) ?: "文件格式无效"}")
                onDone(0)
            }
        }
    }

    fun resetProgress() {
        viewModelScope.launch {
            dao.clearAllProgress()
            dao.clearAllLogs()
            dao.clearAllSessionRecords()
            dao.clearAllConfusionPairs()
            charErrorCounts.value = emptyMap()
            saveCharErrorCounts(emptyMap())
            activeSnapshots.value = emptyMap()
            snapshotStore.saveAll(emptyMap())
            showBanner("已重置复习进度")
        }
    }

    fun setPalette(palette: AppThemePalette) { viewModelScope.launch { prefs.setPalette(palette) }; pendingIconPalette = palette }
    fun flushPendingIconSwitch() { val p = pendingIconPalette ?: return; pendingIconPalette = null; AppIconManager.switchIconIfNeeded(getApplication(), p) }
    fun setMaterial(material: AppMaterialStyle) { viewModelScope.launch { prefs.setMaterial(material) } }
    fun setMode(mode: ThemeMode) { viewModelScope.launch { prefs.setMode(mode) } }
    fun setDailyGoal(goal: Int) { viewModelScope.launch { prefs.setDailyGoal(goal) } }
    fun setRoundSize(size: Int) { viewModelScope.launch { prefs.setRoundSize(size) } }
    fun setFontScale(scale: Float) { viewModelScope.launch { prefs.setFontScale(scale) } }
    fun setHapticsEnabled(enabled: Boolean) { viewModelScope.launch { prefs.setHapticsEnabled(enabled) } }
    fun setSoundEnabled(enabled: Boolean) { viewModelScope.launch { prefs.setSoundEnabled(enabled) } }
    fun setAutoSpeak(enabled: Boolean) { viewModelScope.launch { prefs.setAutoSpeak(enabled) } }
    fun setAccentUs(isUs: Boolean) { viewModelScope.launch { prefs.setAccentUs(isUs) } }
    fun setSpeechRate(rate: Float) { viewModelScope.launch { prefs.setSpeechRate(rate) } }
    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setReminderEnabled(enabled)
            ReminderScheduler.scheduleDaily(getApplication(), enabled, appConfig.value.reminderHour)
            showBanner(if (enabled) "已开启每日提醒" else "已关闭提醒")
        }
    }
    fun setExamDays(days: Int) {
        viewModelScope.launch {
            val epoch = if (days <= 0) 0L else System.currentTimeMillis() + days * 86_400_000L
            prefs.setExamDateEpochMs(epoch)
            showBanner(if (days <= 0) "已关闭考前目标" else "已设定 ${days} 天后考试")
        }
    }
    fun setReminderHour(hour: Int) {
        viewModelScope.launch {
            prefs.setReminderHour(hour)
            if (appConfig.value.reminderEnabled) {
                ReminderScheduler.scheduleDaily(getApplication(), true, hour)
            }
        }
    }
}
