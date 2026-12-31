package com.xiaoxin.cike.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.VocabMotion
import com.xiaoxin.cike.ui.theme.vocabSurface

enum class AppTab(val label: String) {
    HOME("主页"),
    STATS("学情"),
    SETTINGS("设置")
}

/**
 * Floating bottom capsule navigation with a physics-driven sliding bubble indicator.
 */
@Composable
fun FloatingPillNav(
    activeTab: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val tabs = AppTab.entries
    val activeIndex = tabs.indexOf(activeTab).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .width(268.dp)
            .height(52.dp)
            .vocabSurface(shape = RoundedCornerShape(999.dp))
            .padding(5.dp)
    ) {
        val segmentWidth = maxWidth / tabs.size
        val bubbleOffset by animateDpAsState(
            targetValue = segmentWidth * activeIndex,
            animationSpec = VocabMotion.BubbleSpring,
            label = "nav-bubble-offset"
        )

        // Sliding bubble behind active tab
        Box(
            modifier = Modifier
                .offset(x = bubbleOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(999.dp))
                .background(t.accentTonal)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEach { tab ->
                val selected = tab == activeTab
                val fg by animateColorAsState(
                    targetValue = if (selected) t.accent else t.muted,
                    label = "nav-tab-fg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = tab.label,
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            color = fg,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    )
                }
            }
        }
    }
}
