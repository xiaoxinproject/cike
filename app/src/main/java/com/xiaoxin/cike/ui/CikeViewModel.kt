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
import kotlinx.coroutines.Job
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

    private val activeBookId = MutableStateFlow<String?>(null)
    private val bannerMessage = MutableStateFlow<String?>(null)
    private val activeSnapshots = MutableStateFlow<Map<String, ActiveStudySnapshot>>(snapshotStore.loadAll())
    private val charErrorCounts = MutableStateFlow<Map<String, Int>>(loadCharErrorCounts())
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
        val wrongCards = allDomainCards.filter { (progressMap[it.keyHash]?.errorCountTotal ?: 0) > 0 || progressMap[it.keyHash]?.needsRequeueNextRound == true }
        val starredList = allDomainCards.filter { it.isStarred }

        val examReport = ExamCrunchPlanner.evaluate(allDomainCards, appConfig.value.examDateEpochMs, now)
        val highRiskKeys = examReport?.highRiskKeys.orEmpty()

        val roundLimit = appConfig.value.roundSize.coerceIn(5, 100)
        fun pickRound(source: List<WordCard>): List<WordCard> {
            val priorityRequeue = source.filter { progressMap[it.keyHash]?.needsRequeueNextRound == true }
            val examPriority = source.filter { it.keyHash in highRiskKeys }
            val dueByCurve = source.filter {
                val p = progressMap[it.keyHash]
                p != null && !p.needsRequeueNextRound && p.dueAtEpochMs <= now
            }
            val unseen = source.filter { progressMap[it.keyHash] == null }
            return (priorityRequeue + examPriority + dueByCurve + unseen).distinctBy { it.keyHash }.ifEmpty { source }.take(roundLimit)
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
            p == null || p.needsRequeueNextRound || p.dueAtEpochMs <= now
        }
        val allMastered = cardEntities.count {
            val p = progressMap[it.keyHash]
            p != null && p.reps >= 2 && !p.needsRequeueNextRound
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
        if (dao.countCards() > 0) return

        val coreId = "starter_core"
        dao.upsertBook(WordBookEntity(coreId, "核心高频词", ""))
        dao.upsertCards(
            listOf(
                WordCard(XxtParser.stableKeyHash("serendipity", "List 1", coreId), "serendipity", "/ˌser.ənˈdɪp.ə.ti/", listOf("缘分", "意外之喜"), "n. 缘分；意外发现珍奇事物的机缘", "Finding this quiet library was pure serendipity.", "找到这座安静的图书馆真是意外之喜。", "seren + dip + ity", "List 1", listOf("高频", "雅思")),
                WordCard(XxtParser.stableKeyHash("resilient", "List 1", coreId), "resilient", "/rɪˈzɪl.jənt/", listOf("有韧性的", "能迅速恢复的"), "adj. 有弹性的；能迅速恢复适应的", "Materials with high strength are more resilient.", "高强度材料更具韧性。", "re(再) + sili(跳) → 弹回来", "List 1", listOf("高频", "考研")),
                WordCard(XxtParser.stableKeyHash("pragmatic", "List 1", coreId), "pragmatic", "/præɡˈmæt.ɪk/", listOf("务实的", "实用的"), "adj. 务实的；讲究实际的", "We took a pragmatic approach to the design.", "我们在设计上采取了务实的方法。", "pragm(行动) → 重实际行动", "List 1", listOf("四六级", "考研")),
                WordCard(XxtParser.stableKeyHash("ephemeral", "List 1", coreId), "ephemeral", "/ɪˈfem.ər.əl/", listOf("短暂的", "转瞬即逝的"), "adj. 短暂的；瞬息的", "Morning mist over the lake is ephemeral.", "湖面的晨雾转瞬即逝。", "epi + hemer(一天) → 朝生暮死", "List 1", listOf("雅思", "高频"))
            ).map { it.toEntity(coreId) }
        )

        val writingId = "starter_writing"
        dao.upsertBook(WordBookEntity(writingId, "写作进阶词", ""))
        dao.upsertCards(
            listOf(
                WordCard(XxtParser.stableKeyHash("coherent", "Unit 1", writingId), "coherent", "/koʊˈhɪr.ənt/", listOf("连贯的", "有条理的"), "adj. 连贯的；逻辑一致的", "She presented a clear and coherent plan.", "她提出了一个清晰连贯的方案。", "co(共同) + her(粘) → 连在一起", "Unit 1", listOf("六级", "写作")),
                WordCard(XxtParser.stableKeyHash("substantiate", "Unit 1", writingId), "substantiate", "/səbˈstæn.ʃi.eɪt/", listOf("证实", "证明"), "v. 证实；提供证据支持", "Please substantiate your argument with data.", "请用数据证实你的论点。", "sub + stant(站立) → 让观点站住脚", "Unit 1", listOf("考研", "写作")),
                WordCard(XxtParser.stableKeyHash("mitigate", "Unit 1", writingId), "mitigate", "/ˈmɪt.ɪ.ɡeɪt/", listOf("缓解", "减轻"), "v. 减轻；缓和负面影响", "New policies aim to mitigate urban traffic.", "新政策旨在缓解城市交通拥堵。", "mit(温和) + ig + ate → 使缓和", "Unit 1", listOf("雅思", "写作")),
                WordCard(XxtParser.stableKeyHash("concise", "Unit 1", writingId), "concise", "/kənˈsaɪs/", listOf("简洁的", "简明的"), "adj. 简洁的；言简意赅的", "Keep the summary concise and direct.", "保持摘要简洁直接。", "con + cise(切) → 切掉多余部分", "Unit 1", listOf("写作", "高频"))
            ).map { it.toEntity(writingId) }
        )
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
                    avgResponseMs = prev.avgResponseMs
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
            runCatching {
                val banks = XxtParser.parseBanks(rawText)
                var totalImported = 0
                var lastBookId: String? = null
                banks.forEach { bank ->
                    val bookId = XxtParser.stableKeyHash(bank.title, "book", "cike")
                    dao.upsertBook(WordBookEntity(id = bookId, title = bank.title, summary = ""))
                    val cards = XxtParser.bankToCards(bank, bookId)
                    dao.upsertCards(cards.map { it.toEntity(bookId) })
                    lastBookId = bookId
                    totalImported += cards.size
                }
                if (lastBookId != null) activeBookId.value = lastBookId
                showBanner("已导入 $totalImported 词")
                onDone(totalImported)
            }.onFailure {
                showBanner("无法导入该文件")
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
