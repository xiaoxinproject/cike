package com.xiaoxin.cike.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xiaoxin.cike.data.remote.AiConfigStore
import com.xiaoxin.cike.data.remote.AiFetchResult
import com.xiaoxin.cike.data.remote.AiModelPrice
import com.xiaoxin.cike.data.remote.AiPingResult
import com.xiaoxin.cike.data.remote.AiProviderConfig
import com.xiaoxin.cike.data.remote.AiProviderPreset
import com.xiaoxin.cike.data.remote.AiUsageStats
import java.util.Locale
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeHorizontal
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.launch

@Composable
fun AiSettingsScreen(
    configs: Map<String, AiProviderConfig>,
    activePresetId: String,
    usageStats: AiUsageStats = AiUsageStats(),
    onResetUsage: () -> Unit = {},
    onUpdateConfigs: (Map<String, AiProviderConfig>, String) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val scope = rememberCoroutineScope()

    var currentId by remember { mutableStateOf(activePresetId) }
    var draftMap by remember(configs) { mutableStateOf(configs) }
    var showApiKey by remember { mutableStateOf(false) }
    var fetchingModels by remember { mutableStateOf(false) }
    var testingPing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var manualModelInput by remember { mutableStateOf("") }
    var showModelPicker by remember { mutableStateOf(false) }
    var modelSearchQuery by remember { mutableStateOf("") }

    val preset = AiProviderPreset.fromId(currentId)
    val current = draftMap[currentId] ?: AiProviderConfig(
        presetId = preset.id,
        providerName = preset.label,
        baseUrl = preset.defaultBaseUrl,
        models = preset.defaultModels,
        selectedModel = preset.defaultModels.firstOrNull().orEmpty()
    )

    val selectedModels = remember(current.enabledModels, current.selectedModel) {
        val base = current.enabledModels.filter { it.isNotBlank() }.distinct()
        when {
            base.isNotEmpty() -> base
            current.selectedModel.isNotBlank() -> listOf(current.selectedModel)
            else -> emptyList()
        }
    }

    fun patchCurrent(transform: (AiProviderConfig) -> AiProviderConfig) {
        val updated = transform(current)
        val nextMap = draftMap + (currentId to updated)
        draftMap = nextMap
        onUpdateConfigs(nextMap, currentId)
    }

    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top bar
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
                BasicText("← 返回", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
            }
            BasicText("AI 模型配置", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (current.enabled) t.accent else t.surfaceTonal)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        val next = !current.enabled
                        patchCurrent { it.copy(enabled = next) }
                        onNotify(if (next) "已启用 ${preset.label}" else "已停用 ${preset.label}")
                    }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                BasicText(
                    text = if (current.enabled) "已启用" else "未启用",
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(color = if (current.enabled) t.onAccent else t.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .edgeFadeVertical(topFraction = 0.025f, bottomFraction = 0.08f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Provider chips
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BasicText("服务商", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .edgeFadeHorizontal(leftFraction = 0.05f, rightFraction = 0.08f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    AiProviderPreset.entries.forEach { p ->
                        val sel = p.id == currentId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) t.accent else t.surfaceTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    currentId = p.id
                                    statusMessage = null
                                    onUpdateConfigs(draftMap, p.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            BasicText(
                                text = p.label,
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(color = if (sel) t.onAccent else t.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
                BasicText(
                    text = "兼容 OpenAI Chat Completions 接口，配置仅保存在本地设备，为后续 AI 助记、例句与对话复习预留。",
                    style = TextStyle(color = t.muted, fontSize = 11.5.sp, lineHeight = 16.sp)
                )
            }

            // Endpoint & Key
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                BasicText("接口凭证", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                AiInputBox(
                    label = "Base URL",
                    value = current.baseUrl,
                    placeholder = "https://api.deepseek.com/v1",
                    onValueChange = { v -> patchCurrent { it.copy(baseUrl = v) } }
                )
                AiInputBox(
                    label = "API Key",
                    value = current.apiKey,
                    placeholder = "sk-...",
                    isPassword = !showApiKey,
                    trailingText = if (showApiKey) "隐藏" else "显示",
                    onTrailingClick = { showApiKey = !showApiKey },
                    onValueChange = { v -> patchCurrent { it.copy(apiKey = v) } }
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(t.accentTonal)
                            .clickable(enabled = !fetchingModels, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                fetchingModels = true
                                statusMessage = "正在拉取模型列表…"
                                scope.launch {
                                    when (val res = AiConfigStore.fetchModels(current)) {
                                        is AiFetchResult.Success -> {
                                            val merged = (res.models + current.models).distinct()
                                            val nextSelected = current.selectedModel.takeIf { it in merged } ?: merged.firstOrNull().orEmpty()
                                            val nextEnabled = current.enabledModels.ifEmpty { if (nextSelected.isNotBlank()) listOf(nextSelected) else emptyList() }
                                            patchCurrent { it.copy(models = merged, selectedModel = nextSelected, enabledModels = nextEnabled) }
                                            statusMessage = "已拉取 ${res.models.size} 个模型（${res.latencyMs}ms）"
                                            modelSearchQuery = ""
                                            showModelPicker = true
                                        }
                                        is AiFetchResult.Error -> {
                                            statusMessage = "拉取失败：${res.message}"
                                        }
                                    }
                                    fetchingModels = false
                                }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(if (fetchingModels) "拉取中…" else "自动拉取模型", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(t.accent)
                            .clickable(enabled = !testingPing, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                testingPing = true
                                statusMessage = "正在测试连通性…"
                                scope.launch {
                                    when (val res = AiConfigStore.testConnection(current)) {
                                        is AiPingResult.Success -> {
                                            statusMessage = "✓ ${res.detail}（${res.latencyMs}ms）"
                                        }
                                        is AiPingResult.Error -> {
                                            statusMessage = "✗ ${res.message}"
                                        }
                                    }
                                    testingPing = false
                                }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(if (testingPing) "测试中…" else "测试连通性", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
                if (!statusMessage.isNullOrBlank()) {
                    BasicText(
                        text = statusMessage!!,
                        style = TextStyle(color = if (statusMessage!!.startsWith("✗") || statusMessage!!.startsWith("拉取失败")) t.again else t.accent, fontSize = 12.sp, lineHeight = 17.sp)
                    )
                }
            }

            // Models & Pricing
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    BasicText("已选模型（支持多选）", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(t.accentTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                modelSearchQuery = ""
                                showModelPicker = true
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        BasicText("选择 / 搜索 (${current.models.size})", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
                if (selectedModels.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .edgeFadeHorizontal(leftFraction = 0.05f, rightFraction = 0.08f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        selectedModels.forEach { m ->
                            val isDefault = m == current.selectedModel
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (isDefault) t.accent else t.accentTonal)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        patchCurrent { it.copy(selectedModel = m) }
                                    }
                                    .padding(horizontal = 11.dp, vertical = 5.dp)
                            ) {
                                BasicText(
                                    text = if (isDefault) "★ $m" else m,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = TextStyle(color = if (isDefault) t.onAccent else t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                    BasicText("点击上方标签可设为默认调用模型；每个已选模型可在下方单独定价。", style = TextStyle(color = t.muted, fontSize = 11.sp))
                } else {
                    BasicText("暂未选择模型，点击「自动拉取模型」或「选择 / 搜索」添加。", style = TextStyle(color = t.muted, fontSize = 12.sp))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        AiInputBox(
                            label = "手动添加模型",
                            value = manualModelInput,
                            placeholder = "如 gpt-4.1-mini",
                            onValueChange = { manualModelInput = it }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                val trimmed = manualModelInput.trim()
                                if (trimmed.isNotBlank()) {
                                    patchCurrent {
                                        it.copy(
                                            models = (listOf(trimmed) + it.models).distinct(),
                                            enabledModels = (selectedModels + trimmed).distinct(),
                                            selectedModel = trimmed
                                        )
                                    }
                                    manualModelInput = ""
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        BasicText("添加", style = TextStyle(color = t.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }

                if (selectedModels.isNotEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(0.8.dp).background(t.border))
                    BasicText("各模型独立计价（每 1M Tokens）", style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
                    selectedModels.forEach { modelId ->
                        val mp = current.prices[modelId] ?: AiModelPrice(
                            modelId = modelId,
                            inputPricePer1M = "0",
                            outputPricePer1M = "0",
                            currency = preset.defaultCurrency
                        )
                        val isDefault = modelId == current.selectedModel
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(t.surfaceTonal.copy(alpha = 0.65f))
                                .border(0.8.dp, if (isDefault) t.accent.copy(alpha = 0.6f) else t.border, RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                BasicText(
                                    text = if (isDefault) "★ $modelId（默认）" else modelId,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = TextStyle(color = if (isDefault) t.accent else t.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    listOf("¥", "$").forEach { cur ->
                                        val sel = mp.currency == cur
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (sel) t.accent else t.surface)
                                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                    val upd = mp.copy(currency = cur)
                                                    patchCurrent { it.copy(prices = it.prices + (modelId to upd)) }
                                                }
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            BasicText(cur, style = TextStyle(color = if (sel) t.onAccent else t.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                        }
                                    }
                                    if (selectedModels.size > 1) {
                                        BasicText(
                                            text = "移除",
                                            style = TextStyle(color = t.again, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier
                                                .padding(start = 4.dp)
                                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                    val nextEnabled = selectedModels.filterNot { it == modelId }
                                                    val nextDefault = if (isDefault) nextEnabled.firstOrNull().orEmpty() else current.selectedModel
                                                    patchCurrent { it.copy(enabledModels = nextEnabled, selectedModel = nextDefault) }
                                                }
                                        )
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.weight(1f)) {
                                    AiInputBox(
                                        label = "输入 (${mp.currency}/1M)",
                                        value = mp.inputPricePer1M,
                                        placeholder = "2.0",
                                        onValueChange = { v ->
                                            val upd = mp.copy(inputPricePer1M = v)
                                            patchCurrent { it.copy(prices = it.prices + (modelId to upd)) }
                                        }
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    AiInputBox(
                                        label = "输出 (${mp.currency}/1M)",
                                        value = mp.outputPricePer1M,
                                        placeholder = "8.0",
                                        onValueChange = { v ->
                                            val upd = mp.copy(outputPricePer1M = v)
                                            patchCurrent { it.copy(prices = it.prices + (modelId to upd)) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Generation parameters
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BasicText("生成参数", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        AiInputBox(
                            label = "Temperature (0~2)",
                            value = current.temperature.toString(),
                            placeholder = "0.7",
                            onValueChange = { v ->
                                val parsed = v.toFloatOrNull()
                                if (parsed != null) patchCurrent { it.copy(temperature = parsed.coerceIn(0f, 2f)) }
                            }
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        AiInputBox(
                            label = "Max Tokens",
                            value = current.maxTokens.toString(),
                            placeholder = "1024",
                            onValueChange = { v ->
                                val parsed = v.toIntOrNull()
                                if (parsed != null) patchCurrent { it.copy(maxTokens = parsed.coerceIn(64, 16384)) }
                            }
                        )
                    }
                }
                AiInputBox(
                    label = "系统提示词（System Prompt）",
                    value = current.systemPrompt,
                    placeholder = "定义 AI 助教的风格与要求",
                    singleLine = false,
                    onValueChange = { v -> patchCurrent { it.copy(systemPrompt = v) } }
                )
            }

            // Local usage & cost card
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    BasicText("本地用量与费用", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                    BasicText(
                        text = "清零",
                        style = TextStyle(color = t.again, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onResetUsage() }
                    )
                }
                val cnyStr = String.format(Locale.US, "¥%.4f", usageStats.totalCostCny)
                val usdStr = String.format(Locale.US, "$%.4f", usageStats.totalCostUsd)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BasicText("累计调用 ${usageStats.totalCalls} 次", style = TextStyle(color = t.muted, fontSize = 12.sp))
                    BasicText("Tokens ${usageStats.totalPromptTokens + usageStats.totalCompletionTokens}", style = TextStyle(color = t.muted, fontSize = 12.sp, fontFeatureSettings = "tnum"))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BasicText("输入 ${usageStats.totalPromptTokens} / 输出 ${usageStats.totalCompletionTokens}", style = TextStyle(color = t.muted, fontSize = 11.5.sp, fontFeatureSettings = "tnum"))
                    BasicText("$cnyStr · $usdStr", style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showModelPicker) {
        val filteredModels = remember(current.models, modelSearchQuery) {
            val q = modelSearchQuery.trim().lowercase()
            if (q.isEmpty()) current.models else current.models.filter { it.lowercase().contains(q) }
        }
        var tempSelected by remember(showModelPicker, selectedModels) { mutableStateOf(selectedModels.toSet()) }

        Dialog(onDismissRequest = { showModelPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(24.dp), isModal = true)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    BasicText("选择模型（可多选）", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                    BasicText("已选 ${tempSelected.size} / ${current.models.size}", style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(t.surfaceTonal)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    BasicTextField(
                        value = modelSearchQuery,
                        onValueChange = { modelSearchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = t.ink, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(t.accent),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (modelSearchQuery.isEmpty()) BasicText("搜索模型名（如 deepseek / gpt-4 / qwen）", style = TextStyle(color = t.muted, fontSize = 13.sp))
                            inner()
                        }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    BasicText("共匹配 ${filteredModels.size} 个", style = TextStyle(color = t.muted, fontSize = 11.5.sp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BasicText(
                            text = "全选当前",
                            style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                tempSelected = tempSelected + filteredModels
                            }
                        )
                        BasicText(
                            text = "清空",
                            style = TextStyle(color = t.muted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                tempSelected = emptySet()
                            }
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 340.dp)
                        .edgeFadeVertical(topFraction = 0.04f, bottomFraction = 0.08f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredModels, key = { it }) { modelId ->
                        val checked = modelId in tempSelected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) t.accentTonal else t.surfaceTonal.copy(alpha = 0.55f))
                                .border(0.8.dp, if (checked) t.accent else t.border, RoundedCornerShape(12.dp))
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    tempSelected = if (checked) tempSelected - modelId else tempSelected + modelId
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = modelId,
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(color = if (checked) t.accent else t.ink, fontSize = 12.5.sp, fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal),
                                modifier = Modifier.weight(1f)
                            )
                            BasicText(
                                text = if (checked) "✓" else "○",
                                style = TextStyle(color = if (checked) t.accent else t.muted, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showModelPicker = false }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText("取消", style = TextStyle(color = t.ink, fontSize = 13.sp)) }
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accent)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                val nextEnabled = tempSelected.toList()
                                val nextDefault = when {
                                    current.selectedModel in tempSelected -> current.selectedModel
                                    nextEnabled.isNotEmpty() -> nextEnabled.first()
                                    else -> ""
                                }
                                patchCurrent { it.copy(enabledModels = nextEnabled, selectedModel = nextDefault) }
                                showModelPicker = false
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText("确认 (${tempSelected.size})", style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
                }
            }
        }
    }
}

@Composable
private fun AiInputBox(
    label: String,
    value: String,
    placeholder: String,
    singleLine: Boolean = true,
    isPassword: Boolean = false,
    trailingText: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    onValueChange: (String) -> Unit
) {
    val t = LocalVocabTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(label, style = TextStyle(color = t.muted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(t.surfaceTonal)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                textStyle = TextStyle(color = t.ink, fontSize = 13.sp, lineHeight = 18.sp),
                cursorBrush = SolidColor(t.accent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (value.isEmpty()) BasicText(placeholder, style = TextStyle(color = t.muted.copy(alpha = 0.7f), fontSize = 13.sp))
                    inner()
                }
            )
            if (trailingText != null && onTrailingClick != null) {
                BasicText(
                    text = trailingText,
                    style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTrailingClick() }
                )
            }
        }
    }
}
