package com.xiaoxin.cike.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

@Composable
fun HomeScreen(
    books: List<WordBookSummary>,
    dueCount: Int,
    masteredCount: Int,
    streakDays: Int,
    onStartStudy: () -> Unit,
    onImportXxt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    var filterIndex by remember { mutableIntStateOf(1) }
    val filters = listOf("全部", "待复习", "新词")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + FlClash-style Offline Ready status pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                BasicText(
                    text = "词刻",
                    style = TextStyle(color = t.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(t.accentTonal)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    BasicText(
                        text = "● 纯本地离线就绪",
                        style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .vocabSurface(shape = RoundedCornerShape(14.dp))
                    .clickable { onImportXxt() }
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                BasicText(
                    text = "导入 .xxt",
                    style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                )
            }
        }

        // Segmented capsule filter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(999.dp), useTonalFill = true)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            filters.forEachIndexed { idx, label ->
                val selected = idx == filterIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) t.surface else Color.Transparent)
                        .clickable { filterIndex = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = label,
                        style = TextStyle(
                            color = if (selected) t.accent else t.muted,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    )
                }
            }
        }

        // Smooth area sparkline card
        PaceSparklineCard(
            title = "每日复习速率",
            primaryMetric = "84 词/时",
            subtitle = "连续 $streakDays 天",
            points = listOf(18f, 36f, 29f, 52f, 44f, 76f, 68f, 84f)
        )

        // 2x2 Bento Metric Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricTile("待复习", "$dueCount 词", Modifier.weight(1f))
            MetricTile("已掌握", "$masteredCount 词", Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricTile("留存率", "91%", Modifier.weight(1f))
            MetricTile("当前词书", books.firstOrNull()?.title ?: "未导入", Modifier.weight(1f))
        }

        // Start CTA (FlClash rounded-rectangle accent action)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(t.accent)
                .clickable { onStartStudy() }
                .padding(vertical = 15.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicText(
                text = "开始复习 →",
                style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            )
        }

        Spacer(Modifier.height(78.dp))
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
        BasicText(
            text = label,
            style = TextStyle(color = t.muted, fontSize = 12.5.sp)
        )
        Spacer(Modifier.height(6.dp))
        BasicText(
            text = value,
            style = TextStyle(
                color = t.ink,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            )
        )
    }
}
