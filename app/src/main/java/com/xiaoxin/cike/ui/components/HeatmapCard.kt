package com.xiaoxin.cike.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.vocabSurface

@Composable
fun HeatmapCard(
    dailyCounts70: List<Int>,
    streakDays: Int,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val padded = if (dailyCounts70.size >= 70) dailyCounts70.takeLast(70) else List(70 - dailyCounts70.size) { 0 } + dailyCounts70
    val maxVal = (padded.maxOrNull() ?: 1).coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .vocabSurface(shape = RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText("近 10 周打卡", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(t.accentTonal)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                BasicText(
                    text = "连续 $streakDays 天",
                    style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                )
            }
        }

        // 10 columns x 7 rows heatmap
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (week in 0 until 10) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (day in 0 until 7) {
                        val c = padded[week * 7 + day]
                        val level = when {
                            c <= 0 -> 0f
                            c < maxVal * 0.35f -> 0.30f
                            c < maxVal * 0.70f -> 0.62f
                            else -> 1f
                        }
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(RoundedCornerShape(3.5.dp))
                                .background(if (level == 0f) t.surfaceTonal else t.accent.copy(alpha = 0.28f + 0.72f * level))
                        )
                    }
                }
            }
        }
    }
}
