package com.xiaoxin.cike.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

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
    val items: List<GitHubBookItem>
)

/**
 * Lightweight zero-dependency GitHub Contents API client for pulling .cke / .xxt / .json wordbooks.
 * Automatically detects and enters a top-level "wordbook" folder when querying a repository root.
 */
object GitHubWordbookClient {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseRepoSpec(raw: String): GitHubRepoSpec? {
        val trimmed = raw.trim().removeSuffix("/")
        if (trimmed.isEmpty()) return null

        val cleaned = trimmed
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')

        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null

        val owner = parts[0]
        val repo = parts[1]
        return if (parts.size >= 4 && parts[2] == "tree") {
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
                listOf("", "main", "master")
            }

            var lastError: Exception? = null
            for (branch in branchCandidates) {
                try {
                    val rootItems = fetchDirectory(spec.owner, spec.repo, currentPath, branch)
                    if (autoEnterWordbookDir && currentPath.isEmpty()) {
                        val wordbookDir = rootItems.firstOrNull {
                            it.isDir && it.name.equals("wordbook", ignoreCase = true)
                        }
                        if (wordbookDir != null) {
                            val subItems = fetchDirectory(spec.owner, spec.repo, wordbookDir.path, branch)
                            return@runCatching GitHubListResult(wordbookDir.path, subItems)
                        }
                    }
                    return@runCatching GitHubListResult(currentPath, rootItems)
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

        val body = httpGet(apiUrl, isApi = true)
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

    suspend fun downloadText(downloadUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            httpGet(downloadUrl, isApi = false)
        }
    }

    private fun isSupportedBookFile(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".cke") || lower.endsWith(".xxt") || lower.endsWith(".json")
    }

    private fun httpGet(urlString: String, isApi: Boolean): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Cike-Android/1.4")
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
