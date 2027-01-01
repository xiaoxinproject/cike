package com.xiaoxin.cike.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.model.WordBookSummary
import com.xiaoxin.cike.ui.components.BookShelfCarousel
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeHorizontal
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface

@Composable
fun HomeScreen(
    books: List<WordBookSummary>,
    activeBookId: String?,
    dueCount: Int,
    masteredCount: Int,
    wrongCount: Int,
    starredCount: Int,
    pausedBookIds: Set<String>,
    onSelectBook: (String) -> Unit,
    onStartBookStudy: (String) -> Unit,
    onStartAllDueStudy: () -> Unit,
    onDeleteBook: (String) -> Unit,
    onRenameBook: (String, String) -> Unit,
    onOpenWordList: (String) -> Unit,
    onOpenWrongBook: () -> Unit,
    onOpenStarredBook: () -> Unit,
    onOpenAudioLoop: () -> Unit,
    onOpenConstellation: () -> Unit = {},
    onOpenBlindListen: () -> Unit = {},
    onOpenCloze: () -> Unit = {},
    onOpenAiPodcast: () -> Unit = {},
    onImportBook: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    var searchBookQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(0) } // 0 = 默认, 1 = 进度, 2 = 词数

    val displayBooks = remember(books, searchBookQuery, sortMode) {
        val q = searchBookQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) books else books.filter { it.title.lowercase().contains(q) }
        when (sortMode) {
            1 -> filtered.sortedByDescending { if (it.totalCount > 0) it.masteredCount.toFloat() / it.totalCount else 0f }
            2 -> filtered.sortedByDescending { it.totalCount }
            else -> filtered
        }
    }
    val activeBook = displayBooks.firstOrNull { it.id == activeBookId } ?: displayBooks.firstOrNull() ?: books.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxSize()
            .edgeFadeVertical(topFraction = 0.025f, bottomFraction = 0.11f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = "词刻",
                style = TextStyle(color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .vocabSurface(shape = RoundedCornerShape(999.dp), useTonalFill = true)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpenAudioLoop() }
                        .padding(horizontal = 13.dp, vertical = 9.dp)
                ) {
                    BasicText("磨耳朵", style = TextStyle(color = t.ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                }
                Box(
                    modifier = Modifier
                        .vocabSurface(shape = RoundedCornerShape(999.dp), useTonalFill = true)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onImportBook() }
                        .padding(horizontal = 15.dp, vertical = 9.dp)
                ) {
                    BasicText(
                        text = "+ 导入词书",
                        style = TextStyle(color = t.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile("待复习", "$dueCount", Modifier.weight(1f))
            MetricTile("已掌握", "$masteredCount", Modifier.weight(1f))
        }

        // Quick virtual books: 错词本 & 收藏本
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickChipTile("错词本", "$wrongCount 词", onOpenWrongBook, Modifier.weight(1f))
            QuickChipTile("收藏本", "$starredCount 词", onOpenStarredBook, Modifier.weight(1f))
        }

        // Innovative practice modes strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .edgeFadeHorizontal(leftFraction = 0.02f, rightFraction = 0.08f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LabModePill("词根星座", "图谱", onOpenConstellation)
            LabModePill("听音抓词", "盲听", onOpenBlindListen)
            LabModePill("语境填空", "例句", onOpenCloze)
            LabModePill("双语播客", "AI", onOpenAiPodcast)
        }

        // Cross-book mixed review entry
        if (dueCount > 0 && books.size > 1) {
            val hasCrossPaused = "cross_book_due" in pausedBookIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(16.dp), useTonalFill = true)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onStartAllDueStudy() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    BasicText("跨词书混合复习", style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                    BasicText(
                        text = if (hasCrossPaused) "有未完成的混合轮次" else "聚合全部到期单词 · $dueCount 待复习",
                        style = TextStyle(color = t.muted, fontSize = 11.5.sp, fontFeatureSettings = "tnum")
                    )
                }
                BasicText(
                    text = if (hasCrossPaused) "继续 →" else "开练 →",
                    style = TextStyle(color = t.accent, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                )
            }
        }

        // Primary "开始背词" / "继续背词" card + Word List entry ABOVE the book shelf
        if (activeBook != null) {
            val hasPaused = activeBook.id in pausedBookIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(t.accent)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onStartBookStudy(activeBook.id) }
                    .padding(horizontal = 18.dp, vertical = 15.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(activeBook.title, style = TextStyle(color = t.onAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                    BasicText(
                        text = if (hasPaused) "有未完成的本轮进度" else "${activeBook.dueCount} 待复习 · 共 ${activeBook.totalCount} 词",
                        style = TextStyle(color = t.onAccent.copy(alpha = 0.85f), fontSize = 12.5.sp, fontFeatureSettings = "tnum")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(t.onAccent.copy(alpha = 0.18f))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpenWordList(activeBook.id) }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        BasicText("词表", style = TextStyle(color = t.onAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                    }
                    BasicText(
                        text = if (hasPaused) "继续 →" else "开始 →",
                        style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        // Compact book search & sort bar
        if (books.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .vocabSurface(shape = RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    BasicTextField(
                        value = searchBookQuery,
                        onValueChange = { searchBookQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = t.ink, fontSize = 12.5.sp),
                        cursorBrush = SolidColor(t.accent),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (searchBookQuery.isEmpty()) BasicText("筛选词书", style = TextStyle(color = t.muted, fontSize = 12.5.sp))
                            inner()
                        }
                    )
                }
                Box(
                    modifier = Modifier
                        .vocabSurface(shape = RoundedCornerShape(12.dp), useTonalFill = true)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { sortMode = (sortMode + 1) % 3 }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    BasicText(
                        text = when (sortMode) { 1 -> "按进度"; 2 -> "按词数"; else -> "默认序" },
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        if (displayBooks.isNotEmpty()) {
            BookShelfCarousel(
                books = displayBooks,
                activeBookId = activeBook?.id,
                onSelectBook = onSelectBook,
                onDeleteBook = onDeleteBook,
                onRenameBook = onRenameBook
            )
        }

        Spacer(Modifier.height(86.dp))
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    val t = LocalVocabTokens.current
    Column(modifier = modifier.vocabSurface().padding(15.dp)) {
        BasicText(text = label, style = TextStyle(color = t.muted, fontSize = 12.sp))
        Spacer(Modifier.height(3.dp))
        BasicText(
            text = value,
            style = TextStyle(color = t.ink, fontSize = 23.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun QuickChipTile(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = LocalVocabTokens.current
    Row(
        modifier = modifier
            .vocabSurface(shape = RoundedCornerShape(16.dp), useTonalFill = true)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(title, style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold))
        BasicText(subtitle, style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun LabModePill(title: String, tag: String, onClick: () -> Unit) {
    val t = LocalVocabTokens.current
    Row(
        modifier = Modifier
            .vocabSurface(shape = RoundedCornerShape(999.dp), useTonalFill = true)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }
            .padding(horizontal = 13.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(title, maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
        BasicText(tag, maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
    }
}
