package com.xiaoxin.cike.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.model.WordBookSummary
import com.xiaoxin.cike.ui.components.PaceSparklineCard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    books: List<WordBookSummary>,
    activeBookId: String?,
    dueCount: Int,
    masteredCount: Int,
    todayReviews: Int,
    last7DaysPace: List<Float>,
    dailyGoal: Int,
    onSelectBook: (String) -> Unit,
    onStartBookStudy: (String) -> Unit,
    onDeleteBook: (String) -> Unit,
    onImportBook: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val activeBook = books.firstOrNull { it.id == activeBookId } ?: books.firstOrNull()
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingDeleteId) {
        if (pendingDeleteId != null) {
            delay(3000L)
            pendingDeleteId = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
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
            Box(
                modifier = Modifier
                    .vocabSurface(shape = RoundedCornerShape(999.dp), useTonalFill = true)
                    .clickable { onImportBook() }
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                BasicText(
                    text = "+ 导入词书",
                    style = TextStyle(color = t.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                )
            }
        }

        PaceSparklineCard(
            title = "近 7 日复习",
            primaryMetric = "$todayReviews / $dailyGoal",
            subtitle = "待复习 $dueCount",
            points = if (last7DaysPace.any { it > 0f }) last7DaysPace else List(7) { 0f }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricTile("待复习", "$dueCount", Modifier.weight(1f))
            MetricTile("已掌握", "$masteredCount", Modifier.weight(1f))
        }

        if (activeBook != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(t.accent)
                    .clickable { onStartBookStudy(activeBook.id) }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    BasicText(
                        text = activeBook.title,
                        style = TextStyle(color = t.onAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    )
                    BasicText(
                        text = "${activeBook.dueCount} 待复习 · 共 ${activeBook.totalCount} 词",
                        style = TextStyle(color = t.onAccent.copy(alpha = 0.85f), fontSize = 12.5.sp, fontFeatureSettings = "tnum")
                    )
                }
                BasicText(
                    text = "开始 →",
                    style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                )
            }
        }

        if (books.isNotEmpty()) {
            BasicText(
                text = "词书",
                style = TextStyle(color = t.muted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(top = 4.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                books.forEach { book ->
                    val selected = book.id == activeBook?.id
                    val armed = pendingDeleteId == book.id
                    val ratio = if (book.totalCount > 0) book.masteredCount.toFloat() / book.totalCount else 0f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .vocabSurface(useTonalFill = selected)
                            .border(
                                width = if (selected) 1.25.dp else 0.dp,
                                color = if (selected) t.accent.copy(alpha = 0.7f) else Color.Transparent,
                                shape = RoundedCornerShape(t.cardRadius)
                            )
                            .clickable {
                                onSelectBook(book.id)
                                onStartBookStudy(book.id)
                            }
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = book.title,
                                style = TextStyle(color = t.ink, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BasicText(
                                    text = "${book.masteredCount} / ${book.totalCount}",
                                    style = TextStyle(color = t.muted, fontSize = 12.5.sp, fontFeatureSettings = "tnum")
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (armed) t.again.copy(alpha = 0.18f) else t.surfaceTonal)
                                        .clickable {
                                            if (armed) {
                                                pendingDeleteId = null
                                                onDeleteBook(book.id)
                                            } else {
                                                pendingDeleteId = book.id
                                            }
                                        }
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                ) {
                                    BasicText(
                                        text = if (armed) "删除" else "×",
                                        style = TextStyle(
                                            color = if (armed) t.again else t.muted,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(t.border)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(t.accent)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(86.dp))
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    val t = LocalVocabTokens.current
    Column(
        modifier = modifier
            .vocabSurface()
            .padding(16.dp)
    ) {
        BasicText(text = label, style = TextStyle(color = t.muted, fontSize = 12.5.sp))
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = value,
            style = TextStyle(color = t.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
        )
    }
}
