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
fun AppearanceScreen(
    palette: AppThemePalette,
    material: AppMaterialStyle,
    mode: ThemeMode,
    onPaletteChange: (AppThemePalette) -> Unit,
    onMaterialChange: (AppMaterialStyle) -> Unit,
    onModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        BasicText(
            text = "主题与材质",
            style = TextStyle(color = t.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        )

        // Live preview mini-card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(useTonalFill = false)
                .padding(20.dp)
        ) {
            BasicText(
                text = "实时预览 · ${palette.displayName}",
                style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            )
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = "serendipity",
                style = TextStyle(color = t.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            )
            BasicText(
                text = "n. 缘分；意外发现珍奇事物的机缘",
                style = TextStyle(color = t.inkSecondary, fontSize = 14.sp)
            )
        }

        // Theme Mode
        SectionLabel("外观模式")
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

        // Color Palette
        SectionLabel("主题色")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppThemePalette.entries.forEach { p ->
                val selected = p == palette
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .vocabSurface(shape = RoundedCornerShape(16.dp), useTonalFill = selected)
                        .clickable { onPaletteChange(p) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (t.isDark) p.primaryDark else p.primaryLight)
                        )
                        BasicText(
                            text = p.displayName,
                            style = TextStyle(
                                color = t.ink,
                                fontSize = 14.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        )
                    }
                    if (selected) {
                        BasicText("已选", style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }

        // Surface Material
        SectionLabel("界面材质")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppMaterialStyle.entries.forEach { style ->
                val selected = style == material
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .vocabSurface(shape = RoundedCornerShape(16.dp), useTonalFill = selected)
                        .border(
                            width = if (selected) 1.5.dp else 0.dp,
                            color = if (selected) t.accent else Color.Transparent,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onMaterialChange(style) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        BasicText(
                            text = style.displayName,
                            style = TextStyle(color = t.ink, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(Modifier.height(2.dp))
                        BasicText(
                            text = style.subtitle,
                            style = TextStyle(color = t.muted, fontSize = 12.5.sp)
                        )
                    }
                    if (selected) {
                        BasicText("生效中", style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }

        Spacer(Modifier.height(84.dp))
    }
}

@Composable
private fun SectionLabel(text: String) {
    val t = LocalVocabTokens.current
    BasicText(
        text = text,
        style = TextStyle(color = t.muted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    )
}
