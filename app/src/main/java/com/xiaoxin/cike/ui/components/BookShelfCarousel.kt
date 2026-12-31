package com.xiaoxin.cike.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import com.xiaoxin.cike.data.model.WordBookSummary
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.edgeFadeHorizontal
import com.xiaoxin.cike.ui.theme.vocabSurface
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class BookCoverStyle(
    val topColor: Color,
    val bottomColor: Color,
    val spineColor: Color,
    val foilColor: Color
)

private val CoverPalette = listOf(
    BookCoverStyle(Color(0xFF0F766E), Color(0xFF134E4A), Color(0xFF0D5B55), Color(0xFF99F6E4)),
    BookCoverStyle(Color(0xFF1E40AF), Color(0xFF1E3A8A), Color(0xFF172F6E), Color(0xFFBFDBFE)),
    BookCoverStyle(Color(0xFF3F3F46), Color(0xFF18181B), Color(0xFF27272A), Color(0xFFE4E4E7)),
    BookCoverStyle(Color(0xFFB45309), Color(0xFF78350F), Color(0xFF92400E), Color(0xFFFDE68A)),
    BookCoverStyle(Color(0xFF6D28D9), Color(0xFF4C1D95), Color(0xFF5B21B6), Color(0xFFDDD6FE)),
    BookCoverStyle(Color(0xFFBE123C), Color(0xFF881337), Color(0xFF9F1239), Color(0xFFFECDD3))
)

/**
 * Horizontal rectangular book-cover carousel.
 * - Clicking or swiping smoothly transfers the white specular rim glow to the active book.
 * - Clicking "×" opens a compact modal confirmation dialog before deleting.
 */
