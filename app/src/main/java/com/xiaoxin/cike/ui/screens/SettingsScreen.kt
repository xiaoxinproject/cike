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
import androidx.compose.foundation.layout.size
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
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.ui.theme.AppMaterialStyle
import com.xiaoxin.cike.ui.theme.AppThemePalette
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.ThemeMode
import com.xiaoxin.cike.ui.theme.vocabSurface

@Composable
fun SettingsScreen(
    palette: AppThemePalette,
    material: AppMaterialStyle,
    mode: ThemeMode,
    dailyGoal: Int,
    autoSpeak: Boolean,
    onPaletteChange: (AppThemePalette) -> Unit,
    onMaterialChange: (AppMaterialStyle) -> Unit,
    onModeChange: (ThemeMode) -> Unit,
    onDailyGoalChange: (Int) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onImportBook: () -> Unit,
    onResetProgress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    var armedReset by remember { mutableStateOf(false) }
    LaunchedEffect(armedReset) {
        if (armedReset) {
            delay(3000L)
            armedReset = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BasicText(
            text = "设置",
            style = TextStyle(color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        )

        // Appearance Mode
        SectionHeader("外观")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(999.dp), useTonalFill = true)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ThemeMode.entries.forEach { m ->
                val selected = m == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) t.surface else Color.Transparent)
                        .clickable { onModeChange(m) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = m.displayName,
                        style = TextStyle(
                            color = if (selected) t.accent else t.muted,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    )
                }
            }
        }

        // 6 Theme Palettes (syncs launcher icon)
        SectionHeader("主题")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppThemePalette.entries.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { p ->
                        val selected = p == palette
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .vocabSurface(shape = RoundedCornerShape(16.dp), useTonalFill = selected)
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) t.accent else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onPaletteChange(p) }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (t.isDark) p.primaryDark else p.primaryLight)
                            )
                            BasicText(
                                text = p.displayName,
                                style = TextStyle(
                                    color = t.ink,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            }
        }

        // 3 Global Surface Materials
        SectionHeader("材质")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppMaterialStyle.entries.forEach { style ->
                val selected = style == material
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .vocabSurface(shape = RoundedCornerShape(16.dp), useTonalFill = selected)
                        .border(
                            width = if (selected) 1.5.dp else 0.dp,
                            color = if (selected) t.accent else Color.Transparent,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onMaterialChange(style) }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = style.displayName,
                        style = TextStyle(
                            color = if (selected) t.accent else t.ink,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    )
                }
            }
        }

        // Learning Preferences
        SectionHeader("学习")
        Column(modifier = Modifier.fillMaxWidth().vocabSurface()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText("每日目标", style = TextStyle(color = t.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Medium))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(20, 40, 60, 100).forEach { goal ->
                        val active = goal == dailyGoal
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) t.accent else t.surfaceTonal)
                                .clickable { onDailyGoalChange(goal) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            BasicText(
                                text = "$goal",
                                style = TextStyle(
                                    color = if (active) t.onAccent else t.inkSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(t.border))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAutoSpeakChange(!autoSpeak) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText("切词自动发音", style = TextStyle(color = t.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Medium))
                BasicText(
                    text = if (autoSpeak) "开" else "关",
                    style = TextStyle(color = if (autoSpeak) t.accent else t.muted, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                )
            }
        }

        // Data Actions (clean labels, zero format jargon)
        SectionHeader("词库与数据")
        Column(modifier = Modifier.fillMaxWidth().vocabSurface()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onImportBook() }
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BasicText("导入词书", style = TextStyle(color = t.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Medium))
                BasicText("→", style = TextStyle(color = t.muted, fontSize = 14.5.sp))
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(t.border))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (armedReset) {
                            armedReset = false
                            onResetProgress()
                        } else {
                            armedReset = true
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BasicText(
                    text = if (armedReset) "再次点击确认重置" else "重置复习进度",
                    style = TextStyle(color = t.again, fontSize = 14.5.sp, fontWeight = if (armedReset) FontWeight.Bold else FontWeight.Medium)
                )
                BasicText("→", style = TextStyle(color = t.muted, fontSize = 14.5.sp))
            }
        }

        Spacer(Modifier.height(86.dp))
    }
}

@Composable
private fun SectionHeader(text: String) {
    val t = LocalVocabTokens.current
    var armedReset by remember { mutableStateOf(false) }
    LaunchedEffect(armedReset) {
        if (armedReset) {
            delay(3000L)
            armedReset = false
        }
    }
    BasicText(
        text = text,
        style = TextStyle(color = t.muted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    )
}
