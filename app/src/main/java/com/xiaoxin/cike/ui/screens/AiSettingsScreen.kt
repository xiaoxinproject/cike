package com.xiaoxin.cike.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xiaoxin.cike.data.remote.AiConfigStore
import com.xiaoxin.cike.data.remote.AiDailyUsage
import com.xiaoxin.cike.data.remote.AiFetchResult
import com.xiaoxin.cike.data.remote.AiModelPrice
import com.xiaoxin.cike.data.remote.AiPingResult
import com.xiaoxin.cike.data.remote.AiProviderConfig
import com.xiaoxin.cike.data.remote.AiProviderPreset
import com.xiaoxin.cike.data.remote.AiUsageStats
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeHorizontal
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val MAX_TOKENS_LIMIT = 128000
private val MAX_TOKEN_PRESETS = listOf(1024 to "1K", 4096 to "4K", 8192 to "8K", 16384 to "16K", 32768 to "32K", 65536 to "64K")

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

    var draftMap by remember(configs) { mutableStateOf(configs) }
    var currentId by remember(activePresetId, configs.keys) {
        mutableStateOf(if (activePresetId in configs) activePresetId else configs.keys.firstOrNull() ?: AiProviderPreset.DEEPSEEK.id)
    }

    var manualModelInput by remember { mutableStateOf("") }
    var showModelPicker by remember { mutableStateOf(false) }
    var modelSearchQuery by remember { mutableStateOf("") }
    var editingProviderId by remember { mutableStateOf<String?>(null) } // null=closed, "__new__"=add new
    var deleteConfirmId by remember { mutableStateOf<String?>(null) }
    var heatmapMetric by remember { mutableIntStateOf(0) } // 0=调用, 1=Tokens, 2=费用
    var selectedDayKey by remember { mutableStateOf<String?>(null) }

    val providerList = remember(draftMap) {
        draftMap.entries.map { it.key to it.value }
    }
    val current = draftMap[currentId] ?: providerList.firstOrNull()?.second ?: AiProviderConfig(
        presetId = currentId,
        providerName = "DeepSeek",
        baseUrl = AiProviderPreset.DEEPSEEK.defaultBaseUrl,
        models = AiProviderPreset.DEEPSEEK.defaultModels,
        selectedModel = AiProviderPreset.DEEPSEEK.defaultModels.firstOrNull().orEmpty()
    )

    val selectedModels = remember(current.enabledModels, current.selectedModel) {
        val base = current.enabledModels.filter { it.isNotBlank() }.distinct()
        when {
            base.isNotEmpty() -> base
            current.selectedModel.isNotBlank() -> listOf(current.selectedModel)
            else -> emptyList()
        }
    }

    fun patchProvider(id: String, transform: (AiProviderConfig) -> AiProviderConfig) {
        val target = draftMap[id] ?: return
        val updated = transform(target)
        val nextMap = draftMap + (id to updated)
        draftMap = nextMap
        onUpdateConfigs(nextMap, currentId)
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
            .navigationBarsPadding()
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
                    .padding(horizontal = 14.dp, vertical = 8.dp)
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
                        onNotify(if (next) "已启用 ${current.providerName}" else "已停用 ${current.providerName}")
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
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
            // 1. Provider Vertical List (with Edit / Delete / Add)
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText("服务商列表（${providerList.size}）", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(t.accentTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                editingProviderId = "__new__"
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        BasicText("+ 新增服务商", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }

                providerList.forEach { (id, cfg) ->
                    val isActive = id == currentId
                    val modelCnt = cfg.enabledModels.ifEmpty { listOfNotNull(cfg.selectedModel.takeIf { it.isNotBlank() }) }.distinct().size
                    val rowBorder by animateColorAsState(
                        targetValue = if (isActive) t.accent else t.border,
                        animationSpec = tween(200),
                        label = "provider-border"
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(if (isActive) t.accentTonal.copy(alpha = 0.52f) else t.surfaceTonal.copy(alpha = 0.55f))
                            .border(if (isActive) 1.2.dp else 0.7.dp, rowBorder, RoundedCornerShape(15.dp))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                currentId = id
                                onUpdateConfigs(draftMap, id)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = cfg.providerName.ifBlank { id },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                )
                                if (isActive) {
                                    Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(t.accent).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                        BasicText("当前", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold))
                                    }
                                }
                                if (cfg.enabled) {
                                    Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(t.good.copy(alpha = 0.16f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                        BasicText("已启用", maxLines = 1, softWrap = false, style = TextStyle(color = t.good, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold))
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                BasicText(
                                    text = "编辑",
                                    maxLines = 1,
                                    softWrap = false,
                                    style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        editingProviderId = id
                                    }
                                )
                                BasicText(
                                    text = "删除",
                                    maxLines = 1,
                                    softWrap = false,
                                    style = TextStyle(
                                        color = if (providerList.size > 1) t.again else t.muted.copy(alpha = 0.45f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    modifier = Modifier.clickable(
                                        enabled = providerList.size > 1,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        deleteConfirmId = id
                                    }
                                )
                            }
                        }
                        BasicText(
                            text = "${cfg.baseUrl.ifBlank { "未填写 Base URL" }} · ${modelCnt} 模型 · ${cfg.defaultCurrency}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(color = t.muted, fontSize = 11.sp, fontFeatureSettings = "tnum")
                        )
                    }
                }
            }

            // 3. Per-provider, per-model independent pricing cards
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    BasicText("模型与独立价格", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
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
                        BasicText("管理模型 (${current.models.size})", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }

                // Manual add model input
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal).padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        BasicTextField(
                            value = manualModelInput,
                            onValueChange = { manualModelInput = it },
                            singleLine = true,
                            textStyle = TextStyle(color = t.ink, fontSize = 12.5.sp),
                            cursorBrush = SolidColor(t.accent),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (manualModelInput.isEmpty()) BasicText("手动添加模型 ID", style = TextStyle(color = t.muted.copy(alpha = 0.7f), fontSize = 12.5.sp))
                                inner()
                            }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.accentTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                val m = manualModelInput.trim()
                                if (m.isNotBlank()) {
                                    val nextModels = (listOf(m) + current.models).distinct()
                                    val nextEnabled = (selectedModels + m).distinct()
                                    val nextDefault = current.selectedModel.ifBlank { m }
                                    val nextPrices = current.prices.toMutableMap().apply {
                                        putIfAbsent(m, AiModelPrice(modelId = m, currency = current.defaultCurrency))
                                    }
                                    patchCurrent { it.copy(models = nextModels, enabledModels = nextEnabled, selectedModel = nextDefault, prices = nextPrices) }
                                    manualModelInput = ""
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        BasicText("添加", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                    }
                }

                if (selectedModels.isEmpty()) {
                    BasicText("暂未勾选模型，点击上方服务商右侧「编辑 → 自动拉取模型」或右上角「管理模型」添加。", style = TextStyle(color = t.muted, fontSize = 12.sp))
                } else {
                    selectedModels.forEach { modelId ->
                        val isDefault = modelId == current.selectedModel
                        val price = current.prices[modelId] ?: AiModelPrice(modelId = modelId, currency = current.defaultCurrency)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isDefault) t.accentTonal.copy(alpha = 0.55f) else t.surfaceTonal.copy(alpha = 0.55f))
                                .border(0.8.dp, if (isDefault) t.accent else t.border, RoundedCornerShape(14.dp))
                                .padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                BasicText(
                                    text = modelId,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(color = t.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (isDefault) t.accent else t.surfaceTonal)
                                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                patchCurrent { it.copy(selectedModel = modelId) }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        BasicText(if (isDefault) "默认" else "设为默认", maxLines = 1, softWrap = false, style = TextStyle(color = if (isDefault) t.onAccent else t.accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(t.surfaceTonal)
                                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                val nextCur = if (price.currency == "¥") "$" else "¥"
                                                patchCurrent { cfg ->
                                                    cfg.copy(prices = cfg.prices + (modelId to price.copy(currency = nextCur)))
                                                }
                                            }
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        BasicText(price.currency, maxLines = 1, softWrap = false, style = TextStyle(color = t.inkSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold))
                                    }
                                    if (selectedModels.size > 1) {
                                        BasicText(
                                            text = "移除",
                                            maxLines = 1,
                                            softWrap = false,
                                            style = TextStyle(color = t.again, fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                                            modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                val nextEnabled = selectedModels.filterNot { it == modelId }
                                                val nextDef = if (isDefault) nextEnabled.firstOrNull().orEmpty() else current.selectedModel
                                                patchCurrent { it.copy(enabledModels = nextEnabled, selectedModel = nextDef) }
                                            }
                                        )
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.weight(1f)) {
                                    AiInputBox(
                                        label = "输入 ${price.currency}/1M",
                                        value = price.inputPricePer1M,
                                        placeholder = "0",
                                        onValueChange = { v ->
                                            patchCurrent { cfg ->
                                                cfg.copy(prices = cfg.prices + (modelId to price.copy(inputPricePer1M = v)))
                                            }
                                        }
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    AiInputBox(
                                        label = "输出 ${price.currency}/1M",
                                        value = price.outputPricePer1M,
                                        placeholder = "0",
                                        onValueChange = { v ->
                                            patchCurrent { cfg ->
                                                cfg.copy(prices = cfg.prices + (modelId to price.copy(outputPricePer1M = v)))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Generation parameters (expanded maxTokens up to 128000 with preset chips)
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                BasicText("生成参数", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(0.9f)) {
                        AiInputBox(
                            label = "Temperature",
                            value = current.temperature.toString(),
                            placeholder = "0.7",
                            onValueChange = { v ->
                                val parsed = v.toFloatOrNull()
                                if (parsed != null) patchCurrent { it.copy(temperature = parsed.coerceIn(0f, 2f)) }
                            }
                        )
                    }
                    Box(modifier = Modifier.weight(1.1f)) {
                        AiInputBox(
                            label = "Max Tokens（上限 128K）",
                            value = current.maxTokens.toString(),
                            placeholder = "4096",
                            onValueChange = { v ->
                                val parsed = v.toIntOrNull()
                                if (parsed != null) patchCurrent { it.copy(maxTokens = parsed.coerceIn(64, MAX_TOKENS_LIMIT)) }
                            }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .edgeFadeHorizontal(leftFraction = 0.02f, rightFraction = 0.08f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MAX_TOKEN_PRESETS.forEach { (value, label) ->
                        val active = current.maxTokens == value
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) t.accent else t.surfaceTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    patchCurrent { it.copy(maxTokens = value) }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            BasicText(label, maxLines = 1, softWrap = false, style = TextStyle(color = if (active) t.onAccent else t.inkSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                        }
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

            // 5. Local usage & cost Heatmap (70-day GitHub-style matrix)
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    BasicText("用量与费用热力图", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold))
                    BasicText(
                        text = "清零",
                        style = TextStyle(color = t.again, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            selectedDayKey = null
                            onResetUsage()
                        }
                    )
                }

                // Metric toggle chips
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("调用次数", "Token 用量", "预估费用").forEachIndexed { idx, label ->
                        val sel = heatmapMetric == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) t.accent else t.surfaceTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { heatmapMetric = idx }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            BasicText(label, maxLines = 1, softWrap = false, style = TextStyle(color = if (sel) t.onAccent else t.inkSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
                        }
                    }
                }

                // Summary numbers
                val cnyStr = String.format(Locale.US, "¥%.4f", usageStats.totalCostCny)
                val usdStr = String.format(Locale.US, "$%.4f", usageStats.totalCostUsd)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BasicText("累计 ${usageStats.totalCalls} 次 · ${usageStats.totalPromptTokens + usageStats.totalCompletionTokens} tok", style = TextStyle(color = t.muted, fontSize = 11.5.sp, fontFeatureSettings = "tnum"))
                    BasicText("$cnyStr · $usdStr", style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                }

                // 10-week (70-day) interactive heatmap grid
                val dayKeys = remember {
                    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val cal = Calendar.getInstance()
                    (69 downTo 0).map { offset ->
                        val c = cal.clone() as Calendar
                        c.add(Calendar.DAY_OF_YEAR, -offset)
                        fmt.format(c.time)
                    }
                }
                fun metricVal(d: AiDailyUsage?): Double {
                    if (d == null) return 0.0
                    return when (heatmapMetric) {
                        0 -> d.calls.toDouble()
                        1 -> (d.promptTokens + d.completionTokens).toDouble()
                        else -> d.costCny + d.costUsd * 7.2
                    }
                }
                val maxVal = remember(usageStats.daily, heatmapMetric) {
                    dayKeys.maxOfOrNull { metricVal(usageStats.daily[it]) }?.coerceAtLeast(1.0) ?: 1.0
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .edgeFadeHorizontal(leftFraction = 0.01f, rightFraction = 0.03f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (week in 0 until 10) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (day in 0 until 7) {
                                val key = dayKeys[week * 7 + day]
                                val v = metricVal(usageStats.daily[key])
                                val intensity = when {
                                    v <= 0.0 -> 0
                                    v / maxVal < 0.25 -> 1
                                    v / maxVal < 0.50 -> 2
                                    v / maxVal < 0.75 -> 3
                                    else -> 4
                                }
                                val cellColor by animateColorAsState(
                                    targetValue = when (intensity) {
                                        0 -> t.surfaceTonal
                                        1 -> t.accent.copy(alpha = 0.26f)
                                        2 -> t.accent.copy(alpha = 0.48f)
                                        3 -> t.accent.copy(alpha = 0.74f)
                                        else -> t.accent
                                    },
                                    animationSpec = tween(220),
                                    label = "heat-cell"
                                )
                                val isSel = selectedDayKey == key
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(cellColor)
                                        .border(if (isSel) 1.5.dp else 0.dp, if (isSel) t.ink else Color.Transparent, RoundedCornerShape(5.dp))
                                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                            selectedDayKey = key
                                        }
                                )
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    BasicText("近 70 天（点击格子查看当日明细）", style = TextStyle(color = t.muted, fontSize = 10.5.sp))
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicText("少", style = TextStyle(color = t.muted, fontSize = 9.5.sp))
                        listOf(0f, 0.26f, 0.48f, 0.74f, 1f).forEach { a ->
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (a == 0f) t.surfaceTonal else t.accent.copy(alpha = a))
                            )
                        }
                        BasicText("多", style = TextStyle(color = t.muted, fontSize = 9.5.sp))
                    }
                }

                AnimatedVisibility(visible = selectedDayKey != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    val dk = selectedDayKey.orEmpty()
                    val du = usageStats.daily[dk] ?: AiDailyUsage()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.surfaceTonal)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicText("$dk · ${du.calls} 次", style = TextStyle(color = t.ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                        BasicText(
                            text = "${du.promptTokens + du.completionTokens} tok · ¥${String.format(Locale.US, "%.4f", du.costCny)} / $${String.format(Locale.US, "%.4f", du.costUsd)}",
                            style = TextStyle(color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    // Provider Add / Edit Dialog (credentials, auto-fetch models, test ping, persisted on Save)
    if (editingProviderId != null) {
        val isNew = editingProviderId == "__new__"
        val existing = if (isNew) {
            AiProviderConfig(
                presetId = "custom_${System.currentTimeMillis()}",
                providerName = "",
                baseUrl = "",
                apiKey = "",
                defaultCurrency = "¥",
                models = emptyList(),
                selectedModel = "",
                maxTokens = 4096,
                enabled = true
            )
        } else {
            draftMap[editingProviderId] ?: current
        }

        var name by remember(editingProviderId) { mutableStateOf(existing.providerName) }
        var baseUrl by remember(editingProviderId) { mutableStateOf(existing.baseUrl) }
        var apiKey by remember(editingProviderId) { mutableStateOf(existing.apiKey) }
        var showKey by remember(editingProviderId) { mutableStateOf(false) }
        var currency by remember(editingProviderId) { mutableStateOf(existing.defaultCurrency) }
        var maxTokStr by remember(editingProviderId) { mutableStateOf(existing.maxTokens.toString()) }
        var enabledFlag by remember(editingProviderId) { mutableStateOf(existing.enabled) }
        var draftModels by remember(editingProviderId) { mutableStateOf(existing.models) }
        var draftEnabledModels by remember(editingProviderId) { mutableStateOf(existing.enabledModels) }
        var draftSelectedModel by remember(editingProviderId) { mutableStateOf(existing.selectedModel) }
        var draftPrices by remember(editingProviderId) { mutableStateOf(existing.prices) }
        var dialogFetching by remember(editingProviderId) { mutableStateOf(false) }
        var dialogTesting by remember(editingProviderId) { mutableStateOf(false) }
        var dialogStatus by remember(editingProviderId) { mutableStateOf<String?>(null) }

        fun buildTempConfig(): AiProviderConfig = existing.copy(
            providerName = name.trim().ifBlank { "自定义服务商" },
            baseUrl = baseUrl.trim(),
            apiKey = apiKey.trim(),
            defaultCurrency = currency,
            maxTokens = maxTokStr.toIntOrNull()?.coerceIn(64, MAX_TOKENS_LIMIT) ?: existing.maxTokens,
            enabled = enabledFlag,
            models = draftModels,
            enabledModels = draftEnabledModels,
            selectedModel = draftSelectedModel,
            prices = draftPrices
        )

        Dialog(onDismissRequest = { editingProviderId = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .vocabSurface(shape = RoundedCornerShape(24.dp), isModal = true)
                    .imePadding()
                    .edgeFadeVertical(topFraction = 0.02f, bottomFraction = 0.06f)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BasicText(if (isNew) "新增服务商" else "编辑服务商", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                AiInputBox(label = "名称", value = name, placeholder = "如：My OneAPI / 硅基流动", onValueChange = { name = it })
                AiInputBox(label = "Base URL", value = baseUrl, placeholder = "https://api.example.com/v1", onValueChange = { baseUrl = it })
                AiInputBox(
                    label = "API Key",
                    value = apiKey,
                    placeholder = "sk-...",
                    isPassword = !showKey,
                    trailingText = if (showKey) "隐藏" else "显示",
                    onTrailingClick = { showKey = !showKey },
                    onValueChange = { apiKey = it }
                )

                // In-dialog Auto-fetch Models & Test Connection
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.accentTonal)
                            .clickable(enabled = !dialogFetching, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                dialogFetching = true
                                dialogStatus = "正在拉取模型列表…"
                                val temp = buildTempConfig()
                                scope.launch {
                                    when (val res = AiConfigStore.fetchModels(temp)) {
                                        is AiFetchResult.Success -> {
                                            val merged = (res.models + draftModels).distinct()
                                            val nextSelected = draftSelectedModel.takeIf { it in merged } ?: merged.firstOrNull().orEmpty()
                                            val nextEnabled = draftEnabledModels.ifEmpty {
                                                if (nextSelected.isNotBlank()) listOf(nextSelected) else emptyList()
                                            }
                                            draftModels = merged
                                            draftSelectedModel = nextSelected
                                            draftEnabledModels = nextEnabled
                                            draftPrices = draftPrices.toMutableMap().apply {
                                                nextEnabled.forEach { m ->
                                                    putIfAbsent(m, AiModelPrice(modelId = m, currency = currency))
                                                }
                                            }
                                            dialogStatus = "已拉取 ${res.models.size} 个模型（${res.latencyMs}ms），点击「保存」生效"
                                        }
                                        is AiFetchResult.Error -> {
                                            dialogStatus = "拉取失败：${res.message}"
                                        }
                                    }
                                    dialogFetching = false
                                }
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(if (dialogFetching) "拉取中…" else "自动拉取模型", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.surfaceTonal)
                            .border(0.8.dp, t.border, RoundedCornerShape(12.dp))
                            .clickable(enabled = !dialogTesting, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                dialogTesting = true
                                dialogStatus = "正在测试连通性…"
                                val temp = buildTempConfig()
                                scope.launch {
                                    when (val res = AiConfigStore.testConnection(temp)) {
                                        is AiPingResult.Success -> dialogStatus = "成功（${res.latencyMs}ms）· ${res.detail}"
                                        is AiPingResult.Error -> dialogStatus = "测试失败：${res.message}"
                                    }
                                    dialogTesting = false
                                }
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(if (dialogTesting) "测试中…" else "测试连通性", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                    }
                }

                if (!dialogStatus.isNullOrBlank()) {
                    BasicText(
                        text = dialogStatus.orEmpty(),
                        style = TextStyle(color = if (dialogStatus!!.contains("失败")) t.again else t.accent, fontSize = 11.5.sp, lineHeight = 16.sp)
                    )
                }

                if (draftModels.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.surfaceTonal)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicText(
                            text = "模型列表：${draftModels.size} 个（默认：${draftSelectedModel.ifBlank { "未选" }}）",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(color = t.inkSecondary, fontSize = 11.5.sp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    Box(modifier = Modifier.weight(1f)) {
                        AiInputBox(label = "Max Tokens (≤128000)", value = maxTokStr, placeholder = "4096", onValueChange = { maxTokStr = it })
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                currency = if (currency == "¥") "$" else "¥"
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        BasicText("货币 $currency", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    BasicText("启用该服务商", style = TextStyle(color = t.inkSecondary, fontSize = 12.5.sp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (enabledFlag) t.accent else t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { enabledFlag = !enabledFlag }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        BasicText(if (enabledFlag) "已启用" else "未启用", maxLines = 1, softWrap = false, style = TextStyle(color = if (enabledFlag) t.onAccent else t.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { editingProviderId = null }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText("取消", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 13.sp)) }
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accent)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                val targetId = existing.presetId
                                val updated = buildTempConfig()
                                val nextMap = draftMap + (targetId to updated)
                                draftMap = nextMap
                                if (isNew) currentId = targetId
                                onUpdateConfigs(nextMap, currentId)
                                onNotify(if (isNew) "已新增服务商：${updated.providerName}" else "已保存修改：${updated.providerName}（${updated.models.size} 模型）")
                                editingProviderId = null
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText("保存", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
                }
            }
        }
    }

    // Delete Provider Confirmation Dialog
    if (deleteConfirmId != null) {
        val targetId = deleteConfirmId!!
        val targetName = draftMap[targetId]?.providerName ?: targetId
        Dialog(onDismissRequest = { deleteConfirmId = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(22.dp), isModal = true).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BasicText("删除服务商？", style = TextStyle(color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                BasicText("确定永久删除「$targetName」及其模型价格配置吗？", style = TextStyle(color = t.muted, fontSize = 13.sp, lineHeight = 19.sp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { deleteConfirmId = null }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText("取消", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 13.sp)) }
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.again)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                val nextMap = draftMap - targetId
                                if (nextMap.isNotEmpty()) {
                                    val nextActive = if (currentId == targetId) nextMap.keys.first() else currentId
                                    draftMap = nextMap
                                    currentId = nextActive
                                    onUpdateConfigs(nextMap, nextActive)
                                    onNotify("已删除服务商：$targetName")
                                }
                                deleteConfirmId = null
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText("确认删除", maxLines = 1, softWrap = false, style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
                }
            }
        }
    }

    // Searchable Multi-Select Model Picker Dialog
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
                    ) { BasicText("取消", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 13.sp)) }
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(t.accent)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                val nextEnabled = tempSelected.toList()
                                val nextDefault = when {
                                    current.selectedModel in tempSelected -> current.selectedModel
                                    nextEnabled.isNotEmpty() -> nextEnabled.first()
                                    else -> ""
                                }
                                val nextPrices = current.prices.toMutableMap().apply {
                                    nextEnabled.forEach { m -> putIfAbsent(m, AiModelPrice(modelId = m, currency = current.defaultCurrency)) }
                                }
                                patchCurrent { it.copy(enabledModels = nextEnabled, selectedModel = nextDefault, prices = nextPrices) }
                                showModelPicker = false
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { BasicText("确认 (${tempSelected.size})", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) }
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
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTrailingClick() }
                )
            }
        }
    }
}
