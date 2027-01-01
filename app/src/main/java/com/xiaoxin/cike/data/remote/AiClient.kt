package com.xiaoxin.cike.data.remote

import android.content.Context
import com.xiaoxin.cike.data.model.WordCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
data class AiDailyUsage(
    val calls: Int = 0,
    val promptTokens: Long = 0L,
    val completionTokens: Long = 0L,
    val costCny: Double = 0.0,
    val costUsd: Double = 0.0
)

@Serializable
data class AiUsageStats(
    val totalCalls: Int = 0,
    val totalPromptTokens: Long = 0L,
    val totalCompletionTokens: Long = 0L,
    val totalCostCny: Double = 0.0,
    val totalCostUsd: Double = 0.0,
    val lastCallModel: String = "",
    val lastCallAtMs: Long = 0L,
    val daily: Map<String, AiDailyUsage> = emptyMap()
)

class AiUsageStore(context: Context) {
    private val prefs = context.getSharedPreferences("cike_ai_usage", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): AiUsageStats {
        val raw = prefs.getString("stats_json", "").orEmpty()
        if (raw.isBlank()) return AiUsageStats()
        return runCatching { json.decodeFromString<AiUsageStats>(raw) }.getOrDefault(AiUsageStats())
    }

    fun record(promptTokens: Int, completionTokens: Int, cost: Double, currency: String, model: String) {
        val prev = load()
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val prevDay = prev.daily[todayKey] ?: AiDailyUsage()
        val updatedDay = prevDay.copy(
            calls = prevDay.calls + 1,
            promptTokens = prevDay.promptTokens + promptTokens.coerceAtLeast(0),
            completionTokens = prevDay.completionTokens + completionTokens.coerceAtLeast(0),
            costCny = if (currency == "¥") prevDay.costCny + cost else prevDay.costCny,
            costUsd = if (currency == "$") prevDay.costUsd + cost else prevDay.costUsd
        )
        val trimmedDaily = (prev.daily + (todayKey to updatedDay)).entries
            .sortedByDescending { it.key }
            .take(90)
            .associate { it.key to it.value }
        val updated = prev.copy(
            totalCalls = prev.totalCalls + 1,
            totalPromptTokens = prev.totalPromptTokens + promptTokens.coerceAtLeast(0),
            totalCompletionTokens = prev.totalCompletionTokens + completionTokens.coerceAtLeast(0),
            totalCostCny = if (currency == "¥") prev.totalCostCny + cost else prev.totalCostCny,
            totalCostUsd = if (currency == "$") prev.totalCostUsd + cost else prev.totalCostUsd,
            lastCallModel = model,
            lastCallAtMs = System.currentTimeMillis(),
            daily = trimmedDaily
        )
        prefs.edit().putString("stats_json", json.encodeToString(updated)).apply()
    }

    fun reset() {
        prefs.edit().remove("stats_json").apply()
    }
}

sealed class AiTextResult {
    data class Success(
        val text: String,
        val promptTokens: Int,
        val completionTokens: Int,
        val cost: Double,
        val currency: String,
        val latencyMs: Long
    ) : AiTextResult()

    data class Error(val message: String) : AiTextResult()
}

data class AiExamplePair(val en: String, val zh: String)
data class AiBatchEnrichResult(val exampleEn: String, val exampleZh: String, val mnemonic: String)
data class AiGeneratedWordItem(
    val word: String,
    val phonetic: String = "",
    val meaning: String = "",
    val exampleEn: String = "",
    val exampleZh: String = "",
    val mnemonic: String = "",
    val chapter: String = "List 1"
)

/**
 * Unified OpenAI-compatible client powering all AI learning features in Cike.
 * Uses only java.net.HttpURLConnection and kotlinx.serialization.json (zero extra deps).
 */
object AiClient {
    private val json = Json { ignoreUnknownKeys = true }

    fun estimateTokens(text: String): Int {
        // Rough blended heuristic for Chinese/English tokens
        return (text.length / 2.6).toInt().coerceAtLeast(1)
    }

    private fun stripThinkTags(raw: String): String {
        var s = raw
        // Remove closed <think>...</think> or <thinking>...</thinking> blocks
        s = s.replace(Regex("(?is)<think>.*?</think>"), "")
        s = s.replace(Regex("(?is)<thinking>.*?</thinking>"), "")
        // If an unclosed <think> tag remains at the start, keep nothing after it
        val openIdx = s.indexOf("<think>", ignoreCase = true)
        if (openIdx >= 0) {
            s = s.substring(0, openIdx)
        }
        return s.trim()
    }

    private fun extractMessageText(element: JsonElement?): String {
        return when (element) {
            is JsonPrimitive -> element.contentOrNull?.trim().orEmpty()
            is JsonArray -> element.mapNotNull { part ->
                val obj = part as? JsonObject ?: return@mapNotNull null
                obj["text"]?.jsonPrimitive?.contentOrNull
            }.joinToString("").trim()
            else -> ""
        }
    }

