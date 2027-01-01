package com.xiaoxin.cike.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxin.cike.data.model.WordCard
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeHorizontal
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class RootCluster(
    val rootLabel: String,
    val meaning: String,
    val cards: List<WordCard>,
    val center: Offset
)

private data class ConstellationNode(
    val card: WordCard,
    val clusterRoot: String,
    val pos: Offset,
    val mastered: Boolean
)

private val COMMON_ROOTS = listOf(
    "tion" to "名词后缀·行为/状态",
    "ment" to "名词后缀·结果",
    "able" to "形容词·可…的",
    "ible" to "形容词·能…的",
    "ous" to "形容词·充满…",
    "ive" to "形容词·倾向于",
    "pre" to "前缀·预先/在前",
    "sub" to "前缀·在下面/次级",
    "dis" to "前缀·否定/分离",
    "con" to "前缀·共同/一起",
    "pro" to "前缀·向前/支持",
    "inter" to "前缀·在…之间",
    "trans" to "前缀·跨越/转换",
    "re" to "前缀·再次/回",
    "un" to "前缀·否定/解开",
    "in" to "前缀·向内/否定",
    "ex" to "前缀·向外/出"
)

/**
 * Pure offline interactive Root Constellation map clustering words by shared prefix/suffix/root.
 * Supports pan/zoom gestures, pulsing hub halos, and animated word family cards.
 */
