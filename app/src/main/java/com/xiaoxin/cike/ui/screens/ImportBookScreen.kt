package com.xiaoxin.cike.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.remote.GitHubBookItem
import com.xiaoxin.cike.data.remote.GitHubRepoSpec
import com.xiaoxin.cike.data.remote.GitHubWordbookClient
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeVertical
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.launch
import java.util.Locale

private enum class ImportSourceMode { LOCAL, GITHUB }

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    return if (bytes < 1024L) {
        "${bytes} B"
    } else {
        String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    }
}

/**
 * Secondary screen for importing wordbooks:
 * - Local file import (.xxt / .json / xxtk-bundle)
 * - GitHub repository browser with single-tap or batch selective import
 */
@Composable
fun ImportBookScreen(
    savedRepoInput: String,
    onSaveRepoInput: (String) -> Unit,
    onPickLocalFile: () -> Unit,
    onImportRawText: (rawText: String, onDone: (Int) -> Unit) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(ImportSourceMode.LOCAL) }
    var repoInput by remember { mutableStateOf(savedRepoInput) }
    var branchInput by remember { mutableStateOf("") }
    var activeSpec by remember { mutableStateOf<GitHubRepoSpec?>(null) }
    var currentPath by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<GitHubBookItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var importingPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var importedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun fetchPath(spec: GitHubRepoSpec, targetPath: String, autoEnterWordbook: Boolean = false) {
        loading = true
        errorMessage = null
        selectedPaths = emptySet()
        scope.launch {
            val res = GitHubWordbookClient.listWordbooks(spec, targetPath, autoEnterWordbookDir = autoEnterWordbook)
            loading = false
            res.onSuccess { result ->
                activeSpec = spec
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

    fun triggerFetch() {
        val parsed = GitHubWordbookClient.parseRepoSpec(repoInput)
        if (parsed == null) {
            errorMessage = "请输入 owner/repo 或完整的 GitHub 仓库地址"
            return
        }
        val spec = if (branchInput.isNotBlank()) parsed.copy(branch = branchInput.trim()) else parsed
        onSaveRepoInput(repoInput.trim())
        fetchPath(spec, spec.subPath, autoEnterWordbook = spec.subPath.isEmpty())
    }

    fun importItem(item: GitHubBookItem) {
        if (item.path in importingPaths) return
        importingPaths = importingPaths + item.path
        scope.launch {
            val dl = GitHubWordbookClient.downloadText(item.downloadUrl)
            dl.onSuccess { text ->
                onImportRawText(text) { count ->
                    importingPaths = importingPaths - item.path
                    if (count > 0) {
                        importedPaths = importedPaths + item.path
                        selectedPaths = selectedPaths - item.path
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
        if (mode == ImportSourceMode.GITHUB && spec != null && currentPath.isNotEmpty()) {
            val parent = currentPath.substringBeforeLast('/', "")
            fetchPath(spec, parent)
        } else {
            onBack()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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

        // Source mode selector: Local vs GitHub Repo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ImportModeCard(
                title = "从本地导入",
                subtitle = "选择手机内文件",
                selected = mode == ImportSourceMode.LOCAL,
                onClick = { mode = ImportSourceMode.LOCAL },
                modifier = Modifier.weight(1f)
            )
            ImportModeCard(
                title = "从仓库获取",
                subtitle = "GitHub 拉取词书",
                selected = mode == ImportSourceMode.GITHUB,
                onClick = { mode = ImportSourceMode.GITHUB },
                modifier = Modifier.weight(1f)
            )
        }

        if (mode == ImportSourceMode.LOCAL) {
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
                    text = "支持 .cke、.xxt、.json 与多词书合集 xxtk-bundle，导入后自动加入书架。",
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
            // GitHub repository input card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(t.surfaceTonal)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    BasicTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        singleLine = true,
                        textStyle = TextStyle(color = t.ink, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(t.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { triggerFetch() }),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (repoInput.isEmpty()) {
                                BasicText(
                                    text = "owner/repo 或 GitHub 仓库链接",
                                    style = TextStyle(color = t.muted, fontSize = 13.sp)
                                )
                            }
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
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.surfaceTonal)
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        BasicTextField(
                            value = branchInput,
                            onValueChange = { branchInput = it },
                            singleLine = true,
                            textStyle = TextStyle(color = t.ink, fontSize = 12.5.sp),
                            cursorBrush = SolidColor(t.accent),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (branchInput.isEmpty()) {
                                    BasicText(
                                        text = "分支（默认 main）",
                                        style = TextStyle(color = t.muted, fontSize = 12.5.sp)
                                    )
                                }
                                inner()
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(t.accent)
                            .clickable(
                                enabled = !loading,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { triggerFetch() }
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = if (loading) "拉取中…" else "拉取词书",
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(color = t.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            // Directory breadcrumb / back up chip
            val spec = activeSpec
            if (spec != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = if (currentPath.isEmpty()) "${spec.owner}/${spec.repo}" else "${spec.owner}/${spec.repo}/$currentPath",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(color = t.muted, fontSize = 12.sp),
                        modifier = Modifier.weight(1f)
                    )
                    if (currentPath.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(t.surfaceTonal)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    val parent = currentPath.substringBeforeLast('/', "")
                                    fetchPath(spec, parent)
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            BasicText(
                                text = "↑ 上级",
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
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
