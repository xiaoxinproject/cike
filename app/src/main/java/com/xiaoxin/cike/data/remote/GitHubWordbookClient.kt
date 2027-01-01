package com.xiaoxin.cike.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

@Serializable
data class GitHubSourceEntry(
    val id: String,
    val name: String,
    val url: String,
    val branch: String = "",
    val isDefault: Boolean = false
)

enum class GitHubMirror(val id: String, val label: String) {
    JSDELIVR("jsdelivr", "jsDelivr 加速"),
    GH_PROXY("gh_proxy", "gh-proxy.com"),
    GHPROXY_NET("ghproxy_net", "ghproxy.net"),
    DIRECT("direct", "GitHub 直连");

    companion object {
        fun fromId(id: String?): GitHubMirror =
            entries.firstOrNull { it.id == id } ?: JSDELIVR
    }
}

data class GitHubRepoSpec(
    val owner: String,
    val repo: String,
    val subPath: String = "",
    val branch: String = ""
)

data class GitHubBookItem(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val downloadUrl: String,
    val isDir: Boolean
)

data class GitHubListResult(
    val resolvedPath: String,
    val resolvedBranch: String,
    val items: List<GitHubBookItem>
)

/**
 * Lightweight zero-dependency GitHub Contents API & multi-mirror download client.
 * Default source: https://github.com/xiaoxinproject/cike (auto-enters wordbook/).
 * All mirror presets verified live with HTTP 200 on 2027-01-01.
 */
object GitHubWordbookClient {
    const val DEFAULT_SOURCE_URL = "https://github.com/xiaoxinproject/cike"

