package com.xiaoxin.cike.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.model.WordBookSummary
import com.xiaoxin.cike.ui.components.BookShelfCarousel
import com.xiaoxin.cike.ui.components.PaceSparklineCard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.vocabSurface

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
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onImportBook() }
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

        // Physical book-cover shelf: swipe or tap ONLY selects a book
        if (books.isNotEmpty()) {
            BookShelfCarousel(
                books = books,
                activeBookId = activeBook?.id,
                onSelectBook = onSelectBook,
                onDeleteBook = onDeleteBook,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // Explicit primary action button: user enters study mode ONLY after tapping "开始"
        if (activeBook != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(t.accent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onStartBookStudy(activeBook.id) }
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