@Composable
fun RootConstellationScreen(
    cards: List<WordCard>,
    onSpeak: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var selectedNode by remember { mutableStateOf<ConstellationNode?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "constellation-pulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "halo-scale"
    )
    val haloAlpha by pulseTransition.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "halo-alpha"
    )

    val (clusters, nodes) = remember(cards) {
        val grouped = linkedMapOf<String, Pair<String, MutableList<WordCard>>>()
        val sample = cards.filter { !it.isSlashed }.take(180)
        for (c in sample) {
            val lw = c.word.lowercase()
            val match = COMMON_ROOTS.firstOrNull { (affix, _) ->
                if (affix in listOf("tion", "ment", "able", "ible", "ous", "ive")) {
                    lw.endsWith(affix) && lw.length > affix.length + 2
                } else {
                    lw.startsWith(affix) && lw.length > affix.length + 2
                }
            } ?: continue
            val bucket = grouped.getOrPut(match.first) { match.second to mutableListOf() }
            if (bucket.second.size < 10) bucket.second.add(c)
        }
        val activeGroups = grouped.entries.filter { it.value.second.size >= 2 }.take(10)
        val builtClusters = mutableListOf<RootCluster>()
        val builtNodes = mutableListOf<ConstellationNode>()
        val ringR = 260f
        activeGroups.forEachIndexed { idx, (rootKey, pair) ->
            val angle = (2.0 * PI * idx) / activeGroups.size.coerceAtLeast(1)
            val center = Offset((cos(angle) * ringR).toFloat(), (sin(angle) * ringR).toFloat())
            builtClusters += RootCluster(rootKey, pair.first, pair.second, center)
            val orbitR = 78f + (pair.second.size * 5f)
            pair.second.forEachIndexed { j, card ->
                val a2 = angle + (2.0 * PI * j) / pair.second.size.coerceAtLeast(1)
                val pos = Offset(center.x + (cos(a2) * orbitR).toFloat(), center.y + (sin(a2) * orbitR).toFloat())
                builtNodes += ConstellationNode(card, rootKey, pos, mastered = card.reps >= 2)
            }
        }
        builtClusters to builtNodes
    }

    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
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
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onBack() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                BasicText("← 返回", maxLines = 1, softWrap = false, style = TextStyle(color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
            }
            BasicText("词根星座", style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold))
            Box(
                modifier = Modifier
                    .vocabSurface(shape = RoundedCornerShape(999.dp), useTonalFill = true)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        pan = Offset.Zero; zoom = 1f
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                BasicText("复位", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
            }
        }

        if (clusters.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().vocabSurface(shape = RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                BasicText("当前词库词根聚类不足，多导入或选择词书后即可点亮星图。", style = TextStyle(color = t.muted, fontSize = 13.5.sp))
            }
        } else {
            // Root filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .edgeFadeHorizontal(leftFraction = 0.05f, rightFraction = 0.08f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                clusters.forEach { cl ->
                    val active = selectedNode?.clusterRoot == cl.rootLabel
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) t.accent else t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                pan = Offset(-cl.center.x * zoom, -cl.center.y * zoom)
                                val first = nodes.firstOrNull { it.clusterRoot == cl.rootLabel }
                                if (first != null) {
                                    selectedNode = first
                                    onSpeak(first.card.word)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        BasicText(
                            text = "-${cl.rootLabel}- (${cl.cards.size})",
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(color = if (active) t.onAccent else t.inkSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            // Interactive Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (t.isDark) Color(0xFF0E1519) else Color(0xFFEFF5F4))
                    .border(0.8.dp, t.border, RoundedCornerShape(24.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            zoom = (zoom * zoomChange).coerceIn(0.55f, 2.4f)
                            pan += panChange
                        }
                    }
                    .pointerInput(nodes, pan, zoom) {
                        detectTapGestures { tap ->
                            val cx = size.width / 2f + pan.x
                            val cy = size.height / 2f + pan.y
                            val world = Offset((tap.x - cx) / zoom, (tap.y - cy) / zoom)
                            val hit = nodes.minByOrNull { hypot(it.pos.x - world.x, it.pos.y - world.y) }
                            if (hit != null && hypot(hit.pos.x - world.x, hit.pos.y - world.y) <= 44f / zoom.coerceAtLeast(0.6f)) {
                                selectedNode = hit
                                onSpeak(hit.card.word)
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val centerScreen = Offset(size.width / 2f + pan.x, size.height / 2f + pan.y)
                    val z = zoom.coerceIn(0.7f, 1.55f)
                    // Draw cluster links
                    nodes.forEach { node ->
                        val cl = clusters.firstOrNull { it.rootLabel == node.clusterRoot } ?: return@forEach
                        val pA = centerScreen + cl.center * zoom
                        val pB = centerScreen + node.pos * zoom
                        val isSel = selectedNode?.card?.keyHash == node.card.keyHash
                        drawLine(
                            color = (if (node.mastered) t.accent else t.muted).copy(alpha = if (isSel) 0.80f else 0.24f),
                            start = pA,
                            end = pB,
                            strokeWidth = if (isSel) 3.0f else if (node.mastered) 2.2f else 1.3f
                        )
                    }
                    // Draw pulsing cluster hubs
                    clusters.forEach { cl ->
                        val p = centerScreen + cl.center * zoom
                        val activeHub = selectedNode?.clusterRoot == cl.rootLabel
                        drawCircle(
                            color = t.accent.copy(alpha = if (activeHub) haloAlpha * 1.4f else haloAlpha),
                            radius = (if (activeHub) 34f else 26f) * haloScale * z,
                            center = p
                        )
                        drawCircle(color = t.accent.copy(alpha = 0.20f), radius = 22f * z, center = p)
                        drawCircle(color = t.accent, radius = (if (activeHub) 11f else 9f) * z, center = p)
                    }
                    // Draw word nodes
                    nodes.forEach { node ->
                        val p = centerScreen + node.pos * zoom
                        val isSel = selectedNode?.card?.keyHash == node.card.keyHash
                        if (isSel) {
                            drawCircle(color = t.accent.copy(alpha = haloAlpha * 1.8f), radius = 26f * haloScale * z, center = p)
                            drawCircle(color = t.accent.copy(alpha = 0.30f), radius = 18f * z, center = p)
                        }
                        drawCircle(
                            color = when {
                                isSel -> t.accent
                                node.mastered -> t.good
                                else -> t.muted.copy(alpha = 0.78f)
                            },
                            radius = (if (isSel) 10.5f else if (node.mastered) 7.5f else 5.5f) * zoom.coerceIn(0.75f, 1.5f),
                            center = p
                        )
                    }
                }
                BasicText(
                    text = "双指缩放 · 拖动平移 · 点击节点发音",
                    style = TextStyle(color = t.muted.copy(alpha = 0.75f), fontSize = 11.sp),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
                )
            }

            // Animated selected node detail card
            AnimatedVisibility(
                visible = selectedNode != null,
                enter = slideInVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)) { it / 2 } + fadeIn(tween(220)),
                exit = slideOutVertically { it / 2 } + fadeOut(tween(160))
            ) {
                val sel = selectedNode
                if (sel != null) {
                    val cl = clusters.firstOrNull { it.rootLabel == sel.clusterRoot }
                    Column(
                        modifier = Modifier.fillMaxWidth().vocabSurface(shape = RoundedCornerShape(20.dp)).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                BasicText(sel.card.word, style = TextStyle(color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                                if (sel.card.phonetic.isNotBlank()) {
                                    BasicText(sel.card.phonetic, style = TextStyle(color = t.muted, fontSize = 12.sp))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(t.accentTonal)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSpeak(sel.card.word) }
                                    .padding(horizontal = 11.dp, vertical = 5.dp)
                            ) {
                                BasicText("发音", maxLines = 1, softWrap = false, style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                            }
                        }
                        BasicText(
                            text = sel.card.coreMeanings.joinToString("；").ifBlank { sel.card.explanation.take(60) },
                            style = TextStyle(color = t.inkSecondary, fontSize = 13.5.sp)
                        )
                        if (cl != null) {
                            BasicText("词族 -${cl.rootLabel}-：${cl.meaning}", style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                            Spacer(Modifier.height(2.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .edgeFadeHorizontal(leftFraction = 0.04f, rightFraction = 0.08f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                cl.cards.filter { it.keyHash != sel.card.keyHash }.take(6).forEach { sibling ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(t.surfaceTonal)
                                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                selectedNode = nodes.firstOrNull { it.card.keyHash == sibling.keyHash }
                                                onSpeak(sibling.word)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        BasicText(sibling.word, maxLines = 1, softWrap = false, style = TextStyle(color = t.inkSecondary, fontSize = 11.sp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
