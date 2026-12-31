package com.xiaoxin.cike.ui.components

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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.xiaoxin.cike.data.model.WordBookSummary
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import kotlinx.coroutines.delay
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
 * Swiping or tapping a book ONLY selects it (with smooth depth/tilt animation).
 * Studying starts explicitly from the "开始" button on HomeScreen.
 */
@Composable
fun BookShelfCarousel(
    books: List<WordBookSummary>,
    activeBookId: String?,
    onSelectBook: (String) -> Unit,
    onDeleteBook: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (books.isEmpty()) return

    val t = LocalVocabTokens.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    val activeIndex = books.indexOfFirst { it.id == activeBookId }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = activeIndex, pageCount = { books.size })

    LaunchedEffect(pendingDeleteId) {
        if (pendingDeleteId != null) {
            delay(3000L)
            pendingDeleteId = null
        }
    }

    // Sync external activeBookId changes (e.g., after importing or deleting a book)
    LaunchedEffect(activeBookId, books.size) {
        val target = books.indexOfFirst { it.id == activeBookId }
        if (target >= 0 && target != pagerState.currentPage && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(target)
        }
    }

    // Sync swipe selection back to ViewModel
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
                text = "${(pagerState.currentPage + 1).coerceAtMost(books.size)} / ${books.size}",
                style = TextStyle(color = t.muted, fontSize = 12.sp, fontFeatureSettings = "tnum")
            )
        }

        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(152.dp),
            contentPadding = PaddingValues(horizontal = 28.dp),
            pageSpacing = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
        ) { page ->
            val book = books[page]
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
            val absOffset = abs(pageOffset).coerceIn(0f, 1.5f)
            val selected = page == pagerState.currentPage
            val style = CoverPalette[abs(book.id.hashCode()) % CoverPalette.size]
            val ratio = if (book.totalCount > 0) (book.masteredCount.toFloat() / book.totalCount).coerceIn(0f, 1f) else 0f
            val armed = pendingDeleteId == book.id

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .graphicsLayer {
                        val scale = lerp(1f, 0.88f, absOffset.coerceIn(0f, 1f))
                        scaleX = scale
                        scaleY = scale
                        alpha = lerp(1f, 0.66f, absOffset.coerceIn(0f, 1f))
                        translationY = absOffset * 12f * density * 0.35f
                        rotationY = (-pageOffset * 11f).coerceIn(-16f, 16f)
                        cameraDistance = 12f * density
                    }
                    .shadow(
                        elevation = if (selected) 10.dp else 4.dp,
                        shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp),
                        ambientColor = style.bottomColor.copy(alpha = 0.28f),
                        spotColor = style.bottomColor.copy(alpha = 0.34f)
                    )
                    .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(style.topColor, style.bottomColor),
                            start = Offset.Zero,
                            end = Offset(400f, 600f)
                        )
                    )
                    .border(
                        width = if (selected) 1.25.dp else 0.5.dp,
                        color = if (selected) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onSelectBook(book.id)
                        if (page != pagerState.currentPage) {
                            scope.launch { pagerState.animateScrollToPage(page) }
                        }
                    }
            ) {
                // Subtle diagonal specular sheen on the cover
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.10f),
                        start = Offset(size.width * 0.25f, 0f),
                        end = Offset(size.width, size.height * 0.65f),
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
                                    Color.White.copy(alpha = 0.18f),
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
                                .background(style.foilColor.copy(alpha = 0.85f))
                        )
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (armed) Color(0xFFE11D48).copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.22f))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (armed) {
                                            pendingDeleteId = null
                                            onDeleteBook(book.id)
                                        } else {
                                            pendingDeleteId = book.id
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                BasicText(
                                    text = if (armed) "删除" else "×",
                                    style = TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                                color = style.foilColor.copy(alpha = 0.92f),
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
                                text = if (selected) "已选中" else "点击切换",
                                style = TextStyle(color = Color.White.copy(alpha = 0.72f), fontSize = 10.5.sp)
                            )
                            BasicText(
                                text = "${(ratio * 100).toInt()}%",
                                style = TextStyle(
                                    color = Color.White.copy(alpha = 0.9f),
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
