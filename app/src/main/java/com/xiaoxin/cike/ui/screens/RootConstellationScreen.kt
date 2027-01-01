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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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
    val displayAffix: String,
    val meaning: String,
    val shortMeaning: String,
    val cards: List<WordCard>,
    val center: Offset
)

private data class ConstellationNode(
    val card: WordCard,
    val clusterRoot: String,
    val pos: Offset,
    val mastered: Boolean
)

private data class AffixDef(
    val affix: String,
    val isSuffix: Boolean,
    val displayAffix: String,
    val meaning: String,
    val shortMeaning: String
)

private val COMMON_ROOTS = listOf(
    AffixDef("tion", true, "-tion", "名词后缀·行为/状态", "行为/状态"),
    AffixDef("ment", true, "-ment", "名词后缀·结果", "结果/状态"),
    AffixDef("able", true, "-able", "形容词·可…的", "可…的"),
    AffixDef("ible", true, "-ible", "形容词·能…的", "能…的"),
    AffixDef("ous", true, "-ous", "形容词·充满…", "充满…"),
    AffixDef("ive", true, "-ive", "形容词·倾向于", "倾向于"),
    AffixDef("pre", false, "pre-", "前缀·预先/在前", "预先"),
    AffixDef("sub", false, "sub-", "前缀·在下面/次级", "次级/下"),
    AffixDef("dis", false, "dis-", "前缀·否定/分离", "否定/分"),
    AffixDef("con", false, "con-", "前缀·共同/一起", "共同"),
    AffixDef("pro", false, "pro-", "前缀·向前/支持", "向前"),
    AffixDef("inter", false, "inter-", "前缀·在…之间", "相互"),
    AffixDef("trans", false, "trans-", "前缀·跨越/转换", "跨越"),
    AffixDef("re", false, "re-", "前缀·再次/回", "再次"),
    AffixDef("un", false, "un-", "前缀·否定/解开", "否定"),
    AffixDef("in", false, "in-", "前缀·向内/否定", "向内/否"),
    AffixDef("ex", false, "ex-", "前缀·向外/出", "向外")
)

/**
 * Pure offline interactive Root Constellation map clustering words by shared prefix/suffix/root.
 * Inspired by Visuwords & Obsidian Graph View:
 * - Subtle, light-opacity root/affix labels and short meaning hints directly on each cluster hub
 * - Faint satellite word labels that sharpen progressively as you zoom in or select a node
 * - Pan/zoom gestures, pulsing hub halos, and animated word family cards
 */
