package com.notefix.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.notefix.app.ui.theme.JetBrainsMonoFamily
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders an export preview bitmap with an interactive optical magnifying glass loupe.
 * Supports both touch drag (offset upward so your finger never blocks the text) and
 * stylus / mouse hover (centered cleanly under the cursor).
 */
@Composable
fun MagnifyingPreviewImage(
    bitmap: Bitmap,
    contentDescription: String,
    loupeEnabled: Boolean,
    loupeZoom: Float = 2.5f,
    loupeDiameter: Dp = 144.dp,
    onTapWhenLoupeOff: (() -> Unit)? = null,
    imageModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val diameterPx = with(density) { loupeDiameter.toPx() }
    val radiusPx = diameterPx / 2f
    val touchLiftPx = with(density) { 26.dp.toPx() }

    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var pointerPos by remember { mutableStateOf<Offset?>(null) }
    var isTouchPointer by remember { mutableStateOf(false) }

    LaunchedEffect(loupeEnabled) {
        if (!loupeEnabled) {
            pointerPos = null
        }
    }

    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    Box(
        modifier = modifier
            .onSizeChanged { boxSize = it }
            .let { base ->
                if (!loupeEnabled && onTapWhenLoupeOff != null) {
                    base.clickable(onClick = onTapWhenLoupeOff)
                } else {
                    base
                }
            }
            .pointerInput(loupeEnabled, bitmap) {
                if (!loupeEnabled) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val change = event.changes.firstOrNull()
                        when (event.type) {
                            PointerEventType.Enter,
                            PointerEventType.Press,
                            PointerEventType.Move,
                            -> {
                                if (change != null) {
                                    isTouchPointer = change.type == PointerType.Touch
                                    pointerPos = change.position
                                    if (event.type == PointerEventType.Move && change.pressed) {
                                        change.consume()
                                    }
                                }
                            }
                            PointerEventType.Release -> {
                                // Keep loupe visible while hovering with stylus/mouse, hide after touch lift
                                if (isTouchPointer) {
                                    pointerPos = null
                                }
                            }
                            PointerEventType.Exit -> {
                                pointerPos = null
                            }
                            else -> Unit
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = imageBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.High,
            modifier = Modifier
                .fillMaxSize()
                .then(imageModifier),
        )

        val activePos = pointerPos
        if (loupeEnabled && activePos != null && boxSize.width > 0 && boxSize.height > 0 &&
            bitmap.width > 0 && bitmap.height > 0 && !bitmap.isRecycled
        ) {
            val boxW = boxSize.width.toFloat()
            val boxH = boxSize.height.toFloat()
            val bmpW = bitmap.width.toFloat()
            val bmpH = bitmap.height.toFloat()
            val fitScale = min(boxW / bmpW, boxH / bmpH)
            val drawnW = bmpW * fitScale
            val drawnH = bmpH * fitScale
            val drawnLeft = (boxW - drawnW) / 2f
            val drawnTop = (boxH - drawnH) / 2f

            val bmpX = ((activePos.x - drawnLeft) / fitScale).coerceIn(0f, bmpW - 1f)
            val bmpY = ((activePos.y - drawnTop) / fitScale).coerceIn(0f, bmpH - 1f)

            val lensCenterX = activePos.x.coerceIn(radiusPx * 0.35f, (boxW - radiusPx * 0.35f).coerceAtLeast(radiusPx * 0.35f))
            val lensCenterY = if (isTouchPointer) {
                (activePos.y - radiusPx - touchLiftPx).coerceAtLeast(radiusPx * 0.4f)
            } else {
                activePos.y.coerceIn(radiusPx * 0.35f, (boxH - radiusPx * 0.35f).coerceAtLeast(radiusPx * 0.35f))
            }

            OpticalMagnifyingLoupe(
                imageBitmap = imageBitmap,
                bmpWidth = bmpW,
                bmpHeight = bmpH,
                centerBmpX = bmpX,
                centerBmpY = bmpY,
                fitScale = fitScale,
                zoom = loupeZoom,
                diameter = loupeDiameter,
                diameterPx = diameterPx,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            x = (lensCenterX - radiusPx).roundToInt(),
                            y = (lensCenterY - radiusPx).roundToInt(),
                        )
                    },
            )
        }
    }
}

