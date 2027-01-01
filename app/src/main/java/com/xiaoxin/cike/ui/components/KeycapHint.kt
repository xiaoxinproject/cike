package com.xiaoxin.cike.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.ui.theme.LocalVocabTokens

/**
 * Returns true when an external/physical keyboard is currently connected and exposed.
 * Pure touch-screen devices without a hardware keyboard will not show keycap hints.
 */
@Composable
fun rememberHasHardwareKeyboard(): Boolean {
    val cfg = LocalConfiguration.current
    return cfg.keyboard != Configuration.KEYBOARD_NOKEYS &&
        cfg.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
}

/**
 * Minimalist translucent hairline keycap hint matching the user's reference style:
 * tiny rounded box with subtle border and muted key label (e.g. "1", "2", "Space", "Enter").
 */
@Composable
fun KeycapHint(
    label: String,
    onAccent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val fg = if (onAccent) t.onAccent.copy(alpha = 0.78f) else t.muted.copy(alpha = 0.78f)
    val borderColor = if (onAccent) t.onAccent.copy(alpha = 0.34f) else t.border.copy(alpha = 0.90f)
    val bgColor = if (onAccent) Color.Transparent else t.surfaceTonal.copy(alpha = 0.42f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = label,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                color = fg,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            )
        )
    }
}
