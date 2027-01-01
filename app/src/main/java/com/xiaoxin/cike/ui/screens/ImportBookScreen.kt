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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.remote.AiClient
import com.xiaoxin.cike.data.remote.AiGeneratedWordItem
import com.xiaoxin.cike.data.remote.AiProviderConfig
import com.xiaoxin.cike.data.remote.AiUsageStore
import com.xiaoxin.cike.data.remote.GitHubBookItem
import com.xiaoxin.cike.data.remote.GitHubMirror
import com.xiaoxin.cike.data.remote.GitHubRepoSpec
import com.xiaoxin.cike.data.remote.GitHubSourceEntry
import com.xiaoxin.cike.data.remote.GitHubWordbookClient
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeHorizontal
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.launch
import java.util.Locale

private enum class ImportSourceMode { LOCAL, GITHUB, AI, ARTICLE }

private val ENGLISH_STOPWORDS = setOf(
    "this", "that", "with", "from", "they", "them", "their", "there", "where", "which",
    "what", "when", "while", "will", "would", "could", "should", "have", "been", "were",
    "also", "into", "than", "then", "some", "more", "most", "very", "just", "like",
    "make", "made", "many", "much", "only", "other", "over", "such", "take", "time",
    "your", "about", "after", "before", "because", "between", "both", "during", "each",
    "even", "first", "good", "great", "here", "high", "however", "just", "know", "last",
    "long", "look", "need", "next", "part", "people", "place", "same", "show", "since",
    "still", "system", "through", "under", "used", "using", "want", "well", "work", "year",
    "years", "does", "did", "done", "being", "both", "can", "cannot", "dont", "these", "those"
)

private fun extractCandidateWords(article: String, knownWords: Set<String>): List<String> {
    val rx = Regex("\\b[A-Za-z]{4,20}\\b")
    val knownLower = knownWords.map { it.lowercase() }.toSet()
    return rx.findAll(article)
        .map { it.value.lowercase() }
        .filter { it !in ENGLISH_STOPWORDS && it !in knownLower }
        .distinct()
        .take(60)
        .toList()
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}