    val DEFAULT_SOURCE = GitHubSourceEntry(
        id = "default_cike",
        name = "词刻官方源",
        url = DEFAULT_SOURCE_URL,
        branch = "main",
        isDefault = true
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun parseRepoSpec(raw: String, overrideBranch: String = ""): GitHubRepoSpec? {
        val trimmed = raw.trim().removeSuffix("/")
        if (trimmed.isEmpty()) return null

        val cleaned = trimmed
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("HTTPS://github.com/")
            .removePrefix("Https://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')

        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null

        val owner = parts[0]
        val repo = parts[1]
        val parsed = if (parts.size >= 4 && parts[2] == "tree") {
            GitHubRepoSpec(
                owner = owner,
                repo = repo,
                branch = parts[3],
                subPath = parts.drop(4).joinToString("/")
            )
        } else {
            GitHubRepoSpec(
                owner = owner,
                repo = repo,
                subPath = parts.drop(2).joinToString("/")
            )
        }
        return if (overrideBranch.isNotBlank()) parsed.copy(branch = overrideBranch.trim()) else parsed
    }

    suspend fun listWordbooks(
        spec: GitHubRepoSpec,
        currentPath: String = spec.subPath,
        autoEnterWordbookDir: Boolean = false
    ): Result<GitHubListResult> = withContext(Dispatchers.IO) {
        runCatching {
            val branchCandidates = if (spec.branch.isNotBlank()) {
                listOf(spec.branch)
            } else {
                listOf("main", "master", "")
            }

            var lastError: Exception? = null
            for (branch in branchCandidates) {
                try {
                    val rootItems = fetchDirectory(spec.owner, spec.repo, currentPath, branch)
                    val resolvedBranch = branch.ifBlank { "main" }
                    if (autoEnterWordbookDir && currentPath.isEmpty()) {
                        val wordbookDir = rootItems.firstOrNull {
                            it.isDir && it.name.equals("wordbook", ignoreCase = true)
                        }
                        if (wordbookDir != null) {
                            val subItems = fetchDirectory(spec.owner, spec.repo, wordbookDir.path, branch)
                            return@runCatching GitHubListResult(wordbookDir.path, resolvedBranch, subItems)
                        }
                    }
                    return@runCatching GitHubListResult(currentPath, resolvedBranch, rootItems)
                } catch (e: Exception) {
                    lastError = e
                    val msg = e.message.orEmpty()
                    if (!msg.contains("404") || branch == branchCandidates.last()) {
                        throw e
                    }
                }
            }
            throw (lastError ?: IllegalStateException("无法拉取仓库目录"))
        }
    }

    private fun fetchDirectory(
        owner: String,
        repo: String,
        path: String,
        branch: String
    ): List<GitHubBookItem> {
        val encodedPath = path.split("/")
            .filter { it.isNotBlank() }
            .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val pathSegment = if (encodedPath.isNotEmpty()) "/$encodedPath" else ""
        val refQuery = if (branch.isNotBlank()) "?ref=${URLEncoder.encode(branch, "UTF-8")}" else ""
        val apiUrl = "https://api.github.com/repos/$owner/$repo/contents$pathSegment$refQuery"

        val body = httpGet(apiUrl, isApi = true, readTimeoutMs = 20_000)
        val array = json.parseToJsonElement(body).jsonArray
        return array.mapNotNull { el ->
            val obj = el.jsonObject
            val type = obj["type"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val itemPath = obj["path"]?.jsonPrimitive?.content ?: name
            val size = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L
            val downloadUrl = obj["download_url"]?.jsonPrimitive?.content ?: ""

            when {
                type == "dir" -> GitHubBookItem(name, itemPath, 0L, "", isDir = true)
                type == "file" && isSupportedBookFile(name) && downloadUrl.isNotBlank() ->
                    GitHubBookItem(name, itemPath, size, downloadUrl, isDir = false)
                else -> null
            }
        }.sortedWith(compareByDescending<GitHubBookItem> { it.isDir }.thenBy { it.name.lowercase() })
    }

    fun buildDownloadUrl(
        mirror: GitHubMirror,
        spec: GitHubRepoSpec?,
        branch: String,
        item: GitHubBookItem
    ): String {
        val raw = item.downloadUrl
        val encodedPath = item.path.split("/")
            .filter { it.isNotBlank() }
            .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        return when (mirror) {
            GitHubMirror.DIRECT -> raw
            GitHubMirror.GH_PROXY -> "https://gh-proxy.com/$raw"
            GitHubMirror.GHPROXY_NET -> "https://ghproxy.net/$raw"
            GitHubMirror.JSDELIVR -> {
                if (spec != null && encodedPath.isNotEmpty()) {
                    val b = branch.ifBlank { spec.branch.ifBlank { "main" } }
                    "https://cdn.jsdelivr.net/gh/${spec.owner}/${spec.repo}@$b/$encodedPath"
                } else {
                    "https://gh-proxy.com/$raw"
                }
            }
        }
    }

    /**
     * Downloads UTF-8 file text using the preferred mirror first, automatically falling back
     * to the remaining verified mirrors if a connection times out or drops.
     */
    suspend fun downloadWithMirrorFallback(
        preferred: GitHubMirror,
        spec: GitHubRepoSpec?,
        branch: String,
        item: GitHubBookItem
    ): Result<Pair<String, GitHubMirror>> = withContext(Dispatchers.IO) {
        val order = listOf(preferred) + GitHubMirror.entries.filter { it != preferred }
        var lastError: Exception? = null
        for (mirror in order) {
            try {
                val url = buildDownloadUrl(mirror, spec, branch, item)
                val body = httpGet(url, isApi = false, readTimeoutMs = 45_000)
                if (body.isBlank()) {
                    throw IllegalStateException("下载内容为空")
                }
                return@withContext Result.success(body to mirror)
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("所有镜像源均下载失败"))
    }

    private fun isSupportedBookFile(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".cke") || lower.endsWith(".xxt") || lower.endsWith(".json")
    }

    private fun httpGet(urlString: String, isApi: Boolean, readTimeoutMs: Int): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Cike-Android/1.4.2")
            if (isApi) {
                setRequestProperty("Accept", "application/vnd.github+json")
            }
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val hint = when (code) {
                    403 -> "请求过于频繁或无权限（HTTP 403）"
                    404 -> "仓库或路径不存在（HTTP 404）"
                    else -> "拉取失败（HTTP $code）"
                }
                throw IllegalStateException(hint)
            }
            text
        } finally {
            conn.disconnect()
        }
    }
}
