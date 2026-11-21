package com.wenbo.flownote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.wenbo.flownote.di.LocalAppContainer
import kotlinx.coroutines.launch
import java.io.File

private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f

/** 图片放大后，继续横向拖过屏幕宽度的这个比例才触发切换。 */
private const val EDGE_SWIPE_FRACTION = 0.18f

/**
 * 全屏图片查看器：可左右翻页（图片数量不限），支持双指缩放、拖动、双击放大、单击关闭。
 *
 * 手势分工：
 * - 未缩放：单指拖动不消费，交给 [HorizontalPager] 换图；
 * - 放大后：单指拖动平移图片，拖到左右边缘继续拖会切到上一张/下一张。
 */
@Composable
fun ImageViewerDialog(
    images: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit,
) {
    if (images.isEmpty()) return
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, images.lastIndex),
    ) { images.size }
    var zoomed by remember { mutableStateOf(false) }

    // 翻页后恢复可滑动，避免上一张的缩放状态把 Pager 锁死
    LaunchedEffect(pagerState.settledPage) { zoomed = false }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !zoomed,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                ZoomableImage(
                    file = container.imageStore.fileFor(images[page]),
                    isActive = pagerState.settledPage == page,
                    onZoomChanged = { if (page == pagerState.settledPage) zoomed = it },
                    onPageRequest = { direction ->
                        val target = (pagerState.currentPage + direction)
                            .coerceIn(0, images.lastIndex)
                        if (target != pagerState.currentPage) {
                            scope.launch { pagerState.animateScrollToPage(target) }
                        }
                    },
                    onTap = onDismiss,
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "关闭",
                    tint = Color.White,
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (images.size > 1) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${images.size}",
                        color = Color.White,
                        fontSize = 13.sp,
                    )
                }
                Text(
                    text = "左右滑动换图 · 双指缩放 · 双击放大 · 单击关闭",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun ZoomableImage(
    file: File,
    isActive: Boolean,
    onZoomChanged: (Boolean) -> Unit,
    onPageRequest: (Int) -> Unit,
    onTap: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    // 离开当前页时复位缩放，回来时仍是整图
    LaunchedEffect(isActive) {
        if (!isActive && scale > 1.01f) {
            scale = 1f
            offset = Offset.Zero
            onZoomChanged(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { position ->
                        val target = if (scale > 1.01f) 1f else DOUBLE_TAP_SCALE
                        offset = if (target == 1f) {
                            Offset.Zero
                        } else {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val focus = position - center
                            val maxX = size.width * (target - 1f) / 2f
                            val maxY = size.height * (target - 1f) / 2f
                            val raw = focus - (focus - offset) * (target / scale)
                            Offset(
                                raw.x.coerceIn(-maxX, maxX),
                                raw.y.coerceIn(-maxY, maxY),
                            )
                        }
                        scale = target
                        onZoomChanged(target > 1.01f)
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    // 起始就是放大态，或本次手势出现第二根手指（捏合）时才接管事件
                    var transforming = scale > 1.01f
                    var multiTouch = false
                    var overscrollX = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size > 1) multiTouch = true

                        // 未缩放的纯单指拖动：不消费，让 Pager 翻页
                        if (!transforming && !multiTouch) continue

                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        if (zoomChange == 1f && panChange == Offset.Zero) continue

                        val newScale = (scale * zoomChange).coerceIn(1f, MAX_SCALE)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val focus = event.calculateCentroid(useCurrent = true) - center
                        val raw = focus - (focus - offset) * (newScale / scale) + panChange
                        val maxX = size.width * (newScale - 1f) / 2f
                        val maxY = size.height * (newScale - 1f) / 2f
                        val clampedX = raw.x.coerceIn(-maxX, maxX)
                        val clampedY = raw.y.coerceIn(-maxY, maxY)

                        // 已被边界挡住却还在横向拖动的距离，累计后用于翻页
                        overscrollX += raw.x - clampedX

                        scale = newScale
                        offset = Offset(clampedX, clampedY)
                        onZoomChanged(newScale > 1.01f)

                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    }

                    if (scale > 1.01f) {
                        val threshold = size.width * EDGE_SWIPE_FRACTION
                        when {
                            overscrollX < -threshold -> onPageRequest(1)
                            overscrollX > threshold -> onPageRequest(-1)
                        }
                    }
                }
            },
    ) {
        AsyncImage(
            model = file,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}