/**
 * Secondary screen for importing wordbooks:
 * - Local file import (.cke / .xxt / .json / xxtk-bundle)
 * - GitHub multi-source manager (default: https://github.com/xiaoxinproject/cike)
 *   with verified mirror acceleration and selective / batch import.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportBookScreen(
    sources: List<GitHubSourceEntry>,
    activeSourceId: String,
    selectedMirror: GitHubMirror,
    onSelectSource: (String) -> Unit,
    onAddSource: (name: String, url: String, branch: String) -> Unit,
    onDeleteSource: (String) -> Unit,
    onSelectMirror: (GitHubMirror) -> Unit,
    onPickLocalFile: () -> Unit,
    aiConfig: AiProviderConfig = AiProviderConfig(),
    aiUsageStore: AiUsageStore? = null,
    knownWords: Set<String> = emptySet(),
    onImportGeneratedBook: (title: String, items: List<AiGeneratedWordItem>, onDone: (Int) -> Unit) -> Unit = { _, _, cb -> cb(0) },
    onImportRawText: (rawText: String, onDone: (Int) -> Unit) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val scope = rememberCoroutineScope()

    val effectiveSources = remember(sources) {
        sources.ifEmpty { listOf(GitHubWordbookClient.DEFAULT_SOURCE) }
    }
    val activeSource = effectiveSources.firstOrNull { it.id == activeSourceId } ?: effectiveSources.first()

    var mode by remember { mutableStateOf(ImportSourceMode.GITHUB) }
    var showAddForm by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }
    var newBranch by remember { mutableStateOf("") }

    var activeSpec by remember { mutableStateOf<GitHubRepoSpec?>(null) }
    var resolvedBranch by remember { mutableStateOf("main") }
    var currentPath by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<GitHubBookItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var importingPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var importedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var articleTitle by remember { mutableStateOf("") }
    var articleText by remember { mutableStateOf("") }
    var extracted by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedWords by remember { mutableStateOf<Set<String>>(emptySet()) }
    var enriching by remember { mutableStateOf(false) }
    var articleStatus by remember { mutableStateOf<String?>(null) }

    fun fetchPath(spec: GitHubRepoSpec, targetPath: String, autoEnterWordbook: Boolean = false) {
        loading = true
        errorMessage = null
        selectedPaths = emptySet()
        scope.launch {
            val res = GitHubWordbookClient.listWordbooks(
                spec = spec,
                currentPath = targetPath,
                autoEnterWordbookDir = autoEnterWordbook
            )
            loading = false
            res.onSuccess { result ->
                activeSpec = spec
                resolvedBranch = result.resolvedBranch
                currentPath = result.resolvedPath
                items = result.items
                if (result.items.isEmpty()) {
                    errorMessage = "当前目录未找到 .cke / .xxt / .json 词书文件"
                }
            }.onFailure { err ->
                items = emptyList()
                errorMessage = err.message ?: "拉取失败，请检查网络或仓库地址"
            }
        }
    }

    fun fetchActiveSource() {
        val parsed = GitHubWordbookClient.parseRepoSpec(activeSource.url, activeSource.branch)
        if (parsed == null) {
            errorMessage = "当前源地址无效：${activeSource.url}"
            return
        }
        fetchPath(parsed, parsed.subPath, autoEnterWordbook = parsed.subPath.isEmpty())
    }

    LaunchedEffect(mode, activeSource.id, activeSource.url) {
        if (mode == ImportSourceMode.GITHUB) {
            fetchActiveSource()
        }
    }

    fun importItem(item: GitHubBookItem) {
        if (item.path in importingPaths) return
        importingPaths = importingPaths + item.path
        scope.launch {
            val dl = GitHubWordbookClient.downloadWithMirrorFallback(
                preferred = selectedMirror,
                spec = activeSpec,
                branch = resolvedBranch,
                item = item
            )
            dl.onSuccess { (text, usedMirror) ->
                onImportRawText(text) { count ->
                    importingPaths = importingPaths - item.path
                    if (count > 0) {
                        importedPaths = importedPaths + item.path
                        selectedPaths = selectedPaths - item.path
                        if (usedMirror != selectedMirror) {
                            onNotify("已自动切换 ${usedMirror.label} 完成下载")
                        }
                    }
                }
            }.onFailure { err ->
                importingPaths = importingPaths - item.path
                onNotify(err.message ?: "下载失败")
            }
        }
    }

    fun importSelected() {
        val targets = items.filter { !it.isDir && it.path in selectedPaths }
        if (targets.isEmpty()) return
        targets.forEach { importItem(it) }
    }

    BackHandler {
        val spec = activeSpec
        when {
            showAddForm -> showAddForm = false
            mode == ImportSourceMode.GITHUB && spec != null && currentPath.isNotEmpty() -> {
                val parent = currentPath.substringBeforeLast('/', "")
                fetchPath(spec, parent)
            }
            else -> onBack()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header bar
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
                BasicText(
                    text = "← 返回",
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                )
            }
            BasicText(
                text = "导入词书",
                maxLines = 1,
                softWrap = false,
                style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.size(width = 64.dp, height = 1.dp))
        }

        // Source mode selector: GitHub Repo / Local / AI Generate / Article Extract
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .edgeFadeHorizontal(leftFraction = 0.02f, rightFraction = 0.06f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ImportModeCard(
                title = "仓库获取",
                subtitle = "多源镜像",
                selected = mode == ImportSourceMode.GITHUB,
                onClick = { mode = ImportSourceMode.GITHUB }
            )
            ImportModeCard(
                title = "本地导入",
                subtitle = ".cke 文件",
                selected = mode == ImportSourceMode.LOCAL,
                onClick = { mode = ImportSourceMode.LOCAL }
            )
            ImportModeCard(
                title = "AI 生成",
                subtitle = "主题定制",
                selected = mode == ImportSourceMode.AI,
                onClick = { mode = ImportSourceMode.AI }
            )
            ImportModeCard(
                title = "文章提词",
                subtitle = "贴文建书",
                selected = mode == ImportSourceMode.ARTICLE,
                onClick = { mode = ImportSourceMode.ARTICLE }
            )
        }

        if (mode == ImportSourceMode.ARTICLE) {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .edgeFadeVertical(topFraction = 0.02f, bottomFraction = 0.06f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .vocabSurface(shape = RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BasicText("贴文章逆向提词", style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold))
                    BasicText("粘贴英文文章或摘要，自动过滤停用词与已掌握/已斩词，一键生成专属 .cke 词书。", style = TextStyle(color = t.muted, fontSize = 12.5.sp, lineHeight = 18.sp))
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal).padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        BasicTextField(
                            value = articleTitle,
                            onValueChange = { articleTitle = it },
                            singleLine = true,
                            textStyle = TextStyle(color = t.ink, fontSize = 13.5.sp),
                            cursorBrush = SolidColor(t.accent),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (articleTitle.isEmpty()) BasicText("词书名称（如：经济学人阅读生词）", style = TextStyle(color = t.muted, fontSize = 12.5.sp))
                                inner()
                            }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.surfaceTonal)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        BasicTextField(
                            value = articleText,
                            onValueChange = { articleText = it },
                            textStyle = TextStyle(color = t.ink, fontSize = 13.sp, lineHeight = 19.sp),
                            cursorBrush = SolidColor(t.accent),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (articleText.isEmpty()) BasicText("在这里粘贴英文段落或摘要…", style = TextStyle(color = t.muted, fontSize = 12.5.sp))
                                inner()
                            }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(t.accentTonal)
                            .border(0.8.dp, t.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable(enabled = articleText.isNotBlank(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                val list = extractCandidateWords(articleText, knownWords)
                                extracted = list
                                selectedWords = list.toSet()
                                articleStatus = if (list.isEmpty()) "未发现新的候选生词（已自动排除常见词与已掌握词）" else "已提取 ${list.size} 个候选生词（点击标签可取消勾选）"
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText("提取生词", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                    }
                }

                if (extracted.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .vocabSurface(shape = RoundedCornerShape(22.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            BasicText("已选 ${selectedWords.size} / ${extracted.size} 词", style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                            BasicText(
                                text = if (selectedWords.size == extracted.size) "全不选" else "全选",
                                style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    selectedWords = if (selectedWords.size == extracted.size) emptySet() else extracted.toSet()
                                }
                            )
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            extracted.forEach { w ->
                                val sel = w in selectedWords
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (sel) t.accent else t.surfaceTonal)
                                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                            selectedWords = if (sel) selectedWords - w else selectedWords + w
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    BasicText(w, maxLines = 1, softWrap = false, style = TextStyle(color = if (sel) t.onAccent else t.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                                }
                            }
                        }

                        if (!articleStatus.isNullOrBlank()) {
                            BasicText(articleStatus.orEmpty(), style = TextStyle(color = if (articleStatus!!.startsWith("失败")) t.again else t.muted, fontSize = 12.sp, lineHeight = 17.sp))
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(t.surfaceTonal)
                                    .clickable(enabled = !enriching && selectedWords.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        val words = selectedWords.toList()
                                        val titleStr = articleTitle.trim().ifBlank { "文章生词 ${words.size}词" }
                                        val items = words.map { AiGeneratedWordItem(word = it, meaning = "待补全释义") }
                                        onImportGeneratedBook(titleStr, items) { saved ->
                                            articleStatus = if (saved > 0) "已保存 $saved 词为本地 .cke 词书" else "失败：写入异常"
                                            if (saved > 0) onNotify("已生成词书：$titleStr")
                                        }
                                    }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                BasicText("直接建书", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold))
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1.2f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(t.accent)
                                    .clickable(enabled = !enriching && selectedWords.isNotEmpty(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        val words = selectedWords.take(30)
                                        val titleStr = articleTitle.trim().ifBlank { "文章精读生词" }
                                        enriching = true
                                        articleStatus = "正在调用 AI 补全 ${words.size} 个单词的音标、释义与例句…"
                                        scope.launch {
                                            val topicPrompt = "严格围绕以下英文单词列表逐词补全音标、中文释义、例句和助记，不要增删单词：${words.joinToString(", ")}"
                                            val res = AiClient.generateWordbookJson(aiConfig, aiUsageStore, topicPrompt, words.size, "文章精读")
                                            res.onSuccess { list ->
                                                onImportGeneratedBook(titleStr, list) { saved ->
                                                    enriching = false
                                                    articleStatus = if (saved > 0) "已 AI 补全并保存 $saved 词为 .cke 词书" else "失败：写入异常"
                                                }
                                            }.onFailure { err ->
                                                enriching = false
                                                articleStatus = "失败：${err.message ?: "请检查 AI 配置"}"
                                            }
                                        }
                                    }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                BasicText(if (enriching) "补全中…" else "AI 补全并建书", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                } else if (!articleStatus.isNullOrBlank()) {
                    BasicText(articleStatus.orEmpty(), style = TextStyle(color = t.muted, fontSize = 12.5.sp))
                }
                Spacer(Modifier.height(12.dp))
            }
        } else if (mode == ImportSourceMode.AI) {
            var topic by remember { mutableStateOf("") }
            var level by remember { mutableStateOf("四六级") }
            var count by remember { mutableStateOf(20) }
            var generating by remember { mutableStateOf(false) }
            var genStatus by remember { mutableStateOf<String?>(null) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(24.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BasicText("AI 生成专属 .cke 词书", style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold))
                BasicText("输入主题后将自动生成带音标、释义、例句和助记的词书，并保存 .cke 副本到本地。", style = TextStyle(color = t.muted, fontSize = 12.5.sp, lineHeight = 18.sp))
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal).padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    BasicTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        singleLine = true,
                        textStyle = TextStyle(color = t.ink, fontSize = 14.sp),
                        cursorBrush = SolidColor(t.accent),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (topic.isEmpty()) BasicText("如：陶瓷工艺英语、计算机论文高频动词", style = TextStyle(color = t.muted, fontSize = 13.sp))
                            inner()
                        }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("四六级", "考研", "雅思", "日常口语").forEach { lv ->
                        val sel = level == lv
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(999.dp))
                                .background(if (sel) t.accent else t.surfaceTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { level = lv }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText(lv, maxLines = 1, softWrap = false, style = TextStyle(color = if (sel) t.onAccent else t.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 20, 30).forEach { c ->
                        val sel = count == c
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(999.dp))
                                .background(if (sel) t.accentTonal else t.surfaceTonal)
                                .border(0.8.dp, if (sel) t.accent else t.border, RoundedCornerShape(999.dp))
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { count = c }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText("$c 词", maxLines = 1, softWrap = false, style = TextStyle(color = if (sel) t.accent else t.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
                        }
                    }
                }
                if (!genStatus.isNullOrBlank()) {
                    BasicText(genStatus!!, style = TextStyle(color = if (genStatus!!.startsWith("失败")) t.again else t.accent, fontSize = 12.sp, lineHeight = 17.sp))
                }
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(t.accent)
                        .clickable(enabled = !generating && topic.isNotBlank(), interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            generating = true
                            genStatus = "正在调用 AI 生成 $count 个词条，请稍候…"
                            scope.launch {
                                val res = AiClient.generateWordbookJson(aiConfig, aiUsageStore, topic.trim(), count, level)
                                res.onSuccess { list ->
                                    onImportGeneratedBook("${topic.trim()} · $level", list) { saved ->
                                        generating = false
                                        genStatus = if (saved > 0) "已生成并保存 $saved 词到本地 .cke 词书" else "失败：写入本地数据库异常"
                                    }
                                }.onFailure { err ->
                                    generating = false
                                    genStatus = "失败：${err.message ?: "请检查 AI 配置"}"
                                }
                            }
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(if (generating) "生成中…" else "开始生成词书", style = TextStyle(color = t.onAccent, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold))
                }
            }
        } else if (mode == ImportSourceMode.LOCAL) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(24.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BasicText(
                    text = "本地文件导入",
                    style = TextStyle(color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                )
                BasicText(
                    text = "支持 .cke、.xxt、.json 与多词书合集，导入后将同时写入数据库与本地离线存储。",
                    style = TextStyle(color = t.muted, fontSize = 13.sp, lineHeight = 20.sp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.accent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            onPickLocalFile()
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = "选择本地文件",
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(color = t.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        } else {
            // Multi-source selector card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = "词书源",
                        style = TextStyle(color = t.inkSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!activeSource.isDefault) {
                            BasicText(
                                text = "删除当前源",
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(color = t.again, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    onDeleteSource(activeSource.id)
                                }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(t.accentTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    showAddForm = !showAddForm
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            BasicText(
                                text = if (showAddForm) "收起" else "+ 添加源",
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }

                // Source chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .edgeFadeHorizontal(leftFraction = 0.05f, rightFraction = 0.08f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    effectiveSources.forEach { src ->
                        val sel = src.id == activeSource.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) t.accent else t.surfaceTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    if (sel) fetchActiveSource() else onSelectSource(src.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            BasicText(
                                text = src.name,
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(
                                    color = if (sel) t.onAccent else t.ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }

                if (showAddForm) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(t.surfaceTonal)
                                .padding(horizontal = 11.dp, vertical = 8.dp)
                        ) {
                            BasicTextField(
                                value = newName,
                                onValueChange = { newName = it },
                                singleLine = true,
                                textStyle = TextStyle(color = t.ink, fontSize = 13.sp),
                                cursorBrush = SolidColor(t.accent),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    if (newName.isEmpty()) BasicText("源名称（例如：我的词库）", style = TextStyle(color = t.muted, fontSize = 12.5.sp))
                                    inner()
                                }
                            )
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(t.surfaceTonal)
                                .padding(horizontal = 11.dp, vertical = 8.dp)
                        ) {
                            BasicTextField(
                                value = newUrl,
                                onValueChange = { newUrl = it },
                                singleLine = true,
                                textStyle = TextStyle(color = t.ink, fontSize = 13.sp),
                                cursorBrush = SolidColor(t.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    val parsed = GitHubWordbookClient.parseRepoSpec(newUrl, newBranch)
                                    if (parsed != null) {
                                        onAddSource(newName.trim().ifBlank { parsed.repo }, newUrl.trim(), newBranch.trim())
                                        newName = ""; newUrl = ""; newBranch = ""; showAddForm = false
                                    } else {
                                        onNotify("仓库地址格式不正确")
                                    }
                                }),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    if (newUrl.isEmpty()) BasicText("owner/repo 或 GitHub 完整链接", style = TextStyle(color = t.muted, fontSize = 12.5.sp))
                                    inner()
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(t.surfaceTonal)
                                    .padding(horizontal = 11.dp, vertical = 8.dp)
                            ) {
                                BasicTextField(
                                    value = newBranch,
                                    onValueChange = { newBranch = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = t.ink, fontSize = 12.5.sp),
                                    cursorBrush = SolidColor(t.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { inner ->
                                        if (newBranch.isEmpty()) BasicText("分支（默认 main）", style = TextStyle(color = t.muted, fontSize = 12.sp))
                                        inner()
                                    }
                                )
                            }
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(t.accent)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        val parsed = GitHubWordbookClient.parseRepoSpec(newUrl, newBranch)
                                        if (parsed != null) {
                                            onAddSource(newName.trim().ifBlank { parsed.repo }, newUrl.trim(), newBranch.trim())
                                            newName = ""; newUrl = ""; newBranch = ""; showAddForm = false
                                        } else {
                                            onNotify("仓库地址格式不正确")
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                BasicText("保存源", maxLines = 1, softWrap = false, style = TextStyle(color = t.onAccent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }

                // Verified mirror acceleration selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText("下载加速", style = TextStyle(color = t.muted, fontSize = 11.5.sp))
                    Row(
                        modifier = Modifier
                            .edgeFadeHorizontal(leftFraction = 0.04f, rightFraction = 0.06f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        GitHubMirror.entries.forEach { m ->
                            val sel = selectedMirror == m
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (sel) t.accentTonal else Color.Transparent)
                                    .border(0.8.dp, if (sel) t.accent else t.border, RoundedCornerShape(999.dp))
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        onSelectMirror(m)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                BasicText(
                                    text = m.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = TextStyle(
                                        color = if (sel) t.accent else t.muted,
                                        fontSize = 11.sp,
                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }
                }

                // Active repo url + refresh button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val spec = activeSpec
                    val crumb = if (spec != null) {
                        if (currentPath.isEmpty()) "${spec.owner}/${spec.repo}" else "${spec.owner}/${spec.repo}/$currentPath"
                    } else {
                        activeSource.url
                    }
                    BasicText(
                        text = crumb,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(color = t.muted, fontSize = 11.5.sp),
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (spec != null && currentPath.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(t.surfaceTonal)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        fetchPath(spec, currentPath.substringBeforeLast('/', ""))
                                    }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                BasicText("↑ 上级", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(t.accentTonal)
                                .clickable(enabled = !loading, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    fetchActiveSource()
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            BasicText(
                                text = if (loading) "拉取中…" else "刷新",
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .vocabSurface(shape = RoundedCornerShape(16.dp), useTonalFill = true)
                        .padding(14.dp)
                ) {
                    BasicText(
                        text = errorMessage.orEmpty(),
                        style = TextStyle(color = t.again, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    )
                }
            }

            // Remote wordbook list with smooth edge fade
            val spec = activeSpec
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .edgeFadeVertical(topFraction = 0.03f, bottomFraction = 0.08f),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(items, key = { it.path }) { item ->
                    val isBusy = item.path in importingPaths
                    val isDone = item.path in importedPaths
                    val isSelected = item.path in selectedPaths

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .vocabSurface(shape = RoundedCornerShape(16.dp))
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) t.accent else Color.Transparent,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                if (item.isDir && spec != null) {
                                    fetchPath(spec, item.path)
                                } else if (!item.isDir) {
                                    selectedPaths = if (isSelected) selectedPaths - item.path else selectedPaths + item.path
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!item.isDir) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (isSelected) t.accent else t.surfaceTonal)
                                        .border(1.dp, if (isSelected) t.accent else t.border, RoundedCornerShape(5.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        BasicText("✓", style = TextStyle(color = t.onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                BasicText(
                                    text = if (item.isDir) "📁 ${item.name}" else item.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                )
                                BasicText(
                                    text = if (item.isDir) "点击打开文件夹" else formatFileSize(item.sizeBytes),
                                    style = TextStyle(color = t.muted, fontSize = 11.5.sp, fontFeatureSettings = "tnum")
                                )
                            }
                        }

                        if (!item.isDir) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        when {
                                            isDone -> t.good.copy(alpha = 0.16f)
                                            isBusy -> t.surfaceTonal
                                            else -> t.accentTonal
                                        }
                                    )
                                    .clickable(
                                        enabled = !isBusy,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { importItem(item) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                BasicText(
                                    text = when {
                                        isBusy -> "导入中…"
                                        isDone -> "已导入"
                                        else -> "导入"
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    style = TextStyle(
                                        color = when {
                                            isDone -> t.good
                                            isBusy -> t.muted
                                            else -> t.accent
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (selectedPaths.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.accent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            importSelected()
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = "导入所选词书（${selectedPaths.size}）",
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(color = t.onAccent, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportModeCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    Column(
        modifier = modifier
            .vocabSurface(shape = RoundedCornerShape(18.dp), useTonalFill = selected)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) t.accent else Color.Transparent,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        BasicText(
            text = title,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(color = if (selected) t.accent else t.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
        )
        BasicText(
            text = subtitle,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(color = t.muted, fontSize = 11.5.sp)
        )
    }
}