@Composable
fun BookShelfCarousel(
    books: List<WordBookSummary>,
    activeBookId: String?,
    onSelectBook: (String) -> Unit,
    onDeleteBook: (String) -> Unit,
    onRenameBook: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    if (books.isEmpty()) return

    val t = LocalVocabTokens.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    var bookPendingDelete by remember { mutableStateOf<WordBookSummary?>(null) }
    var bookPendingRename by remember { mutableStateOf<WordBookSummary?>(null) }

    val activeIndex = books.indexOfFirst { it.id == activeBookId }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = activeIndex, pageCount = { books.size })

    // Sync external activeBookId changes (e.g., after importing or deleting)
    LaunchedEffect(activeBookId, books.size) {
        val target = books.indexOfFirst { it.id == activeBookId }
        if (target >= 0 && target != pagerState.targetPage && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(target)
        }
    }

    // Sync drag-swipe settled page back to ViewModel
    LaunchedEffect(pagerState, books) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                books.getOrNull(page)?.let { book ->
                    if (book.id != activeBookId) {
                        onSelectBook(book.id)
                    }
                }
            }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = "词书",
                style = TextStyle(color = t.muted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            )
            BasicText(
                text = "${(activeIndex + 1).coerceAtMost(books.size)} / ${books.size}",
                style = TextStyle(color = t.muted, fontSize = 12.sp, fontFeatureSettings = "tnum")
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
                .edgeFadeHorizontal(leftFraction = 0.10f, rightFraction = 0.10f)
        ) {
        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(152.dp),
            contentPadding = PaddingValues(horizontal = 28.dp),
            pageSpacing = 14.dp,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val book = books[page]
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
            val absOffset = abs(pageOffset).coerceIn(0f, 1.5f)
            // Drive white edge highlight directly from activeBookId so it transfers immediately on tap!
            val isSelected = (book.id == (activeBookId ?: books.firstOrNull()?.id))
            val rimAlpha by animateFloatAsState(
                targetValue = if (isSelected) 0.92f else 0.16f,
                animationSpec = tween(260),
                label = "book-rim-alpha"
            )
            val rimWidth = if (isSelected) 1.75.dp else 0.5.dp
            val style = CoverPalette[abs(book.id.hashCode()) % CoverPalette.size]
            val ratio = if (book.totalCount > 0) (book.masteredCount.toFloat() / book.totalCount).coerceIn(0f, 1f) else 0f
            val shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .graphicsLayer {
                        val scale = lerp(1f, 0.88f, absOffset.coerceIn(0f, 1f))
                        scaleX = scale
                        scaleY = scale
                        alpha = lerp(1f, 0.42f, (absOffset / 1.3f).coerceIn(0f, 1f))
                        translationY = absOffset * 12f * density * 0.35f
                        rotationY = (-pageOffset * 11f).coerceIn(-16f, 16f)
                        cameraDistance = 12f * density
                    }
                    .shadow(
                        elevation = if (isSelected) 12.dp else 4.dp,
                        shape = shape,
                        ambientColor = if (isSelected) Color.White.copy(alpha = 0.25f) else style.bottomColor.copy(alpha = 0.25f),
                        spotColor = style.bottomColor.copy(alpha = 0.36f)
                    )
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(style.topColor, style.bottomColor),
                            start = Offset.Zero,
                            end = Offset(400f, 600f)
                        )
                    )
                    .border(
                        width = rimWidth,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = rimAlpha),
                                style.foilColor.copy(alpha = rimAlpha * 0.65f),
                                Color.White.copy(alpha = rimAlpha * 0.85f)
                            )
                        ),
                        shape = shape
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onSelectBook(book.id)
                        scope.launch { pagerState.animateScrollToPage(page) }
                    }
            ) {
                // Subtle diagonal sheen on the cover
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawLine(
                        color = Color.White.copy(alpha = if (isSelected) 0.14f else 0.08f),
                        start = Offset(size.width * 0.22f, 0f),
                        end = Offset(size.width, size.height * 0.66f),
                        strokeWidth = 36f
                    )
                }

                // Bound book spine crease on the left edge
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(12.dp)
                        .align(Alignment.CenterStart)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    style.spineColor.copy(alpha = 0.92f),
                                    Color.Black.copy(alpha = 0.24f),
                                    Color.White.copy(alpha = 0.20f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(style.foilColor.copy(alpha = 0.9f))
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.Black.copy(alpha = 0.20f))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { bookPendingRename = book }
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                BasicText(
                                    text = "✎",
                                    style = TextStyle(color = Color.White, fontSize = 10.sp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.Black.copy(alpha = 0.24f))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { bookPendingDelete = book }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                BasicText(
                                    text = "×",
                                    style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BasicText(
                            text = book.title,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 17.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        BasicText(
                            text = "${book.totalCount} 词 · ${book.dueCount} 待复习",
                            style = TextStyle(
                                color = style.foilColor.copy(alpha = 0.94f),
                                fontSize = 11.5.sp,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.24f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(style.foilColor)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            BasicText(
                                text = if (isSelected) "已选中" else "点击切换",
                                style = TextStyle(color = Color.White.copy(alpha = 0.78f), fontSize = 10.5.sp)
                            )
                            BasicText(
                                text = "${(ratio * 100).toInt()}%",
                                style = TextStyle(
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }
            }
        }
        }
    }

    // Compact modal confirmation dialog for book deletion
    val deleting = bookPendingDelete
    if (deleting != null) {
        Dialog(onDismissRequest = { bookPendingDelete = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(24.dp), isModal = true)
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BasicText(
                    text = "删除词书",
                    style = TextStyle(color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                )
                BasicText(
                    text = "确定删除「${deleting.title}」及其复习进度？",
                    style = TextStyle(color = t.inkSecondary, fontSize = 14.5.sp, lineHeight = 21.sp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(t.surfaceTonal)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { bookPendingDelete = null }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = "取消",
                            style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(t.again)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val targetId = deleting.id
                                bookPendingDelete = null
                                onDeleteBook(targetId)
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = "删除",
                            style = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }

    val renaming = bookPendingRename
    if (renaming != null) {
        var newTitle by remember(renaming.id) { mutableStateOf(renaming.title) }
        Dialog(onDismissRequest = { bookPendingRename = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .vocabSurface(shape = RoundedCornerShape(24.dp), isModal = true)
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                BasicText("重命名词书", style = TextStyle(color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold))
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(t.surfaceTonal)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        singleLine = true,
                        textStyle = TextStyle(color = t.ink, fontSize = 15.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(t.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(t.surfaceTonal)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { bookPendingRename = null }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText("取消", style = TextStyle(color = t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                    }
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(t.accent)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                if (newTitle.isNotBlank()) onRenameBook(renaming.id, newTitle.trim())
                                bookPendingRename = null
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText("保存", style = TextStyle(color = t.onAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }
    }
}