@Composable
private fun OpticalMagnifyingLoupe(
    imageBitmap: androidx.compose.ui.graphics.ImageBitmap,
    bmpWidth: Float,
    bmpHeight: Float,
    centerBmpX: Float,
    centerBmpY: Float,
    fitScale: Float,
    zoom: Float,
    diameter: Dp,
    diameterPx: Float,
    modifier: Modifier = Modifier,
) {
    val srcHalfW = (diameterPx / (fitScale * zoom)) / 2f
    val srcHalfH = (diameterPx / (fitScale * zoom)) / 2f

    Box(
        modifier = modifier
            .size(diameter)
            .shadow(elevation = 16.dp, shape = CircleShape, ambientColor = Color.Black.copy(alpha = 0.45f))
            .clip(CircleShape)
            .background(Color(0xFFF5F4F0))
            .border(width = 2.dp, color = Color.White.copy(alpha = 0.92f), shape = CircleShape)
            .border(width = 0.75.dp, color = Color.Black.copy(alpha = 0.25f), shape = CircleShape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val srcLeft = centerBmpX - srcHalfW
            val srcTop = centerBmpY - srcHalfH
            val srcRight = centerBmpX + srcHalfW
            val srcBottom = centerBmpY + srcHalfH

            val clampedLeft = srcLeft.coerceIn(0f, bmpWidth)
            val clampedTop = srcTop.coerceIn(0f, bmpHeight)
            val clampedRight = srcRight.coerceIn(0f, bmpWidth)
            val clampedBottom = srcBottom.coerceIn(0f, bmpHeight)

            val srcSpanW = (srcRight - srcLeft).coerceAtLeast(1f)
            val srcSpanH = (srcBottom - srcTop).coerceAtLeast(1f)

            val dstLeft = ((clampedLeft - srcLeft) / srcSpanW * size.width).roundToInt()
            val dstTop = ((clampedTop - srcTop) / srcSpanH * size.height).roundToInt()
            val dstRight = ((clampedRight - srcLeft) / srcSpanW * size.width).roundToInt()
            val dstBottom = ((clampedBottom - srcTop) / srcSpanH * size.height).roundToInt()

            val maxBmpW = imageBitmap.width.coerceAtLeast(1)
            val maxBmpH = imageBitmap.height.coerceAtLeast(1)
            val srcX = clampedLeft.roundToInt().coerceIn(0, maxBmpW - 1)
            val srcY = clampedTop.roundToInt().coerceIn(0, maxBmpH - 1)
            val srcW = (clampedRight.roundToInt() - srcX).coerceIn(1, maxBmpW - srcX)
            val srcH = (clampedBottom.roundToInt() - srcY).coerceIn(1, maxBmpH - srcY)
            val dstW = (dstRight - dstLeft).coerceAtLeast(1)
            val dstH = (dstBottom - dstTop).coerceAtLeast(1)

            drawImage(
                image = imageBitmap,
                srcOffset = IntOffset(srcX, srcY),
                srcSize = IntSize(srcW, srcH),
                dstOffset = IntOffset(dstLeft, dstTop),
                dstSize = IntSize(dstW, dstH),
                filterQuality = FilterQuality.High,
            )

            // Faint precision center crosshair ticks
            val cx = size.width / 2f
            val cy = size.height / 2f
            val tick = 5.dp.toPx()
            val crossColor = Color.Black.copy(alpha = 0.22f)
            drawLine(crossColor, Offset(cx - tick, cy), Offset(cx + tick, cy), strokeWidth = 1.dp.toPx())
            drawLine(crossColor, Offset(cx, cy - tick), Offset(cx, cy + tick), strokeWidth = 1.dp.toPx())
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xCC1A1917),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
        ) {
            val zoomLabel = if (zoom % 1f == 0f) "${zoom.toInt()}×" else "${zoom}×"
            Text(
                text = zoomLabel,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFECEAE4),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

/**
 * Fullscreen interactive inspector for Export Studio previews with:
 * - Pinch-to-zoom (1×–5×), double-tap zoom (1× ↔ 2.5×), and clamped drag panning
 * - Toggleable optical magnifying glass loupe (2.5× / 3.5× / 5×) supporting touch + hover
 * - Prev/Next navigation for paged PDF and PNG Card exports
 */
@Composable
fun ExportFullscreenInspectorDialog(
    title: String,
    bitmap: Bitmap?,
    isLoadingHighRes: Boolean,
    pageIndex: Int,
    pageCount: Int,
    isPaged: Boolean,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onDismiss: () -> Unit,
) {
    var loupeEnabled by remember { mutableStateOf(false) }
    var loupeZoom by remember { mutableFloatStateOf(2.5f) }
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampPan(offset: Offset, currentScale: Float): Offset {
        if (currentScale <= 1.01f || viewportSize.width <= 0 || viewportSize.height <= 0) {
            return Offset.Zero
        }
        val maxX = (viewportSize.width * (currentScale - 1f)) / 2f
        val maxY = (viewportSize.height * (currentScale - 1f)) / 2f
        return Offset(
            x = offset.x.coerceIn(-maxX, maxX),
            y = offset.y.coerceIn(-maxY, maxY),
        )
    }

    LaunchedEffect(pageIndex) {
        scale = 1f
        pan = Offset.Zero
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF121211)),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF232320),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                ) {
                    Text(
                        text = title,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFECEAE4),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }

                if (isLoadingHighRes) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFFECEAE4),
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (loupeEnabled) Color(0xFFECEAE4) else Color(0xFF232320),
                    border = BorderStroke(
                        1.dp,
                        if (loupeEnabled) Color(0xFFECEAE4) else Color.White.copy(alpha = 0.14f),
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            loupeEnabled = !loupeEnabled
                            if (loupeEnabled) {
                                scale = 1f
                                pan = Offset.Zero
                            }
                        }
                        .testTag("inspector_loupe_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Toggle magnifying glass",
                            tint = if (loupeEnabled) Color(0xFF1A1917) else Color(0xFFECEAE4),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (loupeEnabled) "Loupe on" else "Loupe",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (loupeEnabled) Color(0xFF1A1917) else Color(0xFFECEAE4),
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF232320))
                        .testTag("inspector_close"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close inspector",
                        tint = Color(0xFFECEAE4),
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            // Main interactive inspection canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .onSizeChanged { viewportSize = it }
                    .let { base ->
                        if (loupeEnabled) {
                            base
                        } else {
                            base
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (scale > 1.2f) {
                                                scale = 1f
                                                pan = Offset.Zero
                                            } else {
                                                scale = 2.5f
                                                pan = Offset.Zero
                                            }
                                        },
                                    )
                                }
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, panChange, zoomChange, _ ->
                                        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                                        val nextPan = if (nextScale <= 1.01f) {
                                            Offset.Zero
                                        } else {
                                            clampPan(pan + panChange, nextScale)
                                        }
                                        scale = nextScale
                                        pan = nextPan
                                    }
                                }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null && !bitmap.isRecycled) {
                    MagnifyingPreviewImage(
                        bitmap = bitmap,
                        contentDescription = "$title fullscreen preview",
                        loupeEnabled = loupeEnabled,
                        loupeZoom = loupeZoom,
                        loupeDiameter = 168.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = pan.x
                                translationY = pan.y
                            },
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(30.dp),
                        strokeWidth = 2.5.dp,
                        color = Color(0xFFECEAE4),
                    )
                }
            }

            // Bottom control bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (isPaged && pageCount > 1) {
                    IconButton(
                        onClick = onPrevPage,
                        enabled = pageIndex > 0,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF232320)),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Previous page",
                            tint = if (pageIndex > 0) Color(0xFFECEAE4) else Color(0xFF6B6A64),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }

                if (loupeEnabled) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF232320))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(2.5f, 3.5f, 5f).forEach { level ->
                            val selected = loupeZoom == level
                            val label = if (level % 1f == 0f) "${level.toInt()}×" else "${level}×"
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) Color(0xFFECEAE4) else Color.Transparent)
                                    .clickable { loupeZoom = level }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color(0xFF1A1917) else Color(0xFFBDBBB3),
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF232320))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(1f, 2f, 3f).forEach { level ->
                            val selected = kotlin.math.abs(scale - level) < 0.2f
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) Color(0xFFECEAE4) else Color.Transparent)
                                    .clickable {
                                        scale = level
                                        if (level <= 1.01f) pan = Offset.Zero else pan = clampPan(pan, level)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "${level.toInt()}×",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color(0xFF1A1917) else Color(0xFFBDBBB3),
                                )
                            }
                        }
                        if (scale > 1.05f) {
                            Icon(
                                imageVector = Icons.Outlined.ZoomIn,
                                contentDescription = null,
                                tint = Color(0xFF9C9A93),
                                modifier = Modifier
                                    .padding(start = 4.dp, end = 2.dp)
                                    .size(14.dp),
                            )
                            Text(
                                text = "${String.format(java.util.Locale.US, "%.1f", scale)}×",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = Color(0xFFBDBBB3),
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                    }
                }

                if (isPaged && pageCount > 1) {
                    Spacer(modifier = Modifier.width(10.dp))
                    IconButton(
                        onClick = onNextPage,
                        enabled = pageIndex < pageCount - 1,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF232320)),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Next page",
                            tint = if (pageIndex < pageCount - 1) Color(0xFFECEAE4) else Color(0xFF6B6A64),
                        )
                    }
                }
            }
        }
    }
}
