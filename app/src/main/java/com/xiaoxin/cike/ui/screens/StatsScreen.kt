package com.xiaoxin.cike.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.local.SessionRecordEntity
import com.xiaoxin.cike.domain.study.ConfusionDisplayItem
import com.xiaoxin.cike.domain.study.ExamCrunchReport
import com.xiaoxin.cike.ui.components.HeatmapCard
import com.xiaoxin.cike.ui.components.PaceSparklineCard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.exp

private val StatsEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private fun formatDuration(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    val m = s / 60
    val r = s % 60
    return if (m > 0) String.format(Locale.US, "%d分%02d秒", m, r) else "${r}秒"
}

@Composable
fun StatsScreen(
    todayReviews: Int,
    todayFocusSec: Int,
    dailyGoal: Int,
    streakDays: Int,
    dueCount: Int,
    masteredCount: Int,
    last7DaysPace: List<Float>,
    dailyCounts70: List<Int>,
    sessionRecords: List<SessionRecordEntity>,
    confusionPairs: List<ConfusionDisplayItem> = emptyList(),
    fastCount: Int = 0,
    hesitantCount: Int = 0,
    stubbornCount: Int = 0,
    examReport: ExamCrunchReport? = null,
    charErrorCounts: Map<String, Int> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(520, easing = StatsEase))
    }

    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .edgeFadeVertical(topFraction = 0.025f, bottomFraction = 0.11f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BasicText(
            text = "学情",
            style = TextStyle(color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.graphicsLayer {
                alpha = entrance.value
                translationY = (1f - entrance.value) * 12f
            }
        )

        // Compact 2x2 KPI bento grid
        Column(
            modifier = Modifier.graphicsLayer {
                val p = ((entrance.value - 0.06f) / 0.94f).coerceIn(0f, 1f)
                alpha = p
                translationY = (1f - p) * 18f
            },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatsMetricTile("今日复习", "$todayReviews / $dailyGoal", t.accent, Modifier.weight(1f))
                StatsMetricTile("今日专注", formatDuration(todayFocusSec), t.ink, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatsMetricTile("连续打卡", "$streakDays 天", t.ink, Modifier.weight(1f))
                StatsMetricTile("已掌握 / 待复习", "$masteredCount / $dueCount", t.good, Modifier.weight(1f))
            }
        }

        // Exam Crunch Forecast card (when exam date is set)
        if (examReport != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(22.dp), useTonalFill = true)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    BasicText("考前遗忘预警 · 剩 ${examReport.daysRemaining} 天", style = TextStyle(color = t.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold))
                    BasicText(
                        text = "高危遗忘 ${examReport.highRiskCount} 词 · 预计留存 ${examReport.avgProjectedRetentionPct}%",
                        style = TextStyle(color = t.muted, fontSize = 12.sp, fontFeatureSettings = "tnum")
                    )
                }
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (examReport.highRiskCount > 0) t.again.copy(alpha = 0.14f) else t.good.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    BasicText(
                        text = if (examReport.highRiskCount > 0) "优先冲刺" else "状态稳健",
                        style = TextStyle(color = if (examReport.highRiskCount > 0) t.again else t.good, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        // Memory Curve (Ebbinghaus vs FSRS scheduled retention)
        MemoryCurveCard(masteredCount = masteredCount, dueCount = dueCount)

        // Response Time Tiers Card (反射词 / 犹豫词 / 顽固词)
        ResponseTierCard(fastCount = fastCount, hesitantCount = hesitantCount, stubbornCount = stubbornCount)

        // 7-day pace sparkline
        PaceSparklineCard(
            title = "近 7 日复习",
            primaryMetric = "$todayReviews / $dailyGoal",
            subtitle = "待复习 $dueCount",
            points = if (last7DaysPace.any { it > 0f }) last7DaysPace else List(7) { 0f }
        )

        // 70-day study heatmap
        HeatmapCard(dailyCounts70 = dailyCounts70, streakDays = streakDays)

        // Confusion Spectrum Card (易混词谱)
        Column(
            modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BasicText("易混词谱", style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold))
            if (confusionPairs.isEmpty()) {
                BasicText("答错配对与形近词会自动聚类在这里", style = TextStyle(color = t.muted, fontSize = 12.5.sp))
            } else {
                confusionPairs.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(t.surfaceTonal)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText("${pair.wordA}  ↔  ${pair.wordB}", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                            BasicText("${pair.meaningA}  ·  ${pair.meaningB}", maxLines = 1, style = TextStyle(color = t.muted, fontSize = 11.sp))
                        }
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(999.dp))
                                .background(if (pair.wrongPicks > 0) t.again.copy(alpha = 0.14f) else t.accentTonal)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            BasicText(
                                text = if (pair.wrongPicks > 0) "误混 ${pair.wrongPicks} 次" else "形近",
                                style = TextStyle(color = if (pair.wrongPicks > 0) t.again else t.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }

        // Spelling Keystroke Error Heatmap (QWERTY)
        KeyErrorHeatmapCard(charErrorCounts = charErrorCounts)

        // Recent session history records
        Column(
            modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BasicText("最近学习记录", style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold))
            if (sessionRecords.isEmpty()) {
                BasicText("完成一轮学习后，这里会记录用时与正确率", style = TextStyle(color = t.muted, fontSize = 12.5.sp))
            } else {
                sessionRecords.take(10).forEach { rec ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(t.surfaceTonal)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(rec.bookTitle, style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold))
                            BasicText(
                                text = "${fmt.format(Date(rec.finishedAtMs))} · ${rec.wordCount} 词 · ${formatDuration(rec.durationSec)}",
                                style = TextStyle(color = t.muted, fontSize = 11.sp, fontFeatureSettings = "tnum")
                            )
                        }
                        BasicText(
                            text = "${rec.accuracyPct}%",
                            style = TextStyle(
                                color = if (rec.accuracyPct >= 80) t.good else t.accent,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(86.dp))
    }
}

@Composable
private fun ResponseTierCard(fastCount: Int, hesitantCount: Int, stubbornCount: Int) {
    val t = LocalVocabTokens.current
    val total = (fastCount + hesitantCount + stubbornCount).coerceAtLeast(1)
    Column(
        modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BasicText("反应速度分档", style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold))
        Row(
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp)).background(t.surfaceTonal)
        ) {
            if (fastCount > 0) Box(Modifier.weight(fastCount.toFloat() / total).fillMaxHeight().background(t.good))
            if (hesitantCount > 0) Box(Modifier.weight(hesitantCount.toFloat() / total).fillMaxHeight().background(t.hard))
            if (stubbornCount > 0) Box(Modifier.weight(stubbornCount.toFloat() / total).fillMaxHeight().background(t.again))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText("反射词 $fastCount", style = TextStyle(color = t.good, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
            BasicText("犹豫词 $hesitantCount", style = TextStyle(color = t.hard, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
            BasicText("顽固词 $stubbornCount", style = TextStyle(color = t.again, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
        }
    }
}

@Composable
private fun KeyErrorHeatmapCard(charErrorCounts: Map<String, Int>) {
    val t = LocalVocabTokens.current
    val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
    val maxErr = (charErrorCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)

    Column(
        modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BasicText("拼写易错键位", style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold))
            BasicText(
                text = if (charErrorCounts.isEmpty()) "暂无错键" else "累计 ${charErrorCounts.values.sum()} 次",
                style = TextStyle(color = t.muted, fontSize = 11.5.sp, fontFeatureSettings = "tnum")
            )
        }
        rows.forEach { rowStr ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                rowStr.forEach { ch ->
                    val cnt = charErrorCounts[ch.toString()] ?: 0
                    val ratio = cnt.toFloat() / maxErr
                    val bg = if (cnt == 0) t.surfaceTonal else t.again.copy(alpha = (0.18f + 0.68f * ratio).coerceIn(0.18f, 0.86f))
                    Box(
                        modifier = Modifier.size(width = 27.dp, height = 30.dp).clip(RoundedCornerShape(7.dp)).background(bg),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = ch.uppercase(),
                            style = TextStyle(
                                color = if (ratio > 0.55f && cnt > 0) Color.White else t.ink,
                                fontSize = 11.sp,
                                fontWeight = if (cnt > 0) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsMetricTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    val t = LocalVocabTokens.current
    Column(modifier = modifier.vocabSurface(shape = RoundedCornerShape(18.dp)).padding(14.dp)) {
        BasicText(text = label, style = TextStyle(color = t.muted, fontSize = 12.sp))
        Spacer(Modifier.height(4.dp))
        BasicText(text = value, style = TextStyle(color = valueColor, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun MemoryCurveCard(masteredCount: Int, dueCount: Int) {
    val t = LocalVocabTokens.current
    val drawProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drawProgress.animateTo(1f, tween(900, easing = StatsEase)) }

    val total = (masteredCount + dueCount).coerceAtLeast(1)
    val retentionRatio = (0.72f + 0.24f * (masteredCount.toFloat() / total)).coerceIn(0.72f, 0.96f)
    val retentionPct = (retentionRatio * 100).toInt()

    Column(
        modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                BasicText("记忆曲线", style = TextStyle(color = t.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                BasicText("未复习遗忘 vs FSRS 复习保持", style = TextStyle(color = t.muted, fontSize = 11.5.sp))
            }
            Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(t.accentTonal).padding(horizontal = 10.dp, vertical = 4.dp)) {
                BasicText("预计留存 $retentionPct%", style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
            }
        }

        Canvas(modifier = Modifier.fillMaxWidth().height(148.dp)) {
            val w = size.width; val h = size.height; val padTop = 10f; val padBottom = 10f; val usableH = h - padTop - padBottom
            for (level in listOf(0.25f, 0.5f, 0.75f, 1.0f)) {
                val y = padTop + usableH * (1f - level)
                drawLine(t.border, Offset(0f, y), Offset(w, y), strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }
            val steps = 48
            val forgetPts = ArrayList<Offset>(steps + 1)
            val fsrsPts = ArrayList<Offset>(steps + 1)
            for (i in 0..steps) {
                val u = i.toFloat() / steps
                val days = u * 30f
                val rf = (0.16 + 0.84 * exp(-days / 5.2)).toFloat().coerceIn(0.16f, 1.0f)
                val gentleDecay = 0.72 + 0.26 * exp(-days / 26.0)
                val softWave = 0.03 * kotlin.math.sin(days * 0.36) * exp(-days / 18.0)
                val r = ((gentleDecay + softWave) * (0.93 + 0.07 * retentionRatio)).toFloat().coerceIn(0.68f, 0.98f)
                val x = u * w
                forgetPts.add(Offset(x, padTop + usableH * (1f - rf)))
                fsrsPts.add(Offset(x, padTop + usableH * (1f - r)))
            }
            fun buildSmoothPath(pts: List<Offset>): Path = Path().apply {
                if (pts.isEmpty()) return@apply
                moveTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.lastIndex) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }
            val forgetPath = buildSmoothPath(forgetPts)
            val fsrsPath = buildSmoothPath(fsrsPts)
            val fsrsFill = Path().apply {
                addPath(fsrsPath)
                lineTo(w, h - padBottom)
                lineTo(0f, h - padBottom)
                close()
            }
            val p = drawProgress.value
            drawPath(fsrsFill, Brush.verticalGradient(listOf(t.accent.copy(alpha = 0.22f * p), Color.Transparent), padTop, h))
            val fm = PathMeasure(); fm.setPath(forgetPath, false); val fs = Path(); fm.getSegment(0f, fm.length * p, fs, true)
            drawPath(fs, t.muted.copy(alpha = 0.55f), style = Stroke(3f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
            val rm = PathMeasure(); rm.setPath(fsrsPath, false); val rs = Path(); rm.getSegment(0f, rm.length * p, rs, true)
            drawPath(rs, t.accent, style = Stroke(4.5f, cap = StrokeCap.Round))
            listOf(1f, 4f, 10f, 20f).forEach { d ->
                val u = d / 30f
                if (p >= u) {
                    val pos = rm.getPosition(rm.length * u)
                    drawCircle(Color.White, 6.5f, Offset(u * w, pos.y))
                    drawCircle(t.accent, 4.2f, Offset(u * w, pos.y))
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("D1", "D4", "D10", "D20", "D30").forEach { d -> BasicText(d, style = TextStyle(color = t.muted, fontSize = 11.sp, fontFeatureSettings = "tnum")) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(t.accent))
                BasicText("词刻 FSRS 保持", style = TextStyle(color = t.inkSecondary, fontSize = 11.5.sp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(t.muted.copy(alpha = 0.55f)))
                BasicText("未复习自然遗忘", style = TextStyle(color = t.muted, fontSize = 11.5.sp))
            }
        }
    }
}
