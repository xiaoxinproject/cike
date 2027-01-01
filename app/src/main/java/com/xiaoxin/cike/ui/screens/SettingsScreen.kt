package com.xiaoxin.cike.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.ui.theme.AppMaterialStyle
import com.xiaoxin.cike.ui.theme.AppThemePalette
import com.xiaoxin.cike.ui.theme.ThemeMode
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val SettingsEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private fun previewAccentFor(palette: AppThemePalette, isDark: Boolean): Color = when (palette) {
    AppThemePalette.EMERALD -> if (isDark) Color(0xFF2DD4BF) else Color(0xFF0F766E)
    AppThemePalette.COBALT -> if (isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8)
    AppThemePalette.MONOCHROME -> if (isDark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    AppThemePalette.AMBER -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    AppThemePalette.VIOLET -> if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
    AppThemePalette.ROSE -> if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
}

@Composable
fun SettingsScreen(
    palette: AppThemePalette,
    material: AppMaterialStyle,
    mode: ThemeMode,
    dailyGoal: Int,
    roundSize: Int,
    fontScale: Float,
    hapticsEnabled: Boolean,
    soundEnabled: Boolean,
    autoSpeak: Boolean,
    accentUs: Boolean,
    speechRate: Float,
    reminderEnabled: Boolean,
    reminderHour: Int,
    examDateEpochMs: Long,
    onPaletteChange: (AppThemePalette) -> Unit,
    onMaterialChange: (AppMaterialStyle) -> Unit,
    onModeChange: (ThemeMode) -> Unit,
    onDailyGoalChange: (Int) -> Unit,
    onRoundSizeChange: (Int) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onAccentChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onReminderToggle: (Boolean) -> Unit,
    onReminderHourChange: (Int) -> Unit,
    onExamDaysChange: (Int) -> Unit,
    appVersion: String = "1.6.2",
    aiSummary: String = "未启用",
    checkingUpdate: Boolean = false,
    onOpenAiSettings: () -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onBackupData: () -> Unit,
    onRestoreBackup: () -> Unit,
    onResetProgress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    var resetArmed by remember { mutableStateOf(false) }

    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(480, easing = SettingsEase))
    }

    LaunchedEffect(resetArmed) {
        if (resetArmed) {
            delay(3000L)
            resetArmed = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .edgeFadeVertical(topFraction = 0.025f, bottomFraction = 0.11f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BasicText(
            text = "设置",
            style = TextStyle(color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.graphicsLayer {
                alpha = entrance.value
                translationY = (1f - entrance.value) * 14f
            }
        )

        // Appearance Panel: 3x2 miniature Cike word-card theme grid + sliding-bubble Mode & Material
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = ((entrance.value - 0.08f) / 0.92f).coerceIn(0f, 1f)
                    alpha = p
                    translationY = (1f - p) * 20f
                }
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BasicText(
                text = "主题色",
                style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            )

            // 3x2 grid of miniature vocabulary-card theme previews matching Cike's real palettes
            val rows = AppThemePalette.entries.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        rowItems.forEach { item ->
                            MiniThemePreviewCard(
                                palette = item,
                                selected = item == palette,
                                isDarkPreview = t.isDark,
                                onClick = { onPaletteChange(item) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            BasicText(
                text = "外观",
                style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            )
            SlidingSegmentBar(
                labels = listOf("浅色", "深色", "跟随系统"),
                selectedIndex = when (mode) {
                    ThemeMode.LIGHT -> 0
                    ThemeMode.DARK -> 1
                    ThemeMode.SYSTEM -> 2
                },
                onSelect = { idx ->
                    onModeChange(
                        when (idx) {
                            0 -> ThemeMode.LIGHT
                            1 -> ThemeMode.DARK
                            else -> ThemeMode.SYSTEM
                        }
                    )
                }
            )

            BasicText(
                text = "材质",
                style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            )
            SlidingSegmentBar(
                labels = listOf("柔和色块", "液态毛玻璃", "极简线框"),
                selectedIndex = when (material) {
                    AppMaterialStyle.TONAL -> 0
                    AppMaterialStyle.GLASS -> 1
                    AppMaterialStyle.HAIRLINE -> 2
                },
                onSelect = { idx ->
                    onMaterialChange(
                        when (idx) {
                            0 -> AppMaterialStyle.TONAL
                            1 -> AppMaterialStyle.GLASS
                            else -> AppMaterialStyle.HAIRLINE
                        }
                    )
                }
            )
        }

        // Learning preferences panel: dotted tick slider for dailyGoal + animated autoSpeak switch
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = ((entrance.value - 0.16f) / 0.84f).coerceIn(0f, 1f)
                    alpha = p
                    translationY = (1f - p) * 20f
                }
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "每日目标",
                    style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                )
                BasicText(
                    text = "$dailyGoal 词",
                    style = TextStyle(color = t.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                )
            }

            DottedTickSlider(
                value = dailyGoal,
                min = 10,
                max = 100,
                step = 10,
                onValueChange = onDailyGoalChange
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText("单词字号", style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                BasicText(
                    text = "${(fontScale * 100).roundToInt()}%",
                    style = TextStyle(color = t.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                )
            }
            DottedTickSlider(
                value = (fontScale * 100).roundToInt().coerceIn(85, 125),
                min = 85,
                max = 125,
                step = 5,
                onValueChange = { onFontScaleChange(it / 100f) }
            )

            Box(modifier = Modifier.fillMaxWidth().height(0.8.dp).background(t.border))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onHapticsChange(!hapticsEnabled) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText("触感反馈", style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                AnimatedPillToggle(checked = hapticsEnabled)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSoundChange(!soundEnabled) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText("答题音效", style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                AnimatedPillToggle(checked = soundEnabled)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onAutoSpeakChange(!autoSpeak) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "切词自动发音",
                    style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                )
                AnimatedPillToggle(checked = autoSpeak)
            }

            BasicText("每轮词量", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold))
            SlidingSegmentBar(
                labels = listOf("10", "15", "20", "30"),
                selectedIndex = listOf(10, 15, 20, 30).indexOf(roundSize).coerceAtLeast(2),
                onSelect = { onRoundSizeChange(listOf(10, 15, 20, 30)[it]) }
            )

            BasicText("发音口音", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold))
            SlidingSegmentBar(
                labels = listOf("美音 US", "英音 UK"),
                selectedIndex = if (accentUs) 0 else 1,
                onSelect = { onAccentChange(it == 0) }
            )

            BasicText("朗读语速", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold))
            SlidingSegmentBar(
                labels = listOf("0.75×", "1.0×", "1.25×"),
                selectedIndex = when {
                    speechRate < 0.9f -> 0
                    speechRate > 1.1f -> 2
                    else -> 1
                },
                onSelect = { onSpeechRateChange(listOf(0.75f, 1.0f, 1.25f)[it]) }
            )

            Box(modifier = Modifier.fillMaxWidth().height(0.8.dp).background(t.border))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onReminderToggle(!reminderEnabled) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText("每日复习提醒", style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                AnimatedPillToggle(checked = reminderEnabled)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val daysLeft = if (examDateEpochMs > System.currentTimeMillis()) {
                    ((examDateEpochMs - System.currentTimeMillis()) / 86_400_000L).toInt().coerceAtLeast(1)
                } else 0
                BasicText("考前目标", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold))
                BasicText(
                    text = if (daysLeft > 0) "剩 $daysLeft 天" else "未设置",
                    style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "关闭", 14 to "14天", 30 to "30天", 60 to "60天", 90 to "90天").forEach { (d, label) ->
                    val currentDays = if (examDateEpochMs > System.currentTimeMillis()) {
                        ((examDateEpochMs - System.currentTimeMillis()) / 86_400_000L).toInt()
                    } else -1
                    val sel = (d == 0 && examDateEpochMs <= 0L) || (d > 0 && currentDays in (d - 2)..(d + 2))
                    Box(
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) t.accent else t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onExamDaysChange(d) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(label, maxLines = 1, softWrap = false, style = TextStyle(color = if (sel) t.onAccent else t.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().height(0.8.dp).background(t.border))

            if (reminderEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText("提醒时间", style = TextStyle(color = t.muted, fontSize = 13.sp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(8, 12, 20, 22).forEach { h ->
                            val sel = reminderHour == h
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (sel) t.accent else t.surfaceTonal)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onReminderHourChange(h) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                BasicText("${h}:00", style = TextStyle(color = if (sel) t.onAccent else t.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
            }
        }

        // AI model config & app update entry panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = ((entrance.value - 0.20f) / 0.80f).coerceIn(0f, 1f)
                    alpha = p
                    translationY = (1f - p) * 20f
                }
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.surfaceTonal)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpenAiSettings() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText("AI 模型配置", style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                    BasicText("多提供商、自动拉取模型与计价", style = TextStyle(color = t.muted, fontSize = 11.5.sp))
                }
                BasicText("$aiSummary →", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.surfaceTonal)
                    .clickable(enabled = !checkingUpdate, interactionSource = remember { MutableInteractionSource() }, indication = null) { onCheckUpdate() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText("检测更新", style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                    BasicText("从 GitHub 官方源与镜像站检查", style = TextStyle(color = t.muted, fontSize = 11.5.sp))
                }
                BasicText(
                    text = if (checkingUpdate) "检查中…" else "v$appVersion →",
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                )
            }
        }

        // Data actions panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = ((entrance.value - 0.24f) / 0.76f).coerceIn(0f, 1f)
                    alpha = p
                    translationY = (1f - p) * 20f
                }
                .vocabSurface(shape = RoundedCornerShape(24.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(t.surfaceTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onBackupData() }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("导出备份", style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
                }
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(t.surfaceTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onRestoreBackup() }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("恢复备份", style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.again.copy(alpha = if (resetArmed) 0.20f else 0.10f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (resetArmed) {
                            resetArmed = false
                            onResetProgress()
                        } else {
                            resetArmed = true
                        }
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText(
                    text = if (resetArmed) "再次点击确认重置" else "重置复习进度",
                    style = TextStyle(color = t.again, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                )
            }
        }

        Spacer(Modifier.height(86.dp))
    }
}

@Composable
private fun MiniThemePreviewCard(
    palette: AppThemePalette,
    selected: Boolean,
    isDarkPreview: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = previewAccentFor(palette, isDarkPreview)
    val cardBg = if (isDarkPreview) Color(0xFF151B1E) else Color(0xFFF3F6F6)
    val innerBg = if (isDarkPreview) Color(0xFF1F282C) else Color.White
    val textColor = if (isDarkPreview) Color(0xFFF1F5F9) else Color(0xFF1E293B)

    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "theme-check-scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else (if (isDarkPreview) Color.White.copy(alpha = 0.10f) else Color(0xFF0F172A).copy(alpha = 0.08f)),
        animationSpec = tween(220),
        label = "theme-card-border"
    )
    val cardLift by animateFloatAsState(
        targetValue = if (selected) -4f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "theme-card-lift"
    )

    Column(
        modifier = modifier
            .graphicsLayer { translationY = cardLift }
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(if (selected) 1.75.dp else 0.75.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 7.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Miniature Cike vocabulary card preview
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(innerBg)
                .border(0.5.dp, textColor.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
                .padding(vertical = 7.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(Modifier.width(34.dp).height(4.5.dp).clip(RoundedCornerShape(999.dp)).background(accent))
            Box(Modifier.width(22.dp).height(2.5.dp).clip(RoundedCornerShape(999.dp)).background(textColor.copy(alpha = 0.28f)))
            Row(modifier = Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(Modifier.weight(1f).height(5.5.dp).clip(RoundedCornerShape(3.dp)).background(textColor.copy(alpha = 0.16f)))
                Box(Modifier.weight(1f).height(5.5.dp).clip(RoundedCornerShape(3.dp)).background(accent.copy(alpha = 0.82f)))
            }
        }

        // Mini progress ribbon
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(textColor.copy(alpha = 0.10f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.58f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent)
            )
        }

        // Label + spring-pop checkmark badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = palette.displayName,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(color = textColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            )
            Box(
                modifier = Modifier
                    .size(15.dp)
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                        alpha = checkScale.coerceIn(0f, 1f)
                    }
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                BasicText(
                    text = "✓",
                    style = TextStyle(
                        color = if (isDarkPreview && palette == AppThemePalette.MONOCHROME) Color(0xFF18181B) else Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
            }
        }
    }
}

@Composable
private fun SlidingSegmentBar(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val t = LocalVocabTokens.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(t.surfaceTonal)
            .padding(3.5.dp)
    ) {
        val segWidth = maxWidth / labels.size
        val bubbleX by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
            label = "seg-bubble-x"
        )

        Box(
            modifier = Modifier
                .offset(x = bubbleX)
                .width(segWidth)
                .height(32.dp)
                .shadow(2.dp, RoundedCornerShape(12.dp), ambientColor = Color.Black.copy(alpha = 0.06f))
                .clip(RoundedCornerShape(12.dp))
                .background(t.surface)
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEachIndexed { idx, label ->
                val isSelected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = label,
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            color = if (isSelected) t.accent else t.muted,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun DottedTickSlider(
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    onValueChange: (Int) -> Unit
) {
    val t = LocalVocabTokens.current
    val density = LocalDensity.current

    fun snapFromFraction(fraction: Float): Int {
        val raw = min + fraction.coerceIn(0f, 1f) * (max - min)
        return ((raw / step).roundToInt() * step).coerceIn(min, max)
    }

    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val targetFraction = dragFraction ?: ((value - min).toFloat() / (max - min)).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        label = "slider-fraction"
    )
    val displayFraction = dragFraction ?: animatedFraction

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbDp = 20.dp
        val travelDp = (maxWidth - thumbDp).coerceAtLeast(1.dp)
        val thumbPx = with(density) { thumbDp.toPx() }
        val travelPx = with(density) { travelDp.toPx() }.coerceAtLeast(1f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(min, max, step, thumbPx, travelPx) {
                    detectTapGestures { offset ->
                        val frac = ((offset.x - thumbPx / 2f) / travelPx).coerceIn(0f, 1f)
                        dragFraction = null
                        onValueChange(snapFromFraction(frac))
                    }
                }
                .pointerInput(min, max, step, thumbPx, travelPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { start ->
                            val frac = ((start.x - thumbPx / 2f) / travelPx).coerceIn(0f, 1f)
                            dragFraction = frac
                            onValueChange(snapFromFraction(frac))
                        },
                        onDragEnd = { dragFraction = null },
                        onDragCancel = { dragFraction = null },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = ((change.position.x - thumbPx / 2f) / travelPx).coerceIn(0f, 1f)
                            dragFraction = frac
                            onValueChange(snapFromFraction(frac))
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
                val r = size.height / 2f
                val activeW = ((size.width - thumbPx) * displayFraction + thumbPx / 2f).coerceIn(0f, size.width)
                drawRoundRect(color = t.border, size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
                drawRoundRect(
                    color = t.accent,
                    size = androidx.compose.ui.geometry.Size(activeW, size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r)
                )
                val dotCount = 7
                for (i in 0 until dotCount) {
                    val x = thumbPx / 2f + (size.width - thumbPx) * (i.toFloat() / (dotCount - 1))
                    drawCircle(color = Color.White.copy(alpha = 0.65f), radius = 2.2f, center = Offset(x, size.height / 2f))
                }
            }

            Box(
                modifier = Modifier
                    .offset(x = travelDp * displayFraction)
                    .size(thumbDp)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(t.accent)
                    .border(2.dp, Color.White, CircleShape)
            )
        }
    }
}

@Composable
private fun AnimatedPillToggle(checked: Boolean) {
    val t = LocalVocabTokens.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) t.accent else t.border,
        animationSpec = tween(220),
        label = "toggle-track"
    )
    val knobX by animateDpAsState(
        targetValue = if (checked) 22.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "toggle-knob"
    )
    Box(
        modifier = Modifier
            .width(44.dp)
            .height(25.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobX)
                .size(19.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}