@Composable
fun RootConstellationScreen(
    cards: List<WordCard>,
    onSpeak: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalVocabTokens.current
    val textMeasurer = rememberTextMeasurer()
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var selectedNode by remember { mutableStateOf<ConstellationNode?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "constellation-pulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "halo-scale"
    )
    val haloAlpha by pulseTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.07f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "halo-alpha"
    )

    val (clusters, nodes) = remember(cards) {
        val grouped = linkedMapOf<String, Pair<AffixDef, MutableList<WordCard>>>()
        val sample = cards.filter { !it.isSlashed }.take(180)
        for (c in sample) {
            val lw = c.word.lowercase()
            val match = COMMON_ROOTS.firstOrNull { def ->
                if (def.isSuffix) {
                    lw.endsWith(def.affix) && lw.length > def.affix.length + 2
                } else {
                    lw.startsWith(def.affix) && lw.length > def.affix.length + 2
                }
            } ?: continue
            val bucket = grouped.getOrPut(match.affix) { match to mutableListOf() }
            if (bucket.second.size < 10) bucket.second.add(c)
        }
        val activeGroups = grouped.entries.filter { it.value.second.size >= 2 }.take(10)
        val builtClusters = mutableListOf<RootCluster>()
        val builtNodes = mutableListOf<ConstellationNode>()
        val ringR = 285f
        activeGroups.forEachIndexed { idx, (_, pair) ->
            val def = pair.first
            val list = pair.second
            val angle = (2.0 * PI * idx) / activeGroups.size.coerceAtLeast(1)
            val center = Offset((cos(angle) * ringR).toFloat(), (sin(angle) * ringR).toFloat())
            builtClusters += RootCluster(def.affix, def.displayAffix, def.meaning, def.shortMeaning, list, center)
            val orbitR = 88f + (list.size * 5f)
            list.forEachIndexed { j, card ->
                val a2 = angle + (2.0 * PI * j) / list.size.coerceAtLeast(1)
                val pos = Offset(center.x + (cos(a2) * orbitR).toFloat(), center.y + (sin(a2) * orbitR).toFloat())
                builtNodes += ConstellationNode(card, def.affix, pos, mastered = card.reps >= 2)
            }
        }
        builtClusters to builtNodes
    }

    val canvasBg = if (t.isDark) Color(0xFF0E1519) else Color(0xFFEFF5F4)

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
                            text = "${cl.displayAffix} (${cl.cards.size})",
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(color = if (active) t.onAccent else t.inkSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            // Interactive Canvas with Visuwords / Obsidian-inspired center root labels
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(canvasBg)
                    .border(0.8.dp, t.border, RoundedCornerShape(24.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            zoom = (zoom * zoomChange).coerceIn(0.55f, 2.5f)
                            pan += panChange
                        }
                    }
                    .pointerInput(nodes, clusters, pan, zoom) {
                        detectTapGestures { tap ->
                            val cx = size.width / 2f + pan.x
                            val cy = size.height / 2f + pan.y
                            val world = Offset((tap.x - cx) / zoom, (tap.y - cy) / zoom)
                            val hitNode = nodes.minByOrNull { hypot(it.pos.x - world.x, it.pos.y - world.y) }
                            if (hitNode != null && hypot(hitNode.pos.x - world.x, hitNode.pos.y - world.y) <= 44f / zoom.coerceAtLeast(0.6f)) {
                                selectedNode = hitNode
                                onSpeak(hitNode.card.word)
                            } else {
                                // Also allow tapping a cluster hub directly to focus it
                                val hitCluster = clusters.minByOrNull { hypot(it.center.x - world.x, it.center.y - world.y) }
                                if (hitCluster != null && hypot(hitCluster.center.x - world.x, hitCluster.center.y - world.y) <= 50f / zoom.coerceAtLeast(0.6f)) {
                                    val first = nodes.firstOrNull { it.clusterRoot == hitCluster.rootLabel }
                                    if (first != null) {
                                        selectedNode = first
                                        onSpeak(first.card.word)
                                    }
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val centerScreen = Offset(size.width / 2f + pan.x, size.height / 2f + pan.y)
                    val z = zoom.coerceIn(0.7f, 1.55f)

                    // 1) Draw cluster links
                    nodes.forEach { node ->
                        val cl = clusters.firstOrNull { it.rootLabel == node.clusterRoot } ?: return@forEach
                        val pA = centerScreen + cl.center * zoom
                        val pB = centerScreen + node.pos * zoom
                        val isSel = selectedNode?.card?.keyHash == node.card.keyHash
                        val inActiveCluster = selectedNode?.clusterRoot == node.clusterRoot
                        drawLine(
                            color = (if (node.mastered) t.accent else t.muted).copy(
                                alpha = when {
                                    isSel -> 0.85f
                                    inActiveCluster -> 0.44f
                                    else -> 0.20f
                                }
                            ),
                            start = pA,
                            end = pB,
                            strokeWidth = if (isSel) 2.8f else if (node.mastered) 2.0f else 1.2f
                        )
                    }

                    // 2) Draw orbiting word nodes + subtle satellite word labels (sharpen with zoom/selection)
                    val baseWordAlpha = ((zoom - 0.72f) / 0.75f).coerceIn(0.28f, 0.82f)
                    nodes.forEach { node ->
                        val p = centerScreen + node.pos * zoom
                        val isSel = selectedNode?.card?.keyHash == node.card.keyHash
                        val inActiveCluster = selectedNode?.clusterRoot == node.clusterRoot
                        if (isSel) {
                            drawCircle(color = t.accent.copy(alpha = haloAlpha * 1.8f), radius = 26f * haloScale * z, center = p)
                            drawCircle(color = t.accent.copy(alpha = 0.28f), radius = 17f * z, center = p)
                        }
                        val dotRadius = (if (isSel) 9.5f else if (node.mastered) 7f else 5f) * zoom.coerceIn(0.75f, 1.45f)
                        drawCircle(
                            color = when {
                                isSel -> t.accent
                                node.mastered -> t.good
                                else -> t.muted.copy(alpha = 0.75f)
                            },
                            radius = dotRadius,
                            center = p
                        )

                        // Draw subtle word hint beneath orbiting dot when zoomed enough or in active cluster
                        val labelAlpha = when {
                            isSel -> 0.96f
                            inActiveCluster -> 0.72f
                            else -> baseWordAlpha
                        }
                        if (labelAlpha >= 0.30f || zoom >= 0.88f) {
                            val wordStyle = TextStyle(
                                color = (if (isSel) t.accent else t.inkSecondary).copy(alpha = labelAlpha),
                                fontSize = if (isSel) 10.5.sp else 9.sp,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal
                            )
                            val measuredWord = textMeasurer.measure(node.card.word, style = wordStyle)
                            val tx = p.x - measuredWord.size.width / 2f
                            val ty = p.y + dotRadius + 3f
                            drawText(
                                textLayoutResult = measuredWord,
                                topLeft = Offset(tx, ty)
                            )
                        }
                    }

                    // 3) Draw pulsing cluster hubs + soft center root/affix label pill (Visuwords / Obsidian style)
                    clusters.forEach { cl ->
                        val p = centerScreen + cl.center * zoom
                        val activeHub = selectedNode?.clusterRoot == cl.rootLabel
                        drawCircle(
                            color = t.accent.copy(alpha = if (activeHub) haloAlpha * 1.4f else haloAlpha),
                            radius = (if (activeHub) 38f else 28f) * haloScale * z,
                            center = p
                        )
                        drawCircle(color = t.accent.copy(alpha = if (activeHub) 0.24f else 0.14f), radius = 22f * z, center = p)
                        drawCircle(color = t.accent.copy(alpha = if (activeHub) 1f else 0.85f), radius = (if (activeHub) 8.5f else 6.8f) * z, center = p)

                        // Subtle translucent root label + tiny short meaning directly under hub center
                        val affixStyle = TextStyle(
                            color = (if (activeHub) t.accent else t.ink).copy(alpha = if (activeHub) 0.96f else 0.68f),
                            fontSize = if (activeHub) 11.sp else 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        val meaningStyle = TextStyle(
                            color = t.muted.copy(alpha = if (activeHub) 0.82f else 0.46f),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Normal
                        )
                        val affixRes = textMeasurer.measure(cl.displayAffix, style = affixStyle)
                        val meaningRes = textMeasurer.measure(cl.shortMeaning, style = meaningStyle)
                        val maxW = maxOf(affixRes.size.width, meaningRes.size.width).toFloat()
                        val totalH = (affixRes.size.height + meaningRes.size.height).toFloat()
                        val padH = 10f
                        val padV = 4f
                        val pillTop = p.y + (11f * z)

                        // Soft backdrop matching canvas so spokes never obscure the subtle root hint
                        drawRoundRect(
                            color = canvasBg.copy(alpha = if (activeHub) 0.92f else 0.78f),
                            topLeft = Offset(p.x - maxW / 2f - padH, pillTop - padV),
                            size = Size(maxW + padH * 2f, totalH + padV * 2f),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                        drawText(
                            textLayoutResult = affixRes,
                            topLeft = Offset(p.x - affixRes.size.width / 2f, pillTop)
                        )
                        drawText(
                            textLayoutResult = meaningRes,
                            topLeft = Offset(p.x - meaningRes.size.width / 2f, pillTop + affixRes.size.height)
                        )
                    }
                }

                // Minimalist top gesture hint + bottom-right legend dots
                BasicText(
                    text = "双指缩放 · 拖动平移 · 点击节点发音",
                    style = TextStyle(color = t.muted.copy(alpha = 0.70f), fontSize = 11.sp),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(canvasBg.copy(alpha = 0.80f))
                        .border(0.6.dp, t.border.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(t.accent, "词根")
                    LegendDot(t.good, "已熟")
                    LegendDot(t.muted, "待巩固")
                }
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
                            BasicText("词族 ${cl.displayAffix}：${cl.meaning}", style = TextStyle(color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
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

@Composable
private fun LegendDot(color: Color, label: String) {
    val t = LocalVocabTokens.current
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        BasicText(label, maxLines = 1, softWrap = false, style = TextStyle(color = t.muted.copy(alpha = 0.78f), fontSize = 9.5.sp))
    }
}