    private fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        val fenceMatch = Regex("""```(?:json)?\s*([\s\S]*?)\s*```""", RegexOption.IGNORE_CASE).find(trimmed)
        if (fenceMatch != null) return fenceMatch.groupValues[1].trim()
        return trimmed
            .removePrefix("```json").removePrefix("```JSON").removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    private fun parseWordItem(o: JsonObject): AiGeneratedWordItem? {
        val w = o["word"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (w.isBlank()) return null
        return AiGeneratedWordItem(
            word = w,
            phonetic = o["phonetic"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            meaning = o["meaning"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            exampleEn = o["exampleEn"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            exampleZh = o["exampleZh"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            mnemonic = o["mnemonic"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
            chapter = o["chapter"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "List 1" }
        )
    }

    private fun salvageWordItems(text: String): List<AiGeneratedWordItem> {
        val objRegex = Regex("""\{[^{}]*"word"\s*:\s*"[^"]+"[^{}]*\}""")
        return objRegex.findAll(text).mapNotNull { match ->
            runCatching {
                val obj = json.parseToJsonElement(match.value).jsonObject
                parseWordItem(obj)
            }.getOrNull()
        }.toList()
    }

    fun estimateCost(config: AiProviderConfig, promptTokens: Int, completionTokens: Int): Pair<Double, String> {
        val model = config.selectedModel.ifBlank { config.models.firstOrNull().orEmpty() }
        val price = config.prices[model]
        val inRate = price?.inputPricePer1M?.toDoubleOrNull() ?: 0.0
        val outRate = price?.outputPricePer1M?.toDoubleOrNull() ?: 0.0
        val currency = price?.currency ?: AiProviderPreset.fromId(config.presetId).defaultCurrency
        val cost = (promptTokens / 1_000_000.0) * inRate + (completionTokens / 1_000_000.0) * outRate
        return cost to currency
    }

    suspend fun chat(
        config: AiProviderConfig,
        usageStore: AiUsageStore?,
        userPrompt: String,
        systemOverride: String? = null,
        maxTokensOverride: Int? = null
    ): AiTextResult = withContext(Dispatchers.IO) {
        if (!config.enabled) {
            return@withContext AiTextResult.Error("请先在「设置 → AI 模型配置」启用服务商")
        }
        val base = AiConfigStore.normalizeBaseUrl(config.baseUrl)
        val model = config.selectedModel.trim().ifBlank { config.models.firstOrNull().orEmpty() }
        if (base.isBlank() || config.apiKey.isBlank() || model.isBlank()) {
            return@withContext AiTextResult.Error("AI 配置不完整，请检查 Base URL、API Key 和模型")
        }

        val sysPrompt = systemOverride?.takeIf { it.isNotBlank() } ?: config.systemPrompt
        val effectiveMaxTokens = if (maxTokensOverride != null) {
            maxOf(maxTokensOverride, config.maxTokens.coerceAtMost(8192)).coerceIn(64, 128000)
        } else {
            config.maxTokens.coerceIn(64, 128000)
        }
        val reqBody = buildJsonObject {
            put("model", JsonPrimitive(model))
            put("temperature", JsonPrimitive(config.temperature.toDouble().coerceIn(0.0, 2.0)))
            put("max_tokens", JsonPrimitive(effectiveMaxTokens))
            put("messages", buildJsonArray {
                if (sysPrompt.isNotBlank()) {
                    add(buildJsonObject {
                        put("role", JsonPrimitive("system"))
                        put("content", JsonPrimitive(sysPrompt))
                    })
                }
                add(buildJsonObject {
                    put("role", JsonPrimitive("user"))
                    put("content", JsonPrimitive(userPrompt))
                })
            })
        }.toString()

        val startMs = System.currentTimeMillis()
        var conn: HttpURLConnection? = null
        runCatching {
            conn = (URL("$base/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10000
                readTimeout = 90000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer ${config.apiKey.trim()}")
                setRequestProperty("User-Agent", "Cike-Android-AI")
            }
            conn!!.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(reqBody) }
            val code = conn!!.responseCode
            val latency = System.currentTimeMillis() - startMs
            val stream = if (code in 200..299) conn!!.inputStream else conn!!.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                return@runCatching AiTextResult.Error("HTTP $code：${raw.take(80).ifBlank { "请求失败" }}")
            }
            val root = json.parseToJsonElement(raw).jsonObject
            val firstChoice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            val finishReason = firstChoice?.get("finish_reason")?.jsonPrimitive?.contentOrNull.orEmpty()
            val messageObj = firstChoice?.get("message")?.jsonObject
            val rawContent = extractMessageText(messageObj?.get("content"))
            val content = stripThinkTags(rawContent)
            val reasoningContent = extractMessageText(messageObj?.get("reasoning_content"))
            if (content.isBlank()) {
                val hint = when {
                    finishReason == "length" ->
                        "输出已达 Token 上限（未产出正文，可能被思考过程耗尽），请在 AI 设置中调大最大生成 Token"
                    reasoningContent.isNotBlank() ->
                        "模型仅返回了思考过程而未输出正文，请调大最大生成 Token 或换用非推理模型"
                    else ->
                        "模型返回为空"
                }
                return@runCatching AiTextResult.Error(hint)
            }
            val usageObj = root["usage"]?.jsonObject
            val promptTokens = usageObj?.get("prompt_tokens")?.jsonPrimitive?.intOrNull
                ?: estimateTokens(sysPrompt + userPrompt)
            val completionTokens = usageObj?.get("completion_tokens")?.jsonPrimitive?.intOrNull
                ?: estimateTokens(content)
            val (cost, currency) = estimateCost(config, promptTokens, completionTokens)
            usageStore?.record(promptTokens, completionTokens, cost, currency, model)
            AiTextResult.Success(content, promptTokens, completionTokens, cost, currency, latency)
        }.getOrElse { e ->
            AiTextResult.Error(e.message?.take(60) ?: "网络连接异常")
        }.also {
            runCatching { conn?.disconnect() }
        }
    }

    suspend fun generateMnemonic(
        config: AiProviderConfig,
        usageStore: AiUsageStore?,
        card: WordCard
    ): AiTextResult {
        val meaning = card.coreMeanings.joinToString("；").ifBlank { card.explanation.take(60) }
        val prompt = "请为英文单词「${card.word}」（音标：${card.phonetic}，释义：$meaning）生成一条简洁好记的助记（优先词根词缀拆解或谐音联想）。只输出助记本身，控制在 28 个中文字以内，不要前缀'助记：'。"
        return chat(config, usageStore, prompt, maxTokensOverride = 160)
    }

    suspend fun generateExample(
        config: AiProviderConfig,
        usageStore: AiUsageStore?,
        card: WordCard
    ): Result<AiExamplePair> {
        val meaning = card.coreMeanings.joinToString("；").ifBlank { card.explanation.take(60) }
        val prompt = "请为单词「${card.word}」（释义：$meaning）写一条地道且贴近四六级/考研/日常语境的新例句。严格按两行返回：\n第一行：英文例句\n第二行：中文翻译\n不要加任何序号或标签。"
        return when (val res = chat(config, usageStore, prompt, maxTokensOverride = 220)) {
            is AiTextResult.Success -> {
                val lines = res.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                val en = lines.firstOrNull().orEmpty()
                val zh = lines.getOrNull(1).orEmpty()
                if (en.isBlank()) Result.failure(IllegalStateException("例句解析失败"))
                else Result.success(AiExamplePair(en, zh))
            }
            is AiTextResult.Error -> Result.failure(IllegalStateException(res.message))
        }
    }

    suspend fun generateConfusionContrast(
        config: AiProviderConfig,
        usageStore: AiUsageStore?,
        card: WordCard,
        otherWord: String?
    ): AiTextResult {
        val meaning = card.coreMeanings.joinToString("；").ifBlank { card.explanation.take(40) }
        val prompt = if (!otherWord.isNullOrBlank()) {
            "请用 2 句话简洁对比易混词「${card.word}」（$meaning）与「$otherWord」在词义、用法或拼写上的关键区别。"
        } else {
            "请指出「${card.word}」（$meaning）最容易混淆的 1 个近义词或形近词，并用 2 句话说明区别。"
        }
        return chat(config, usageStore, prompt, maxTokensOverride = 220)
    }

    suspend fun generateSpellingHint(
        config: AiProviderConfig,
        usageStore: AiUsageStore?,
        card: WordCard,
        wrongAttempt: String,
        freqChars: String
    ): AiTextResult {
        val prompt = "用户正在拼写中文释义为「${card.coreMeanings.joinToString("；").ifBlank { card.explanation.take(40) }}」的单词（音标 ${card.phonetic}），刚误拼为「$wrongAttempt」（历史易错字母：$freqChars）。请用 1 句简短的中文提示其拼写规律或音节切分锚点，**不要直接写出完整目标单词**。"
        return chat(config, usageStore, prompt, maxTokensOverride = 160)
    }

    suspend fun generateStoryFromWords(
        config: AiProviderConfig,
        usageStore: AiUsageStore?,
        cards: List<WordCard>
    ): AiTextResult {
        val listStr = cards.take(10).joinToString("；") { "${it.word}(${it.coreMeanings.firstOrNull() ?: ""})" }
        val prompt = "请用以下单词串成一篇约 110 词、自然有趣的英文短文，并用 **加粗** 标出这些目标词，随后空一行附上流畅中文译文：\n$listStr"
        return chat(config, usageStore, prompt, maxTokensOverride = 2048)
    }

    suspend fun critiqueSentence(
        config: AiProviderConfig,
        usageStore: AiUsageStore?,
        word: String,
        meaning: String,
        userSentence: String
    ): AiTextResult {
        val prompt = "目标词：「$word」（$meaning）\n用户造句：「$userSentence」\n请按以下 3 行简明点评：\n1. 准确度：（准确/小瑕疵/有误 + 一句话原因）\n2. 地道改写：（一句英文改写）\n3. 建议：（不超过 25 字）"
        return chat(config, usageStore, prompt, maxTokensOverride = 300)
    }

    suspend fun enrichCardFields(
        config: AiProviderConfig,
        usageStore: AiUsageStore?,
        card: WordCard
    ): Result<AiBatchEnrichResult> {
        val meaning = card.coreMeanings.joinToString("；").ifBlank { card.explanation.take(60) }
        val prompt = "请为单词「${card.word}」（释义：$meaning）补充字段，严格返回 3 行：\n第一行：一条地道英文例句\n第二行：例句中文翻译\n第三行：简短助记（25字以内，不要'助记：'前缀）"
        return when (val res = chat(config, usageStore, prompt, maxTokensOverride = 260)) {
            is AiTextResult.Success -> {
                val lines = res.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                val exEn = lines.getOrNull(0).orEmpty()
                val exZh = lines.getOrNull(1).orEmpty()
                val mn = lines.getOrNull(2).orEmpty().removePrefix("助记：").removePrefix("助记:")
                Result.success(AiBatchEnrichResult(exEn, exZh, mn))
            }
            is AiTextResult.Error -> Result.failure(IllegalStateException(res.message))
        }
    }

    suspend fun generateWordbookJson(
        config: AiProviderConfig,
        usageStore: AiUsageStore?,
        topic: String,
        count: Int,
        level: String
    ): Result<List<AiGeneratedWordItem>> {
        val prompt = """请围绕主题「$topic」（难度/场景：$level）生成 $count 个高质量英文单词，严格只输出 JSON 数组，不要包含 markdown 代码块或其他文字。格式如下：
[{"word":"example","phonetic":"/ɪɡˈzæmpəl/","meaning":"n. 例子","exampleEn":"This is an example.","exampleZh":"这是一个例子。","mnemonic":"词根联想","chapter":"List 1"}]"""
        return when (val res = chat(config, usageStore, prompt, maxTokensOverride = (count * 240).coerceIn(2048, 8192))) {
            is AiTextResult.Success -> {
                val stripped = stripCodeFences(stripThinkTags(res.text))
                // 1) Try direct JSON object wrapper (e.g. {"words": [...]}) or array
                val directList = runCatching {
                    when (val parsed = json.parseToJsonElement(stripped)) {
                        is JsonArray -> parsed.mapNotNull { (it as? JsonObject)?.let(::parseWordItem) }
                        is JsonObject -> {
                            val arr = listOf("words", "items", "data", "vocabulary", "list")
                                .firstNotNullOfOrNull { key -> parsed[key] as? JsonArray }
                                ?: parsed.values.firstOrNull { it is JsonArray } as? JsonArray
                            arr?.mapNotNull { (it as? JsonObject)?.let(::parseWordItem) }.orEmpty()
                        }
                        else -> emptyList()
                    }
                }.getOrNull().orEmpty()
                if (directList.isNotEmpty()) return Result.success(directList)

                // 2) Try slicing between first '[' and last ']'
                val startIdx = stripped.indexOf('[')
                val endIdx = stripped.lastIndexOf(']')
                if (startIdx >= 0 && endIdx > startIdx) {
                    val slice = stripped.substring(startIdx, endIdx + 1)
                    val slicedList = runCatching {
                        json.parseToJsonElement(slice).jsonArray
                            .mapNotNull { (it as? JsonObject)?.let(::parseWordItem) }
                    }.getOrNull().orEmpty()
                    if (slicedList.isNotEmpty()) return Result.success(slicedList)
                }

                // 3) Fallback: salvage complete word objects even if the array was truncated
                val salvaged = salvageWordItems(stripped)
                if (salvaged.isNotEmpty()) return Result.success(salvaged)

                val preview = stripped.replace('\n', ' ').take(48)
                val msg = if (preview.isBlank()) {
                    "AI 返回的词书为空，请检查模型或调大最大生成 Token"
                } else {
                    "AI 返回的词书不是有效 JSON 数组（片段：$preview…）"
                }
                Result.failure(IllegalStateException(msg))
            }
            is AiTextResult.Error -> Result.failure(IllegalStateException(res.message))
        }
    }
}
