package com.xiaoxin.cike.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoxin.cike.data.local.ReviewLogEntity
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
    val activeBookCards: List<WordCard> = emptyList(),
    val currentIndex: Int = 0,
    val todayReviews: Int = 0,
    val last7DaysPace: List<Float> = List(7) { 0f },
    val dueCount: Int = 0,
    val masteredCount: Int = 0,
    val bannerMessage: String? = null
)

class CikeViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = VocabDatabase.getInstance(application).vocabDao()
    private val prefs = ThemePreferences(application)

    private val activeBookId = MutableStateFlow<String?>(null)
    private val currentIndex = MutableStateFlow(0)
    private val bannerMessage = MutableStateFlow<String?>(null)
    private var iconSwitchJob: Job? = null
    private var bannerJob: Job? = null
    private var pendingIconPalette: AppThemePalette? = null

    private val sevenDaysAgoMs: Long = dayStartMs(offsetDays = -6)

    val appConfig: StateFlow<StoredAppConfig> = prefs.config
        .stateIn(viewModelScope, SharingStarted.Eagerly, StoredAppConfig())

    val uiState: StateFlow<CikeUiState> = combine(
        dao.observeBooks(),
        dao.observeAllCards(),
        dao.observeAllProgress(),
        dao.observeLogsSince(sevenDaysAgoMs),
        activeBookId,
        currentIndex,
        bannerMessage
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val books = arr[0] as List<WordBookEntity>
        @Suppress("UNCHECKED_CAST")
        val cardEntities = arr[1] as List<WordCardEntity>
        @Suppress("UNCHECKED_CAST")
        val progressEntities = arr[2] as List<WordProgressEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = arr[3] as List<ReviewLogEntity>
        val selectedBookId = arr[4] as String?
        val idx = arr[5] as Int
        val banner = arr[6] as String?

        val now = System.currentTimeMillis()
        val progressMap = progressEntities.associateBy { it.keyHash }
        val summaries = books.map { it.toSummary(cardEntities, progressMap, now) }

        val resolvedBookId = selectedBookId?.takeIf { id -> books.any { it.id == id } }
            ?: books.firstOrNull()?.id
        val scopedCards = cardEntities
            .filter { resolvedBookId == null || it.bookId == resolvedBookId }
            .map { it.toDomain(progressMap[it.keyHash]) }

        // Real local 7-day aggregation from review_logs
        val todayStart = dayStartMs(0)
        val dayBuckets = FloatArray(7)
        var todayCount = 0
        logs.forEach { log ->
            if (log.reviewedAtMs >= todayStart) todayCount++
            val dayIdx = ((log.reviewedAtMs - sevenDaysAgoMs) / 86_400_000L).toInt()
            if (dayIdx in 0..6) dayBuckets[dayIdx] += 1f
        }

        val allDue = cardEntities.count { (progressMap[it.keyHash]?.dueAtEpochMs ?: 0L) <= now }
        val allMastered = cardEntities.count { (progressMap[it.keyHash]?.reps ?: 0) >= 2 && (progressMap[it.keyHash]?.lapses ?: 0) == 0 }

        CikeUiState(
            books = summaries,
            activeBookId = resolvedBookId,
            activeBookCards = scopedCards,
            currentIndex = idx.coerceIn(0, (scopedCards.size - 1).coerceAtLeast(0)),
            todayReviews = todayCount,
            last7DaysPace = dayBuckets.toList(),
            dueCount = allDue,
            masteredCount = allMastered,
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
                WordCard(XxtParser.stableKeyHash("serendipity", "List 1", coreId), "serendipity", "/ˌser.ənˈdɪp.ə.ti/", listOf("缘分", "意外之喜"), "n. 缘分；意外发现珍奇事物的机缘", "Finding this quiet library was pure serendipity.", "", "List 1", listOf("高频", "雅思")),
                WordCard(XxtParser.stableKeyHash("resilient", "List 1", coreId), "resilient", "/rɪˈzɪl.jənt/", listOf("有韧性的", "能迅速恢复的"), "adj. 有弹性的；能迅速恢复适应的", "Materials with high strength are more resilient.", "", "List 1", listOf("高频", "考研")),
                WordCard(XxtParser.stableKeyHash("pragmatic", "List 1", coreId), "pragmatic", "/præɡˈmæt.ɪk/", listOf("务实的", "实用的"), "adj. 务实的；讲究实际的", "We took a pragmatic approach to the design.", "", "List 1", listOf("四六级", "考研")),
                WordCard(XxtParser.stableKeyHash("ephemeral", "List 1", coreId), "ephemeral", "/ɪˈfem.ər.əl/", listOf("短暂的", "转瞬即逝的"), "adj. 短暂的；瞬息的", "Morning mist over the lake is ephemeral.", "", "List 1", listOf("雅思", "高频"))
            ).map { it.toEntity(coreId) }
        )

        val writingId = "starter_writing"
        dao.upsertBook(WordBookEntity(writingId, "写作进阶词", ""))
        dao.upsertCards(
            listOf(
                WordCard(XxtParser.stableKeyHash("coherent", "Unit 1", writingId), "coherent", "/koʊˈhɪr.ənt/", listOf("连贯的", "有条理的"), "adj. 连贯的；逻辑一致的", "She presented a clear and coherent plan.", "", "Unit 1", listOf("六级", "写作")),
                WordCard(XxtParser.stableKeyHash("substantiate", "Unit 1", writingId), "substantiate", "/səbˈstæn.ʃi.eɪt/", listOf("证实", "证明"), "v. 证实；提供证据支持", "Please substantiate your argument with data.", "", "Unit 1", listOf("考研", "写作")),
                WordCard(XxtParser.stableKeyHash("mitigate", "Unit 1", writingId), "mitigate", "/ˈmɪt.ɪ.ɡeɪt/", listOf("缓解", "减轻"), "v. 减轻；缓和负面影响", "New policies aim to mitigate urban traffic.", "", "Unit 1", listOf("雅思", "写作")),
                WordCard(XxtParser.stableKeyHash("concise", "Unit 1", writingId), "concise", "/kənˈsaɪs/", listOf("简洁的", "简明的"), "adj. 简洁的；言简意赅的", "Keep the summary concise and direct.", "", "Unit 1", listOf("写作", "高频"))
            ).map { it.toEntity(writingId) }
        )
    }

    fun selectBook(bookId: String) {
        activeBookId.value = bookId
        currentIndex.value = 0
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            dao.deleteCardsByBook(bookId)
            dao.deleteBook(bookId)
            if (activeBookId.value == bookId) {
                activeBookId.value = null
                currentIndex.value = 0
            }
            showBanner("已删除词书")
        }
    }

    fun rateCurrentCard(rating: ReviewRating) {
        val state = uiState.value
        val card = state.activeBookCards.getOrNull(state.currentIndex) ?: return
        viewModelScope.launch {
            val next = FsrsScheduler.schedule(
                FsrsState(card.stability, card.difficulty, card.reps, card.lapses, 0.0, card.dueAtEpochMs),
                rating
            )
            dao.upsertProgress(
                WordProgressEntity(
                    keyHash = card.keyHash,
                    stability = next.stability,
                    difficulty = next.difficulty,
                    reps = next.reps,
                    lapses = next.lapses,
                    dueAtEpochMs = next.dueAtEpochMs
                )
            )
            dao.insertLog(ReviewLogEntity(keyHash = card.keyHash, rating = rating.code))
            if (state.activeBookCards.isNotEmpty()) {
                currentIndex.value = (state.currentIndex + 1) % state.activeBookCards.size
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
                if (lastBookId != null) {
                    activeBookId.value = lastBookId
                    currentIndex.value = 0
                }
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
            currentIndex.value = 0
            showBanner("已重置复习进度")
        }
    }

    fun setPalette(palette: AppThemePalette) {
        viewModelScope.launch { prefs.setPalette(palette) }
        pendingIconPalette = palette
        iconSwitchJob?.cancel()
        iconSwitchJob = viewModelScope.launch {
            delay(800L)
            pendingIconPalette?.let {
                AppIconManager.switchIcon(getApplication(), it)
                pendingIconPalette = null
            }
        }
    }

    fun flushPendingIconSwitch() {
        val pending = pendingIconPalette ?: return
        iconSwitchJob?.cancel()
        pendingIconPalette = null
        AppIconManager.switchIcon(getApplication(), pending)
    }

    fun setMaterial(material: AppMaterialStyle) { viewModelScope.launch { prefs.setMaterial(material) } }
    fun setMode(mode: ThemeMode) { viewModelScope.launch { prefs.setMode(mode) } }
    fun setDailyGoal(goal: Int) { viewModelScope.launch { prefs.setDailyGoal(goal) } }
    fun setAutoSpeak(enabled: Boolean) { viewModelScope.launch { prefs.setAutoSpeak(enabled) } }
}
