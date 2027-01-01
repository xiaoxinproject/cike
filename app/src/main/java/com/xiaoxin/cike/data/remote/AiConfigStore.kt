package com.xiaoxin.cike.data.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

enum class AiProviderPreset(
    val id: String,
    val label: String,
    val defaultBaseUrl: String,
    val defaultCurrency: String,
    val defaultModels: List<String>
) {
    OPENAI("openai", "OpenAI", "https://api.openai.com/v1", "$", listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini")),
    DEEPSEEK("deepseek", "DeepSeek", "https://api.deepseek.com/v1", "¥", listOf("deepseek-chat", "deepseek-reasoner")),
    DASHSCOPE("dashscope", "通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", "¥", listOf("qwen-plus", "qwen-turbo", "qwen-max")),
    ZHIPU("zhipu", "智谱 GLM", "https://open.bigmodel.cn/api/paas/v4", "¥", listOf("glm-4-flash", "glm-4-plus")),
    SILICONFLOW("siliconflow", "硅基流动", "https://api.siliconflow.cn/v1", "¥", listOf("Qwen/Qwen2.5-7B-Instruct", "deepseek-ai/DeepSeek-V3")),
    GEMINI("gemini", "Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "$", listOf("gemini-2.5-flash", "gemini-2.5-pro")),
    CUSTOM("custom", "自定义", "", "¥", emptyList());

    companion object {
        fun fromId(id: String?): AiProviderPreset = entries.firstOrNull { it.id == id } ?: DEEPSEEK
    }
}

@Serializable
data class AiModelPrice(
    val modelId: String,
    val inputPricePer1M: String = "0",
    val outputPricePer1M: String = "0",
    val currency: String = "¥"
)

@Serializable
data class AiProviderConfig(
    val presetId: String = AiProviderPreset.DEEPSEEK.id,
    val providerName: String = AiProviderPreset.DEEPSEEK.label,
    val baseUrl: String = AiProviderPreset.DEEPSEEK.defaultBaseUrl,
    val apiKey: String = "",
    val models: List<String> = AiProviderPreset.DEEPSEEK.defaultModels,
    val selectedModel: String = AiProviderPreset.DEEPSEEK.defaultModels.firstOrNull().orEmpty(),
    val enabledModels: List<String> = emptyList(),
    val prices: Map<String, AiModelPrice> = emptyMap(),
    val temperature: Float = 0.7f,
    val maxTokens: Int = 1024,
    val systemPrompt: String = "你是一位专业的英语词汇助教，擅长词根词缀助记、地道例句和简洁清晰的中文讲解。",
    val defaultCurrency: String = "¥",
    val enabled: Boolean = false
)

sealed class AiFetchResult {
    data class Success(val models: List<String>, val latencyMs: Long) : AiFetchResult()
    data class Error(val message: String) : AiFetchResult()
}

sealed class AiPingResult {
    data class Success(val latencyMs: Long, val detail: String) : AiPingResult()
    data class Error(val message: String) : AiPingResult()
}

class AiConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("cike_ai_config", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun loadAll(): Map<String, AiProviderConfig> {
        val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
        val raw = prefs.getString(KEY_PROVIDERS_JSON, "").orEmpty()
        val parsed = if (raw.isBlank()) {
            emptyMap()
        } else {
            runCatching { json.decodeFromString<Map<String, AiProviderConfig>>(raw) }
                .getOrDefault(emptyMap())
        }
        if (!initialized && parsed.isEmpty()) {
            val defaults = AiProviderPreset.entries.associate { preset ->
                preset.id to defaultConfig(preset)
            }
            prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
            return defaults
        }
        return parsed.ifEmpty {
            AiProviderPreset.entries.associate { preset -> preset.id to defaultConfig(preset) }
        }
    }

    fun loadActivePresetId(): String {
        return prefs.getString(KEY_ACTIVE_PRESET, AiProviderPreset.DEEPSEEK.id)
            ?: AiProviderPreset.DEEPSEEK.id
    }

    fun saveAll(configs: Map<String, AiProviderConfig>, activePresetId: String) {
        val encoded = json.encodeToString(configs)
        prefs.edit()
            .putBoolean(KEY_INITIALIZED, true)
            .putString(KEY_PROVIDERS_JSON, encoded)
            .putString(KEY_ACTIVE_PRESET, activePresetId)
            .apply()
    }

    fun defaultConfig(preset: AiProviderPreset): AiProviderConfig = AiProviderConfig(
        presetId = preset.id,
        providerName = preset.label,
        baseUrl = preset.defaultBaseUrl,
        defaultCurrency = preset.defaultCurrency,
        models = preset.defaultModels,
        selectedModel = preset.defaultModels.firstOrNull().orEmpty(),
        prices = preset.defaultModels.associateWith {
            AiModelPrice(modelId = it, inputPricePer1M = "0", outputPricePer1M = "0", currency = preset.defaultCurrency)
        }
    )

    companion object {
        private const val KEY_PROVIDERS_JSON = "providers_json"
        private const val KEY_ACTIVE_PRESET = "active_preset_id"
        private const val KEY_INITIALIZED = "providers_initialized"

        fun normalizeBaseUrl(raw: String): String {
            return raw.trim().trimEnd('/')
        }

        suspend fun fetchModels(config: AiProviderConfig): AiFetchResult = withContext(Dispatchers.IO) {
            val base = normalizeBaseUrl(config.baseUrl)
            if (base.isBlank()) return@withContext AiFetchResult.Error("请先填写 Base URL")
            val endpoint = if (base.endsWith("/models")) base else "$base/models"
            val startMs = System.currentTimeMillis()
            var conn: HttpURLConnection? = null
            runCatching {
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 9000
                    readTimeout = 12000
                    setRequestProperty("Accept", "application/json")
                    if (config.apiKey.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer ${config.apiKey.trim()}")
                    }
                    setRequestProperty("User-Agent", "Cike-Android-AI")
                }
                val code = conn!!.responseCode
                val latency = System.currentTimeMillis() - startMs
                val stream = if (code in 200..299) conn!!.inputStream else conn!!.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    return@runCatching AiFetchResult.Error("HTTP $code：${body.take(80).ifBlank { "拉取失败" }}")
                }
                val root = Json.parseToJsonElement(body).jsonObject
                val dataArr = root["data"]?.jsonArray ?: root["models"]?.jsonArray
                val list = dataArr
                    ?.mapNotNull { el ->
                        val o = el.jsonObject
                        o["id"]?.jsonPrimitive?.content ?: o["name"]?.jsonPrimitive?.content
                    }
                    ?.map { it.removePrefix("models/") }
                    ?.filter { it.isNotBlank() }
                    ?.distinct()
                    ?.sorted()
                    .orEmpty()
                if (list.isEmpty()) {
                    AiFetchResult.Error("接口返回成功但未包含模型列表")
                } else {
                    AiFetchResult.Success(list, latency)
                }
            }.getOrElse { e ->
                AiFetchResult.Error(e.message?.take(60) ?: "网络请求异常")
            }.also {
                runCatching { conn?.disconnect() }
            }
        }

        suspend fun testConnection(config: AiProviderConfig): AiPingResult = withContext(Dispatchers.IO) {
            val base = normalizeBaseUrl(config.baseUrl)
            if (base.isBlank()) return@withContext AiPingResult.Error("请先填写 Base URL")
            val model = config.selectedModel.trim().ifBlank { config.models.firstOrNull().orEmpty() }
            if (config.apiKey.isBlank()) return@withContext AiPingResult.Error("请先填写 API Key")
            if (model.isBlank()) return@withContext AiPingResult.Error("请先选择或拉取模型")

            val endpoint = "$base/chat/completions"
            val escapedModel = model.replace("\"", "\\\"")
            val payload = """{"model":"$escapedModel","messages":[{"role":"user","content":"ping"}],"max_tokens":5,"temperature":0}"""
            val startMs = System.currentTimeMillis()
            var conn: HttpURLConnection? = null
            runCatching {
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 9000
                    readTimeout = 15000
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer ${config.apiKey.trim()}")
                    setRequestProperty("User-Agent", "Cike-Android-AI")
                }
                conn!!.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(payload) }
                val code = conn!!.responseCode
                val latency = System.currentTimeMillis() - startMs
                val stream = if (code in 200..299) conn!!.inputStream else conn!!.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code in 200..299) {
                    AiPingResult.Success(latency, "连通正常 · $model")
                } else {
                    AiPingResult.Error("HTTP $code：${body.take(80).ifBlank { "鉴权或模型异常" }}")
                }
            }.getOrElse { e ->
                AiPingResult.Error(e.message?.take(60) ?: "连接超时")
            }.also {
                runCatching { conn?.disconnect() }
            }
        }
    }
}
