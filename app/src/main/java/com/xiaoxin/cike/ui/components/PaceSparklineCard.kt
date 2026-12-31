package com.xiaoxin.cike.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.vocabSurface

/**
 * FlClash-inspired smooth area sparkline chart card for daily review pace.
 */
@Composable
fun PaceSparklineCard(
    title: String,
    primaryMetric: String,
    subtitle: String,
    points: List<Float>,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .vocabSurface()
            .padding(18.dp)
    ) {
        BasicText(
            text = title,
            style = TextStyle(color = t.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        )
        Spacer(Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            if (points.size < 2) return@Canvas
            val maxV = points.maxOrNull()?.coerceAtLeast(1f) ?: 1f
            val minV = points.minOrNull() ?: 0f
            val span = (maxV - minV).coerceAtLeast(1f)
            val stepX = size.width / (points.size - 1)

            val coords = points.mapIndexed { idx, value ->
                val norm = (value - minV) / span
                Offset(
                    x = idx * stepX,
                    y = size.height * (0.86f - norm * 0.72f)
                )
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 0 until coords.lastIndex) {
                    val midX = (coords[i].x + coords[i + 1].x) / 2f
                    cubicTo(midX, coords[i].y, midX, coords[i + 1].y, coords[i + 1].x, coords[i + 1].y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(t.accent.copy(alpha = 0.28f), t.accent.copy(alpha = 0.01f))
                )
            )
            drawPath(
                path = linePath,
                color = t.accent,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(color = t.accent, radius = 4.dp.toPx(), center = coords.last())
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            BasicText(
                text = primaryMetric,
                style = TextStyle(
                    color = t.ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                )
            )
            BasicText(
                text = subtitle,
                style = TextStyle(color = t.muted, fontSize = 12.sp)
            )
        }
    }
}
