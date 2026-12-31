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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.vocabSurface

@Composable
fun WordListScreen(
    title: String,
    cards: List<WordCard>,
    onBack: () -> Unit,
    onSpeak: (String) -> Unit,
    onToggleStar: (String, Boolean) -> Unit,
    onSaveWord: (existingKey: String?, word: String, phonetic: String, meaning: String, example: String) -> Unit,
    onDeleteWord: (String) -> Unit,
    onStartStudyFiltered: ((List<WordCard>) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    var query by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf(0) } // 0 = 全部, 1 = 收藏, 2 = 错词
    var editingCard by remember { mutableStateOf<WordCard?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(cards, query, filterTab) {
        cards.filter { c ->
            val matchFilter = when (filterTab) {
                1 -> c.isStarred
                2 -> c.errorCountTotal > 0
                else -> true
            }
            val q = query.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                c.word.lowercase().contains(q) ||
                c.explanation.lowercase().contains(q) ||
                c.coreMeanings.any { it.lowercase().contains(q) }
            matchFilter && matchQuery
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .vocabSurface(shape = RoundedCornerShape(999.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onBack() }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                BasicText("← 返回", style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
            }
            BasicText(title, style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(t.accent)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showAddDialog = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                BasicText("+ 加词", style = TextStyle(color = t.onAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
            }
        }

        // Search input
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = t.ink, fontSize = 14.sp),
                cursorBrush = SolidColor(t.accent),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (query.isEmpty()) BasicText("搜索单词或释义", style = TextStyle(color = t.muted, fontSize = 14.sp))
                    inner()
                }
            )
        }

        // Filter chips + quick study trigger
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("全部", "收藏", "错词").forEachIndexed { idx, label ->
                    val sel = filterTab == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) t.accent else t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { filterTab = idx }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        BasicText(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(color = if (sel) t.onAccent else t.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
            if (onStartStudyFiltered != null && filtered.isNotEmpty()) {
                BasicText(
                    text = "特训 ${filtered.size} 词 →",
                    style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        onStartStudyFiltered(filtered)
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            items(filtered, key = { it.keyHash }) { card ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .vocabSurface(shape = RoundedCornerShape(16.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { editingCard = card }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BasicText(card.word, style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                            if (card.errorCountTotal > 0) {
                                BasicText("错${card.errorCountTotal}", style = TextStyle(color = t.again, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
                            }
                        }
                        BasicText(
                            text = card.explanation.ifBlank { card.coreMeanings.joinToString("；") },
                            maxLines = 1,
                            style = TextStyle(color = t.muted, fontSize = 12.5.sp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicText(
                            text = "🔊",
                            style = TextStyle(fontSize = 15.sp),
                            modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(card.word) }
                        )
                        BasicText(
                            text = if (card.isStarred) "★" else "☆",
                            style = TextStyle(color = if (card.isStarred) Color(0xFFD97706) else t.muted, fontSize = 19.sp),
                            modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                onToggleStar(card.keyHash, !card.isStarred)
                            }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(78.dp)) }
        }
    }

    if (showAddDialog || editingCard != null) {
        val current = editingCard
        WordEditorDialog(
            initial = current,
            onDismiss = { showAddDialog = false; editingCard = null },
            onSave = { w, ph, m, ex ->
                onSaveWord(current?.keyHash, w, ph, m, ex)
                showAddDialog = false
                editingCard = null
            },
            onDelete = current?.let { c ->
                {
                    onDeleteWord(c.keyHash)
                    editingCard = null
                }
            }
        )
    }
}

@Composable
private fun WordEditorDialog(
    initial: WordCard?,
    onDismiss: () -> Unit,
    onSave: (word: String, phonetic: String, meaning: String, example: String) -> Unit,
    onDelete: (() -> Unit)?
) {
    val t = LocalVocabTokens.current
    var word by remember { mutableStateOf(initial?.word ?: "") }
    var phonetic by remember { mutableStateOf(initial?.phonetic ?: "") }
    var meaning by remember { mutableStateOf(initial?.explanation ?: initial?.coreMeanings?.joinToString("；") ?: "") }
    var example by remember { mutableStateOf(initial?.exampleEn ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(24.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BasicText(if (initial == null) "新增单词" else "编辑单词", style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold))
            EditorField("英文单词", word) { word = it }
            EditorField("音标（可选）", phonetic) { phonetic = it }
            EditorField("中文释义", meaning) { meaning = it }
            EditorField("例句（可选）", example) { example = it }

            Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onDelete != null) {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(t.again.copy(alpha = 0.14f))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDelete() }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        BasicText("删除", style = TextStyle(color = t.again, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("取消", style = TextStyle(color = t.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                }
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (word.isNotBlank() && meaning.isNotBlank()) onSave(word.trim(), phonetic.trim(), meaning.trim(), example.trim())
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("保存", style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

@Composable
private fun EditorField(placeholder: String, value: String, onChange: (String) -> Unit) {
    val t = LocalVocabTokens.current
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = t.ink, fontSize = 14.sp),
            cursorBrush = SolidColor(t.accent),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (value.isEmpty()) BasicText(placeholder, style = TextStyle(color = t.muted, fontSize = 13.5.sp))
                inner()
            }
        )
    }
}
