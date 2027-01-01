package com.xiaoxin.cike.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xiaoxin.cike.data.local.ExportFormat
import com.xiaoxin.cike.data.model.NaturalLabelComparator
import com.xiaoxin.cike.data.remote.AiClient
import com.xiaoxin.cike.data.remote.AiProviderConfig
import com.xiaoxin.cike.data.remote.AiUsageStore
import com.xiaoxin.cike.ui.components.AiCritiqueDialog
import com.xiaoxin.cike.ui.components.AiStoryDialog
import kotlinx.coroutines.launch
import java.util.Locale
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeHorizontal
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WordListScreen(
    title: String,
    cards: List<WordCard>,
    onBack: () -> Unit,
    onSpeak: (String) -> Unit,
    onToggleStar: (String, Boolean) -> Unit,
    onSaveWord: (existingKey: String?, word: String, phonetic: String, meaning: String, example: String, exampleZh: String, mnemonic: String) -> Unit,
    onDeleteWord: (String) -> Unit,
    onResetWordProgress: (String) -> Unit = {},
    onBatchStar: (List<String>, Boolean) -> Unit = { _, _ -> },
    onBatchDelete: (List<String>) -> Unit = {},
    onBatchResetProgress: (List<String>) -> Unit = {},
    onExportCards: (String, List<WordCard>, ExportFormat) -> Unit = { _, _, _ -> },
    onShareCard: (WordCard) -> Unit = {},
    onSplitToBook: ((String, List<WordCard>) -> Unit)? = null,
    aiConfig: AiProviderConfig = AiProviderConfig(),
    aiUsageStore: AiUsageStore? = null,
    onUpdateCardAiFields: (keyHash: String, exampleEn: String, exampleZh: String, mnemonic: String) -> Unit = { _, _, _, _ -> },
    onAiUsageUpdated: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    onStartStudyFiltered: ((List<WordCard>) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val haptics = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf(0) } // 0 = 全部, 1 = 收藏, 2 = 错词
    var selectedChapter by remember { mutableStateOf("全部") }
    var editingCard by remember { mutableStateOf<WordCard?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showSplitDialog by remember { mutableStateOf(false) }
    var showAiStoryDialog by remember { mutableStateOf(false) }
    var showBatchEnrichDialog by remember { mutableStateOf(false) }
    var batchEnriching by remember { mutableStateOf(false) }
    var critiqueCard by remember { mutableStateOf<WordCard?>(null) }
    val wlScope = rememberCoroutineScope()
    var batchMode by remember { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf(setOf<String>()) }

    val chapters = remember(cards) {
        val unique = cards.map { it.chapter.trim() }.filter { it.isNotBlank() }.distinct().sortedWith(NaturalLabelComparator)
        if (unique.size > 1) listOf("全部") + unique else emptyList()
    }

    val filtered = remember(cards, query, filterTab, selectedChapter) {
        cards.filter { c ->
            val matchFilter = when (filterTab) {
                1 -> c.isStarred
                2 -> c.errorCountTotal > 0
                else -> true
            }
            val matchChapter = selectedChapter == "全部" || c.chapter.trim() == selectedChapter
            val q = query.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                c.word.lowercase().contains(q) ||
                c.explanation.lowercase().contains(q) ||
                c.mnemonic.lowercase().contains(q) ||
                c.coreMeanings.any { it.lowercase().contains(q) }
            matchFilter && matchChapter && matchQuery
        }
    }

    BackHandler(enabled = !showAddDialog && !showExportDialog && !showSplitDialog && editingCard == null) {
        if (batchMode) {
            batchMode = false
            selectedKeys = emptySet()
        } else {
            onBack()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .vocabSurface(shape = RoundedCornerShape(999.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        if (batchMode) {
                            batchMode = false
                            selectedKeys = emptySet()
                        } else onBack()
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                BasicText(if (batchMode) "取消" else "← 返回", style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
            }
            BasicText(title, style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .vocabSurface(shape = RoundedCornerShape(999.dp), useTonalFill = true)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showExportDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    BasicText("导出", style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(t.accent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showAddDialog = true }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    BasicText("+ 加词", style = TextStyle(color = t.onAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                }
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
                    if (query.isEmpty()) BasicText("搜索单词、释义或助记", style = TextStyle(color = t.muted, fontSize = 14.sp))
                    inner()
                }
            )
        }

        // Filter chips + multi-select + quick study trigger
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("全部", "收藏", "错词").forEachIndexed { idx, label ->
                    val sel = filterTab == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) t.accent else t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { filterTab = idx }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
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
            if (!batchMode && filtered.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (aiConfig.enabled && aiUsageStore != null) {
                        BasicText(
                            text = "AI短文",
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                showAiStoryDialog = true
                            }
                        )
                    }
                    if (onStartStudyFiltered != null) {
                        BasicText(
                            text = "特训 ${filtered.size} 词 →",
                    style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        onStartStudyFiltered(filtered)
                    }
                        )
                    }
                }
            }
        }

        // Chapter chips when multiple chapters exist
        if (chapters.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .edgeFadeHorizontal(leftFraction = 0.06f, rightFraction = 0.08f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chapters.forEach { ch ->
                    val sel = selectedChapter == ch
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) t.accentTonal else t.surface)
                            .border(0.8.dp, if (sel) t.accent else t.border, RoundedCornerShape(999.dp))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { selectedChapter = ch }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        BasicText(
                            text = ch,
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(color = if (sel) t.accent else t.muted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                        )
                    }
                }
            }
            if (selectedChapter != "全部" && onSplitToBook != null && filtered.isNotEmpty() && !batchMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = "当前标签「$selectedChapter」· ${filtered.size} 词",
                        style = TextStyle(color = t.muted, fontSize = 11.5.sp)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(t.accentTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showSplitDialog = true }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        BasicText("拆为独立词书", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .edgeFadeVertical(topFraction = 0.03f, bottomFraction = 0.09f),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            items(filtered, key = { it.keyHash }) { card ->
                val isSelected = card.keyHash in selectedKeys
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .vocabSurface(shape = RoundedCornerShape(16.dp))
                        .border(if (isSelected) 1.5.dp else 0.dp, if (isSelected) t.accent else Color.Transparent, RoundedCornerShape(16.dp))
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (batchMode) {
                                    selectedKeys = if (isSelected) selectedKeys - card.keyHash else selectedKeys + card.keyHash
                                } else {
                                    editingCard = card
                                }
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (!batchMode) {
                                    batchMode = true
                                    selectedKeys = setOf(card.keyHash)
                                } else {
                                    selectedKeys = if (isSelected) selectedKeys - card.keyHash else selectedKeys + card.keyHash
                                }
                            }
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (batchMode) {
                        Box(
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) t.accent else t.surfaceTonal)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            BasicText(if (isSelected) "✓" else " ", style = TextStyle(color = t.onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BasicText(card.word, style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                            if (card.errorCountTotal > 0) {
                                BasicText("错${card.errorCountTotal}", style = TextStyle(color = t.again, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
                            }
                            if (card.chapter.isNotBlank()) {
                                BasicText(card.chapter, style = TextStyle(color = t.muted, fontSize = 10.5.sp))
                            }
                        }
                        BasicText(
                            text = card.explanation.ifBlank { card.coreMeanings.joinToString("；") },
                            maxLines = 1,
                            style = TextStyle(color = t.muted, fontSize = 12.5.sp)
                        )
                        if (card.mnemonic.isNotBlank()) {
                            BasicText(
                                text = "助记：${card.mnemonic}",
                                maxLines = 1,
                                style = TextStyle(color = t.accent, fontSize = 11.sp)
                            )
                        }
                    }
                    if (!batchMode) {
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
            }
        }

        // Batch action bar
        if (batchMode) {
            val keysList = selectedKeys.toList()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(18.dp), useTonalFill = true)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = if (selectedKeys.size == filtered.size && filtered.isNotEmpty()) "全不选" else "全选(${filtered.size})",
                    style = TextStyle(color = t.ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        selectedKeys = if (selectedKeys.size == filtered.size) emptySet() else filtered.map { it.keyHash }.toSet()
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (aiConfig.enabled && aiUsageStore != null) {
                        BasicText(
                            text = "AI补全",
                            style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.clickable(enabled = keysList.isNotEmpty() && !batchEnriching, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                showBatchEnrichDialog = true
                            }
                        )
                    }
                    BasicText(
                        text = "标星",
                        style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clickable(enabled = keysList.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            onBatchStar(keysList, true); batchMode = false; selectedKeys = emptySet()
                        }
                    )
                    BasicText(
                        text = "重学",
                        style = TextStyle(color = t.ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clickable(enabled = keysList.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            onBatchResetProgress(keysList); batchMode = false; selectedKeys = emptySet()
                        }
                    )
                    BasicText(
                        text = "删除(${keysList.size})",
                        style = TextStyle(color = t.again, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clickable(enabled = keysList.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            onBatchDelete(keysList); batchMode = false; selectedKeys = emptySet()
                        }
                    )
                }
            }
        }
    }

    if (showExportDialog) {
        Dialog(onDismissRequest = { showExportDialog = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BasicText("导出「$title」", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                ExportFormat.entries.forEach { fmt ->
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                showExportDialog = false
                                onExportCards(title, filtered.ifEmpty { cards }, fmt)
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(fmt.label, style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showExportDialog = false }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText("取消", style = TextStyle(color = t.muted, fontSize = 13.sp))
                }
            }
        }
    }

    if (showSplitDialog && onSplitToBook != null) {
        var newBookTitle by remember(selectedChapter, title) {
            mutableStateOf(if (selectedChapter != "全部") "$title · $selectedChapter" else "$title · 拆分词书")
        }
        Dialog(onDismissRequest = { showSplitDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(22.dp), isModal = true)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BasicText("拆分为独立词书", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                BasicText(
                    text = "将当前「$selectedChapter」下的 ${filtered.size} 个单词复制为一本新词书，并保存 .cke 副本到本地。",
                    style = TextStyle(color = t.muted, fontSize = 12.5.sp, lineHeight = 18.sp)
                )
                DialogField(newBookTitle, { newBookTitle = it }, "输入新词书名称")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showSplitDialog = false }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText("取消", style = TextStyle(color = t.ink, fontSize = 13.sp))
                    }
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accent)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                if (newBookTitle.isNotBlank() && filtered.isNotEmpty()) {
                                    onSplitToBook(newBookTitle.trim(), filtered)
                                    showSplitDialog = false
                                }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText("确认拆分", style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }
    }

    if (showAiStoryDialog && aiUsageStore != null) {
        AiStoryDialog(
            title = if (selectedChapter != "全部") selectedChapter else title,
            cards = filtered.take(10),
            aiConfig = aiConfig,
            usageStore = aiUsageStore,
            onSpeak = onSpeak,
            onDismiss = { showAiStoryDialog = false; onAiUsageUpdated() }
        )
    }

    if (showBatchEnrichDialog && aiUsageStore != null) {
        val targets = filtered.filter { it.keyHash in selectedKeys }
        val estPrompt = targets.size * 65
        val estCompletion = targets.size * 90
        val (estCost, estCur) = AiClient.estimateCost(aiConfig, estPrompt, estCompletion)
        val estCostText = String.format(Locale.US, "%s%.5f", estCur, estCost)
        Dialog(onDismissRequest = { if (!batchEnriching) showBatchEnrichDialog = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp), isModal = true).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BasicText("AI 批量补全字段", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                BasicText(
                    text = "将为选中的 ${targets.size} 个单词补全缺失的英文例句、中文翻译与助记笔记。\n预估消耗约 ${estPrompt + estCompletion} Tokens（约 $estCostText）。",
                    style = TextStyle(color = t.muted, fontSize = 12.5.sp, lineHeight = 19.sp)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                            .clickable(enabled = !batchEnriching, interactionSource = remember { MutableInteractionSource() }, indication = null) { showBatchEnrichDialog = false }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText("取消", style = TextStyle(color = t.ink, fontSize = 13.sp)) }
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accent)
                            .clickable(enabled = !batchEnriching, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                batchEnriching = true
                                wlScope.launch {
                                    var okCount = 0
                                    for (c in targets) {
                                        if (c.exampleEn.isNotBlank() && c.exampleZh.isNotBlank() && c.mnemonic.isNotBlank()) {
                                            continue
                                        }
                                        AiClient.enrichCardFields(aiConfig, aiUsageStore, c).onSuccess { r ->
                                            onUpdateCardAiFields(
                                                c.keyHash,
                                                c.exampleEn.ifBlank { r.exampleEn },
                                                c.exampleZh.ifBlank { r.exampleZh },
                                                c.mnemonic.ifBlank { r.mnemonic }
                                            )
                                            okCount++
                                        }
                                    }
                                    onAiUsageUpdated()
                                    batchEnriching = false
                                    showBatchEnrichDialog = false
                                    batchMode = false
                                    selectedKeys = emptySet()
                                    onNotify("已 AI 补全 $okCount 个单词")
                                }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText(if (batchEnriching) "补全中…" else "开始补全", style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
                }
            }
        }
    }

    critiqueCard?.let { cCard ->
        if (aiUsageStore != null) {
            AiCritiqueDialog(
                card = cCard,
                aiConfig = aiConfig,
                usageStore = aiUsageStore,
                onDismiss = { critiqueCard = null; onAiUsageUpdated() }
            )
        }
    }

    if (showAddDialog || editingCard != null) {
        val target = editingCard
        WordEditDialog(
            initial = target,
            onDismiss = { showAddDialog = false; editingCard = null },
            onSave = { w, ph, m, ex, exZh, mn ->
                onSaveWord(target?.keyHash, w, ph, m, ex, exZh, mn)
                showAddDialog = false; editingCard = null
            },
            onDelete = if (target != null) {
                { onDeleteWord(target.keyHash); editingCard = null }
            } else null,
            onResetProgress = if (target != null) {
                { onResetWordProgress(target.keyHash); editingCard = null }
            } else null,
            onShare = if (target != null) {
                { onShareCard(target); editingCard = null }
            } else null
        )
    }
}

@Composable
private fun WordEditDialog(
    initial: WordCard?,
    onDismiss: () -> Unit,
    onSave: (word: String, phonetic: String, meaning: String, example: String, exampleZh: String, mnemonic: String) -> Unit,
    onDelete: (() -> Unit)?,
    onResetProgress: (() -> Unit)?,
    onShare: (() -> Unit)?
) {
    val t = LocalVocabTokens.current
    var word by remember { mutableStateOf(initial?.word ?: "") }
    var phonetic by remember { mutableStateOf(initial?.phonetic ?: "") }
    var meaning by remember { mutableStateOf(initial?.explanation ?: initial?.coreMeanings?.joinToString("；") ?: "") }
    var example by remember { mutableStateOf(initial?.exampleEn ?: "") }
    var exampleZh by remember { mutableStateOf(initial?.exampleZh ?: "") }
    var mnemonic by remember { mutableStateOf(initial?.mnemonic ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .vocabSurface(shape = RoundedCornerShape(22.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            BasicText(
                text = if (initial == null) "添加单词" else "编辑单词",
                style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            )
            DialogField(word, { word = it }, "英文单词")
            DialogField(phonetic, { phonetic = it }, "音标（可选）")
            DialogField(meaning, { meaning = it }, "中文释义")
            DialogField(example, { example = it }, "英文例句（可选）")
            DialogField(exampleZh, { exampleZh = it }, "例句翻译（可选）")
            DialogField(mnemonic, { mnemonic = it }, "助记笔记（可选）")

            if (initial != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onResetProgress != null) {
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(t.surfaceTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onResetProgress() }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText("重置该词进度", style = TextStyle(color = t.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                        }
                    }
                    if (onShare != null) {
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(t.accentTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onShare() }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText("分享卡片", style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onDelete != null) {
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.again.copy(alpha = 0.14f))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDelete() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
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
                    BasicText("取消", style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                }
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (word.isNotBlank() && meaning.isNotBlank()) {
                                onSave(word.trim(), phonetic.trim(), meaning.trim(), example.trim(), exampleZh.trim(), mnemonic.trim())
                            }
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
private fun DialogField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val t = LocalVocabTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(t.surfaceTonal)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = t.ink, fontSize = 13.5.sp),
            cursorBrush = SolidColor(t.accent),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (value.isEmpty()) BasicText(placeholder, style = TextStyle(color = t.muted, fontSize = 13.5.sp))
                inner()
            }
        )
    }
}
