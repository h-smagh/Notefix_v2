package com.notefix.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max

data class DockDestination(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
)

enum class DockDirection { Top, Middle, Bottom }

private val DEFAULT_DOCK_HEIGHT = 58.dp
private val DEFAULT_DOCK_ICON_SIZE = 42.dp
private val DEFAULT_DOCK_MAGNIFICATION = 68.dp
private val DEFAULT_DOCK_DISTANCE = 150.dp

/**
 * Native Compose floating magnifying dock inspired by Magic UI `Dock` / `DockIcon`:
 * - Real frosted glass backdrop blur via Haze 1.6 (`backdrop-blur-md` equivalent on Android 12+
 *   with automatic RenderScript fallback on older Android) and a specular top-lit glass border
 * - Bottom-aligned (`direction = Bottom`) by default so magnified icons pop smoothly upward
 *   above the 58dp capsule while their baseline stays anchored inside the pill
 * - Real layout width expansion (`42dp -> 68dp`) pushes neighboring icons apart smoothly
 * - Bouncy spring physics (`dampingRatio = 0.56f, stiffness = 620f`) with both touch-slide
 *   scrubbing (select on lift) and a brief tap magnification pulse so regular taps feel alive
 */
@Composable
fun FloatingDock(
    items: List<DockDestination>,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    iconSize: Dp = DEFAULT_DOCK_ICON_SIZE,
    iconMagnification: Dp = DEFAULT_DOCK_MAGNIFICATION,
    iconDistance: Dp = DEFAULT_DOCK_DISTANCE,
    direction: DockDirection = DockDirection.Bottom,
    disableMagnification: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    val dockPaddingH = 10.dp
    val dockPaddingV = 8.dp
    val dockGap = 10.dp
    val padHPx = with(density) { dockPaddingH.toPx() }
    val sizePx = with(density) { iconSize.toPx() }
    val gapPx = with(density) { dockGap.toPx() }
    val distancePx = with(density) { iconDistance.toPx() }

    // Pointer X relative to the inner Row (Float.POSITIVE_INFINITY when idle)
    var pointerX by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var rowWidthPx by remember { mutableIntStateOf(0) }
    var lastHapticIndex by remember { mutableIntStateOf(-1) }
    var tapPulseIndex by remember { mutableIntStateOf(-1) }
    var tapPulseNonce by remember { mutableIntStateOf(0) }

    // Brief spring pop pulse on normal taps so mobile users see the dock magnify
    LaunchedEffect(tapPulseNonce) {
        if (tapPulseNonce > 0 && tapPulseIndex in items.indices) {
            delay(175L)
            tapPulseIndex = -1
            pointerX = Float.POSITIVE_INFINITY
        }
    }

    val glassShape = RoundedCornerShape(18.dp)
    val glassTintColor = if (isDark) {
        Color(0xFF0A0A09).copy(alpha = 0.44f)
    } else {
        Color.White.copy(alpha = 0.42f)
    }
    val fallbackBg = if (isDark) {
        Color(0xFF141413).copy(alpha = 0.86f)
    } else {
        Color.White.copy(alpha = 0.86f)
    }
    val glassBorderBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.72f),
                Color.Black.copy(alpha = 0.12f),
            ),
        )
    }

    val verticalAlign = when (direction) {
        DockDirection.Top -> Alignment.Top
        DockDirection.Middle -> Alignment.CenterVertically
        DockDirection.Bottom -> Alignment.Bottom
    }

    fun indexAt(localX: Float): Int {
        if (items.isEmpty() || rowWidthPx <= 0) return -1
        val clamped = localX.coerceIn(0f, rowWidthPx.toFloat())
        val ratio = clamped / rowWidthPx.toFloat()
        return (ratio * items.size).toInt().coerceIn(0, items.lastIndex)
    }

    // Linearly map resting centers across the live Row width to prevent sibling-resize oscillation.
    fun restingCenterFor(index: Int): Float {
        if (items.isEmpty()) return 0f
        if (rowWidthPx > 0) {
            return (index + 0.5f) * (rowWidthPx.toFloat() / items.size.toFloat())
        }
        return index * (sizePx + gapPx) + sizePx / 2f
    }

    val effectivePointerX = if (tapPulseIndex in items.indices && !pointerX.isFinite()) {
        restingCenterFor(tapPulseIndex)
    } else {
        pointerX
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .wrapContentWidth()
                .pointerInput(items.size, padHPx, disableMagnification) {
                    var dragged = false
                    var pressStartX = 0f
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull()
                            when (event.type) {
                                PointerEventType.Enter -> {
                                    if (change != null) {
                                        pointerX = change.position.x - padHPx
                                    }
                                }
                                PointerEventType.Press -> {
                                    if (change != null) {
                                        dragged = false
                                        tapPulseIndex = -1
                                        pressStartX = change.position.x
                                        val localX = change.position.x - padHPx
                                        pointerX = localX
                                        val idx = indexAt(localX)
                                        if (idx >= 0) {
                                            lastHapticIndex = idx
                                        }
                                    }
                                }
                                PointerEventType.Move -> {
                                    if (change != null) {
                                        if (abs(change.position.x - pressStartX) > viewConfiguration.touchSlop) {
                                            dragged = true
                                        }
                                        val localX = change.position.x - padHPx
                                        pointerX = localX
                                        val idx = indexAt(localX)
                                        if (dragged && idx != lastHapticIndex && idx >= 0) {
                                            lastHapticIndex = idx
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                                PointerEventType.Release -> {
                                    if (dragged && change != null) {
                                        val idx = indexAt(change.position.x - padHPx)
                                        if (idx in items.indices) {
                                            items[idx].onClick()
                                        }
                                        change.consume()
                                        pointerX = Float.POSITIVE_INFINITY
                                    } else if (change != null) {
                                        val idx = indexAt(change.position.x - padHPx)
                                        if (idx in items.indices) {
                                            tapPulseIndex = idx
                                            tapPulseNonce++
                                            pointerX = restingCenterFor(idx)
                                        } else {
                                            pointerX = Float.POSITIVE_INFINITY
                                        }
                                    } else {
                                        pointerX = Float.POSITIVE_INFINITY
                                    }
                                    dragged = false
                                    lastHapticIndex = -1
                                }
                                PointerEventType.Exit -> {
                                    dragged = false
                                    lastHapticIndex = -1
                                    if (tapPulseIndex == -1) {
                                        pointerX = Float.POSITIVE_INFINITY
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }
                },
        ) {
            // Frosted glass pill backdrop (tracks expanding Row width dynamically)
            val glassBackdropModifier = Modifier
                .matchParentSize()
                .shadow(
                    elevation = if (isDark) 12.dp else 6.dp,
                    shape = glassShape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.24f else 0.10f),
                )
                .clip(glassShape)
                .let { base ->
                    if (hazeState != null) {
                        base.hazeEffect(
                            state = hazeState,
                            style = HazeStyle(
                                backgroundColor = cs.background,
                                blurRadius = 18.dp,
                                tint = HazeTint(color = glassTintColor),
                            ),
                        ) {
                            noiseFactor = 0.04f
                        }
                    } else {
                        base.background(fallbackBg)
                    }
                }
                .border(width = 1.dp, brush = glassBorderBrush, shape = glassShape)

            Box(modifier = glassBackdropModifier)

            Row(
                modifier = Modifier
                    .height(DEFAULT_DOCK_HEIGHT)
                    .padding(
                        start = dockPaddingH,
                        end = dockPaddingH,
                        top = if (direction == DockDirection.Top) dockPaddingV else 0.dp,
                        bottom = if (direction == DockDirection.Bottom) dockPaddingV else 0.dp,
                    )
                    .onSizeChanged { rowWidthPx = it.width }
                    .selectableGroup(),
                verticalAlignment = verticalAlign,
                horizontalArrangement = Arrangement.spacedBy(dockGap),
            ) {
                items.forEachIndexed { index, item ->
                    DockIcon(
                        item = item,
                        mouseX = effectivePointerX,
                        iconCenterX = restingCenterFor(index),
                        size = iconSize,
                        magnification = iconMagnification,
                        distancePx = distancePx,
                        direction = direction,
                        disableMagnification = disableMagnification,
                        isDark = isDark,
                        onClick = {
                            if (!item.selected) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            item.onClick()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DockIcon(
    item: DockDestination,
    mouseX: Float,
    iconCenterX: Float,
    size: Dp,
    magnification: Dp,
    distancePx: Float,
    direction: DockDirection,
    disableMagnification: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val itemPadding = max(6f, size.value * 0.2f).dp

    // Exact Magic UI linear falloff: [-distance, 0, distance] -> [size, targetSize, size]
    val targetSize = remember(mouseX, iconCenterX, size, magnification, distancePx, disableMagnification) {
        if (disableMagnification || !mouseX.isFinite() || distancePx <= 0f) {
            size
        } else {
            val dist = abs(mouseX - iconCenterX)
            val t = (1f - dist / distancePx).coerceIn(0f, 1f)
            size + (magnification - size) * t
        }
    }

    // Playful bouncy spring so icons noticeably pop and settle like a macOS / Magic UI dock
    val scaleSize by animateDpAsState(
        targetValue = targetSize,
        animationSpec = spring(
            dampingRatio = 0.56f,
            stiffness = 620f,
        ),
        label = "dock_icon_size_${item.id}",
    )

    val containerBg by animateColorAsState(
        targetValue = if (item.selected) {
            if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.09f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(160),
        label = "dock_icon_bg_${item.id}",
    )

    val iconTint by animateColorAsState(
        targetValue = if (item.selected) cs.onSurface else cs.onSurfaceVariant,
        animationSpec = tween(160),
        label = "dock_icon_tint_${item.id}",
    )

    val anchorAlign = when (direction) {
        DockDirection.Top -> Alignment.Top
        DockDirection.Middle -> Alignment.CenterVertically
        DockDirection.Bottom -> Alignment.Bottom
    }

    // Real horizontal layout expansion pushes neighbors apart smoothly while unbounded
    // vertical anchoring lets magnified icons rise cleanly upward above the capsule.
    Box(
        modifier = Modifier
            .width(scaleSize.coerceAtLeast(size))
            .height(size)
            .wrapContentHeight(align = anchorAlign, unbounded = true),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .requiredSize(scaleSize.coerceAtLeast(size))
                .clip(CircleShape)
                .background(containerBg)
                .selectable(
                    selected = item.selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                )
                .padding(itemPadding)
                .testTag("nav_${item.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = iconTint,
                modifier = Modifier.size((scaleSize - itemPadding * 2).coerceAtLeast(20.dp)),
            )
        }
    }
}
