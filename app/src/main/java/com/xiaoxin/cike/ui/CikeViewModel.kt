package com.xiaoxin.cike.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoxin.cike.data.local.ReviewLogEntity
import com.xiaoxin.cike.data.local.StoredThemeConfig
import com.xiaoxin.cike.data.local.ThemePreferences
import com.xiaoxin.cike.data.local.VocabDatabase
import com.xiaoxin.cike.data.local.WordBookEntity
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CikeUiState(
    val books: List<WordBookSummary> = emptyList(),
    val allCards: List<WordCard> = emptyList(),
    val currentIndex: Int = 0,
    val totalReviewsToday: Int = 0,
    val dueCount: Int = 0,
    val masteredCount: Int = 0
)

class CikeViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = VocabDatabase.getInstance(application).vocabDao()
    private val themePrefs = ThemePreferences(application)
    private val currentIndex = MutableStateFlow(0)

    val themeConfig: StateFlow<StoredThemeConfig> = themePrefs.themeConfig
        .stateIn(viewModelScope, SharingStarted.Eagerly, StoredThemeConfig())

    val uiState: StateFlow<CikeUiState> = combine(
        dao.observeBooks(),
        dao.observeAllCards(),
        dao.observeAllProgress(),
        dao.observeRecentLogs(),
        currentIndex
    ) { books, cardEntities, progressEntities, logs, idx ->
        val now = System.currentTimeMillis()
        val progressMap = progressEntities.associateBy { it.keyHash }
        val domainCards = cardEntities.map { it.toDomain(progressMap[it.keyHash]) }
        val summaries = books.map { it.toSummary(cardEntities, progressMap, now) }
        val due = domainCards.count { it.dueAtEpochMs <= now }
        val mastered = domainCards.count { it.reps >= 2 && it.lapses == 0 }
        CikeUiState(
            books = summaries,
            allCards = domainCards,
            currentIndex = idx.coerceIn(0, (domainCards.size - 1).coerceAtLeast(0)),
            totalReviewsToday = logs.size,
            dueCount = due,
            masteredCount = mastered
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, CikeUiState())

    init {
        viewModelScope.launch { seedStarterDeckIfEmpty() }
    }

    private suspend fun seedStarterDeckIfEmpty() {
        if (dao.countCards() > 0) return
        val bookId = "starter_core"
        dao.upsertBook(
            WordBookEntity(
                id = bookId,
                title = "核心高频词",
                summary = "内置示例词书 · 可随时导入 .xxt"
            )
        )
        val starters = listOf(
            WordCard(
                keyHash = XxtParser.stableKeyHash("serendipity", "List 1"),
                word = "serendipity",
                phonetic = "/ˌser.ənˈdɪp.ə.ti/",
                coreMeanings = listOf("缘分", "意外之喜"),
                explanation = "n. 缘分；意外发现珍奇事物的机缘",
                exampleEn = "Finding this quiet library was pure serendipity.",
                chapter = "List 1",
                tags = listOf("高频", "雅思")
            ),
            WordCard(
                keyHash = XxtParser.stableKeyHash("resilient", "List 1"),
                word = "resilient",
                phonetic = "/rɪˈzɪl.jənt/",
                coreMeanings = listOf("有韧性的", "能迅速恢复的"),
                explanation = "adj. 有弹性的；能迅速恢复适应的",
                exampleEn = "Materials with high strength are more resilient.",
                chapter = "List 1",
                tags = listOf("高频", "考研")
            ),
            WordCard(
                keyHash = XxtParser.stableKeyHash("pragmatic", "List 1"),
                word = "pragmatic",
                phonetic = "/præɡˈmæt.ɪk/",
                coreMeanings = listOf("务实的", "实用的"),
                explanation = "adj. 务实的；讲究实际的",
                exampleEn = "We took a pragmatic approach to the design.",
                chapter = "List 1",
                tags = listOf("四六级", "考研")
            ),
            WordCard(
                keyHash = XxtParser.stableKeyHash("ephemeral", "List 1"),
                word = "ephemeral",
                phonetic = "/ɪˈfem.ər.əl/",
                coreMeanings = listOf("短暂的", "转瞬即逝的"),
                explanation = "adj. 短暂的；瞬息的",
                exampleEn = "Morning mist over the lake is ephemeral.",
                chapter = "List 1",
                tags = listOf("雅思", "高频")
            ),
            WordCard(
                keyHash = XxtParser.stableKeyHash("coherent", "List 2"),
                word = "coherent",
                phonetic = "/koʊˈhɪr.ənt/",
                coreMeanings = listOf("连贯的", "有条理的"),
                explanation = "adj. 连贯的；逻辑一致的",
                exampleEn = "She presented a clear and coherent plan.",
                chapter = "List 2",
                tags = listOf("六级", "写作")
            )
        )
        dao.upsertCards(starters.map { it.toEntity(bookId) })
    }

    fun rateCurrentCard(rating: ReviewRating) {
        val state = uiState.value
        val card = state.allCards.getOrNull(state.currentIndex) ?: return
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
            if (state.allCards.isNotEmpty()) {
                currentIndex.value = (state.currentIndex + 1) % state.allCards.size
            }
        }
    }

    fun importXxtText(rawText: String, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val banks = XxtParser.parseBanks(rawText)
                var totalImported = 0
                banks.forEach { bank ->
                    val bookId = XxtParser.stableKeyHash(bank.title, "book")
                    dao.upsertBook(WordBookEntity(id = bookId, title = bank.title, summary = bank.summary ?: "导入自 .xxt"))
                    val cards = XxtParser.bankToCards(bank)
                    dao.upsertCards(cards.map { it.toEntity(bookId) })
                    totalImported += cards.size
                }
                currentIndex.value = 0
                onDone(totalImported)
            }
        }
    }

    fun exportWeakCardsAsXxt(): String {
        val weak = uiState.value.allCards.filter { it.lapses > 0 || it.difficulty >= 6.0 }
            .ifEmpty { uiState.value.allCards }
        return XxtParser.exportCardsToXxt("词刻生词本", "导出自词刻 v1.0.0", weak)
    }

    fun setPalette(palette: AppThemePalette) {
        viewModelScope.launch {
            themePrefs.setPalette(palette)
            AppIconManager.switchIcon(getApplication(), palette)
        }
    }

    fun setMaterial(material: AppMaterialStyle) {
        viewModelScope.launch { themePrefs.setMaterial(material) }
    }

    fun setMode(mode: ThemeMode) {
        viewModelScope.launch { themePrefs.setMode(mode) }
    }
}
