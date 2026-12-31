package com.notefix.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.notefix.app.ui.theme.JetBrainsMonoFamily
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Native Jetpack Compose port of the Magic UI / Aceternity `Lens` component:
 * - Default `zoomFactor = 2f`, `lensSize = 150.dp`, `ariaLabel = "Zoom Area"`
 * - Reveals the zoomed region **in place** directly under the pointer inside a crisp
 *   circular mask (no offset grey loupe, no crosshair clutter, no dark zoom badge)
 * - Auto-activates immediately on mouse / S Pen hover even when [loupeEnabled] is false
 * - When [loupeEnabled] is true, touch dragging also moves the lens smoothly
 * - Smooth enter/exit scale & opacity animation (`0.58 -> 1.0 -> 0.8`)
 */
@Composable
fun MagnifyingPreviewImage(
    bitmap: Bitmap,
    contentDescription: String,
    loupeEnabled: Boolean,
    loupeZoom: Float = 2f,
    loupeDiameter: Dp = 150.dp,
    onTapWhenLoupeOff: (() -> Unit)? = null,
    imageModifier: Modifier = Modifier,
    lensClipShape: androidx.compose.ui.graphics.Shape? = null,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val diameterPx = with(density) { loupeDiameter.toPx() }
    val baseRadiusPx = diameterPx / 2f

    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var lastPointerPos by remember { mutableStateOf(Offset.Zero) }
    var isLensVisible by remember { mutableStateOf(false) }

    LaunchedEffect(loupeEnabled) {
        if (!loupeEnabled) {
            isLensVisible = false
        }
    }

    val lensAlpha by animateFloatAsState(
        targetValue = if (isLensVisible) 1f else 0f,
        animationSpec = tween(durationMillis = if (isLensVisible) 180 else 160, easing = FastOutSlowInEasing),
        label = "lens_alpha",
    )
    val lensScale by animateFloatAsState(
        targetValue = if (isLensVisible) 1f else 0.72f,
        animationSpec = tween(durationMillis = if (isLensVisible) 220 else 170, easing = FastOutSlowInEasing),
        label = "lens_scale",
    )

    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    Box(
        modifier = modifier
            .onSizeChanged { boxSize = it }
            .semantics { this.contentDescription = if (loupeEnabled) "Zoom Area" else contentDescription }
            .let { base ->
                if (!loupeEnabled && onTapWhenLoupeOff != null) {
                    base.clickable(onClick = onTapWhenLoupeOff)
                } else {
                    base
                }
            }
            .pointerInput(loupeEnabled, bitmap) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        val isHoverPointer = change.type == PointerType.Mouse || change.type == PointerType.Stylus
                        when (event.type) {
                            PointerEventType.Enter -> {
                                if (isHoverPointer || loupeEnabled) {
                                    lastPointerPos = change.position
                                    isLensVisible = true
                                }
                            }
                            PointerEventType.Press -> {
                                if (loupeEnabled) {
                                    lastPointerPos = change.position
                                    isLensVisible = true
                                }
                            }
                            PointerEventType.Move -> {
                                if (isHoverPointer) {
                                    lastPointerPos = change.position
                                    isLensVisible = true
                                    if (loupeEnabled && change.pressed) change.consume()
                                } else if (loupeEnabled && change.pressed) {
                                    lastPointerPos = change.position
                                    isLensVisible = true
                                    change.consume()
                                }
                            }
                            PointerEventType.Release -> {
                                if (!isHoverPointer) {
                                    isLensVisible = false
                                }
                            }
                            PointerEventType.Exit -> {
                                isLensVisible = false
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

        if (lensAlpha > 0.01f && boxSize.width > 0 && boxSize.height > 0 &&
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

            // In-place circular Lens mask centered directly at the pointer (clip only — never redraw border/shadow)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .let { if (lensClipShape != null) it.clip(lensClipShape) else it },
            ) {
                val radius = baseRadiusPx * lensScale
                if (radius <= 1f) return@Canvas

                val center = Offset(
                    x = lastPointerPos.x.coerceIn(0f, size.width),
                    y = lastPointerPos.y.coerceIn(0f, size.height),
                )
                val ovalRect = Rect(
                    left = center.x - radius,
                    top = center.y - radius,
                    right = center.x + radius,
                    bottom = center.y + radius,
                )
                val lensPath = Path().apply { addOval(ovalRect) }

                clipPath(lensPath) {
                    // Clean paper backdrop inside lens when zoomed near page corners
                    drawRect(
                        color = Color(0xFFF6F5F1).copy(alpha = lensAlpha),
                        topLeft = ovalRect.topLeft,
                        size = ovalRect.size,
                    )

                    val bmpCenterX = (center.x - drawnLeft) / fitScale
                    val bmpCenterY = (center.y - drawnTop) / fitScale

                    val srcHalfW = radius / (fitScale * loupeZoom)
                    val srcHalfH = radius / (fitScale * loupeZoom)

                    val srcLeft = bmpCenterX - srcHalfW
                    val srcTop = bmpCenterY - srcHalfH
                    val srcRight = bmpCenterX + srcHalfW
                    val srcBottom = bmpCenterY + srcHalfH

                    val clampedLeft = srcLeft.coerceIn(0f, bmpW)
                    val clampedTop = srcTop.coerceIn(0f, bmpH)
                    val clampedRight = srcRight.coerceIn(0f, bmpW)
                    val clampedBottom = srcBottom.coerceIn(0f, bmpH)

                    val maxBmpW = imageBitmap.width.coerceAtLeast(1)
                    val maxBmpH = imageBitmap.height.coerceAtLeast(1)
                    val srcX = clampedLeft.roundToInt().coerceIn(0, maxBmpW - 1)
                    val srcY = clampedTop.roundToInt().coerceIn(0, maxBmpH - 1)
                    val srcW = (clampedRight.roundToInt() - srcX).coerceIn(1, maxBmpW - srcX)
                    val srcH = (clampedBottom.roundToInt() - srcY).coerceIn(1, maxBmpH - srcY)

                    val spanW = (srcRight - srcLeft).coerceAtLeast(1f)
                    val spanH = (srcBottom - srcTop).coerceAtLeast(1f)
                    val dstLeft = (ovalRect.left + (clampedLeft - srcLeft) / spanW * ovalRect.width).roundToInt()
                    val dstTop = (ovalRect.top + (clampedTop - srcTop) / spanH * ovalRect.height).roundToInt()
                    val dstRight = (ovalRect.left + (clampedRight - srcLeft) / spanW * ovalRect.width).roundToInt()
                    val dstBottom = (ovalRect.top + (clampedBottom - srcTop) / spanH * ovalRect.height).roundToInt()
                    val dstW = (dstRight - dstLeft).coerceAtLeast(1)
                    val dstH = (dstBottom - dstTop).coerceAtLeast(1)

                    drawImage(
                        image = imageBitmap,
                        srcOffset = IntOffset(srcX, srcY),
                        srcSize = IntSize(srcW, srcH),
                        dstOffset = IntOffset(dstLeft, dstTop),
                        dstSize = IntSize(dstW, dstH),
                        alpha = lensAlpha,
                        filterQuality = FilterQuality.High,
                    )
                }

                // Subtle clean edge ring so the circular lens boundary is easy to track
                drawCircle(
                    color = Color.Black.copy(alpha = 0.18f * lensAlpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.65f * lensAlpha),
                    radius = (radius - 1.dp.toPx()).coerceAtLeast(1f),
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
    }
}

/**
 * Fullscreen interactive inspector for Export Studio previews with:
 * - Pinch-to-zoom (1×–5×), double-tap zoom (1× ↔ 2×), and clamped drag panning
 * - In-place Magic UI `Lens` mode (`2×`, `3×`, `4×`) supporting touch drag and hover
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
    var loupeZoom by remember { mutableFloatStateOf(2f) }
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
                            contentDescription = "Toggle Zoom Area lens",
                            tint = if (loupeEnabled) Color(0xFF1A1917) else Color(0xFFECEAE4),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (loupeEnabled) "Lens on" else "Lens",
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
                                                scale = 2f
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
                        loupeDiameter = 172.dp,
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
                        listOf(2f, 3f, 4f).forEach { level ->
                            val selected = loupeZoom == level
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) Color(0xFFECEAE4) else Color.Transparent)
                                    .clickable { loupeZoom = level }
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
                            val selected = abs(scale - level) < 0.2f
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) Color(0xFFECEAE4) else Color.Transparent)
                                    .clickable {
                                        scale = level
                                        pan = if (level <= 1.01f) Offset.Zero else clampPan(pan, level)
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
