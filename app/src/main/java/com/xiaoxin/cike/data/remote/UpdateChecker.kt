package com.xiaoxin.cike.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val hasUpdate: Boolean,
    val releaseName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val sourceLabel: String
)

sealed class UpdateCheckResult {
    data class Success(val info: UpdateInfo) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Checks GitHub Releases (xiaoxinproject/cike) with mirror fallback for domestic connectivity.
 */
object UpdateChecker {
    private const val OWNER = "xiaoxinproject"
    private const val REPO = "cike"
    private const val API_URL = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    private const val WEB_RELEASES = "https://github.com/$OWNER/$REPO/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(
        currentVersion: String,
        preferredMirror: GitHubMirror
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val candidates = buildList {
            // Try preferred mirror for GitHub API if it is a proxy mirror
            when (preferredMirror) {
                GitHubMirror.GH_PROXY -> add("gh-proxy.com" to "https://gh-proxy.com/$API_URL")
                GitHubMirror.GHPROXY_NET -> add("ghproxy.net" to "https://ghproxy.net/$API_URL")
                else -> {}
            }
            add("GitHub 官方源" to API_URL)
            if (preferredMirror != GitHubMirror.GH_PROXY) {
                add("gh-proxy.com 镜像" to "https://gh-proxy.com/$API_URL")
            }
            if (preferredMirror != GitHubMirror.GHPROXY_NET) {
                add("ghproxy.net 镜像" to "https://ghproxy.net/$API_URL")
            }
        }

        var lastError = "无法连接到更新服务器"
        for ((label, url) in candidates) {
            val body = httpGet(url)
            if (body != null) {
                val parsed = parseRelease(body, currentVersion, preferredMirror, label)
                if (parsed != null) {
                    return@withContext UpdateCheckResult.Success(parsed)
                } else if (body.contains("\"Not Found\"") || body.contains("message")) {
                    // Repo exists but no release published yet
                    return@withContext UpdateCheckResult.Success(
                        UpdateInfo(
                            currentVersion = currentVersion,
                            latestVersion = currentVersion,
                            hasUpdate = false,
                            releaseName = "暂无正式 Release",
                            releaseNotes = "当前仓库尚未发布 Release 安装包，你已是最新本地版本 v$currentVersion。",
                            htmlUrl = WEB_RELEASES,
                            apkDownloadUrl = null,
                            sourceLabel = label
                        )
                    )
                }
            } else {
                lastError = "$label 连接超时或不可达"
            }
        }
        UpdateCheckResult.Error(lastError)
    }

    private fun parseRelease(
        raw: String,
        currentVersion: String,
        mirror: GitHubMirror,
        sourceLabel: String
    ): UpdateInfo? {
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            val tag = obj["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (tag.isBlank()) return@runCatching null
            val latest = tag.removePrefix("v").removePrefix("V")
            val name = obj["name"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "v$latest" }
            val notes = obj["body"]?.jsonPrimitive?.content?.trim().orEmpty()
                .ifBlank { "暂无更新说明" }
            val htmlUrl = obj["html_url"]?.jsonPrimitive?.content?.trim().orEmpty()
                .ifBlank { WEB_RELEASES }

            val rawApkUrl = obj["assets"]?.jsonArray
                ?.mapNotNull { it.jsonObject }
                ?.firstOrNull {
                    val n = it["name"]?.jsonPrimitive?.content.orEmpty().lowercase()
                    n.endsWith(".apk")
                }
                ?.get("browser_download_url")
                ?.jsonPrimitive?.content?.trim()

            val mirroredApkUrl = rawApkUrl?.let { apk ->
                when (mirror) {
                    GitHubMirror.GH_PROXY -> "https://gh-proxy.com/$apk"
                    GitHubMirror.GHPROXY_NET -> "https://ghproxy.net/$apk"
                    GitHubMirror.JSDELIVR -> "https://gh-proxy.com/$apk"
                    GitHubMirror.DIRECT -> apk
                }
            }

            UpdateInfo(
                currentVersion = currentVersion,
                latestVersion = latest,
                hasUpdate = isNewerVersion(latest, currentVersion),
                releaseName = name,
                releaseNotes = notes,
                htmlUrl = htmlUrl,
                apkDownloadUrl = mirroredApkUrl,
                sourceLabel = sourceLabel
            )
        }.getOrNull()
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val lParts = latest.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val cParts = current.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val len = maxOf(lParts.size, cParts.size)
        for (i in 0 until len) {
            val l = lParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun httpGet(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return runCatching {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 9000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Cike-Android-Updater")
            }
            val code = conn!!.responseCode
            if (code in 200..299 || code == 404) {
                val stream = if (code in 200..299) conn!!.inputStream else conn!!.errorStream
                stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            } else {
                null
            }
        }.getOrNull().also {
            runCatching { conn?.disconnect() }
        }
    }
}
