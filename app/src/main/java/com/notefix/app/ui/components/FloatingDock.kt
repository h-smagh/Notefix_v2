package com.notefix.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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

private val DEFAULT_DOCK_ICON_SIZE = 40.dp
private val DEFAULT_DOCK_MAGNIFICATION = 60.dp
private val DEFAULT_DOCK_DISTANCE = 140.dp

/**
 * Native Compose port of the Magic UI `Dock` / `DockIcon`:
 * - Fixed 58dp rounded-2xl (16dp) translucent border pill with p-2 (8dp) and gap-2 (8dp)
 * - Real layout width/height expansion (`40dp -> 60dp`) so neighboring icons push apart
 *   smoothly and the dock capsule breathes horizontally as you hover or slide across it
 * - Linear triangle falloff `[-distance, 0, distance] -> [size, magnification, size]`
 * - Spring physics matched to `{ mass: 0.1, stiffness: 150, damping: 12 }`
 * - Supports both mouse/stylus hover and Android touch-slide scrubbing (select on lift)
 */
@Composable
fun FloatingDock(
    items: List<DockDestination>,
    modifier: Modifier = Modifier,
    iconSize: Dp = DEFAULT_DOCK_ICON_SIZE,
    iconMagnification: Dp = DEFAULT_DOCK_MAGNIFICATION,
    iconDistance: Dp = DEFAULT_DOCK_DISTANCE,
    direction: DockDirection = DockDirection.Middle,
    disableMagnification: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    val dockPadding = 8.dp
    val dockGap = 8.dp
    val padPx = with(density) { dockPadding.toPx() }
    val sizePx = with(density) { iconSize.toPx() }
    val gapPx = with(density) { dockGap.toPx() }
    val distancePx = with(density) { iconDistance.toPx() }

    // Pointer X relative to the inner Row (Float.POSITIVE_INFINITY when idle)
    var pointerX by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var rowWidthPx by remember { mutableIntStateOf(0) }
    var lastHapticIndex by remember { mutableIntStateOf(-1) }

    val glassShape = RoundedCornerShape(16.dp)
    val glassBg = if (isDark) {
        Color(0xB8000000) // matches dark:bg-black/10 frosted pill with legibility
    } else {
        Color(0xD9FFFFFF) // matches bg-white/10 frosted pill cleanly on alabaster
    }
    val glassBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }

    val verticalAlign = when (direction) {
        DockDirection.Top -> Alignment.Top
        DockDirection.Middle -> Alignment.CenterVertically
        DockDirection.Bottom -> Alignment.Bottom
    }

    // Compute which icon index corresponds to a local Row X position (feedback-loop free)
    fun indexAt(localX: Float): Int {
        if (items.isEmpty() || rowWidthPx <= 0) return -1
        val clamped = localX.coerceIn(0f, rowWidthPx.toFloat())
        val ratio = clamped / rowWidthPx.toFloat()
        return (ratio * items.size).toInt().coerceIn(0, items.lastIndex)
    }

    // Compute resting center X for item index `i` mapped linearly across the live Row width
    // so resizing siblings never cause feedback jitter/oscillation.
    fun restingCenterFor(index: Int): Float {
        if (items.isEmpty()) return 0f
        if (rowWidthPx > 0) {
            return (index + 0.5f) * (rowWidthPx.toFloat() / items.size.toFloat())
        }
        return index * (sizePx + gapPx) + sizePx / 2f
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .wrapContentWidth()
                .pointerInput(items.size, padPx, disableMagnification) {
                    var dragged = false
                    var pressStartX = 0f
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull()
                            when (event.type) {
                                PointerEventType.Enter -> {
                                    if (change != null) {
                                        pointerX = change.position.x - padPx
                                    }
                                }
                                PointerEventType.Press -> {
                                    if (change != null) {
                                        dragged = false
                                        pressStartX = change.position.x
                                        val localX = change.position.x - padPx
                                        pointerX = localX
                                        val idx = indexAt(localX)
                                        if (idx != lastHapticIndex && idx >= 0) {
                                            lastHapticIndex = idx
                                        }
                                    }
                                }
                                PointerEventType.Move -> {
                                    if (change != null) {
                                        if (abs(change.position.x - pressStartX) > viewConfiguration.touchSlop) {
                                            dragged = true
                                        }
                                        val localX = change.position.x - padPx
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
                                        val idx = indexAt(change.position.x - padPx)
                                        if (idx in items.indices) {
                                            items[idx].onClick()
                                        }
                                        change.consume()
                                    }
                                    dragged = false
                                    lastHapticIndex = -1
                                    pointerX = Float.POSITIVE_INFINITY
                                }
                                PointerEventType.Exit -> {
                                    dragged = false
                                    lastHapticIndex = -1
                                    pointerX = Float.POSITIVE_INFINITY
                                }
                                else -> Unit
                            }
                        }
                    }
                },
        ) {
            // Rounded-2xl 58dp frosted pill backdrop (matches width of expanding Row dynamically)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .shadow(
                        elevation = if (isDark) 10.dp else 4.dp,
                        shape = glassShape,
                        ambientColor = Color.Black.copy(alpha = 0.12f),
                        spotColor = Color.Black.copy(alpha = 0.08f),
                    )
                    .clip(glassShape)
                    .background(glassBg)
                    .border(width = 1.dp, color = glassBorderColor, shape = glassShape),
            )

            Row(
                modifier = Modifier
                    .height(58.dp)
                    .padding(horizontal = dockPadding)
                    .onSizeChanged { rowWidthPx = it.width }
                    .selectableGroup(),
                verticalAlignment = verticalAlign,
                horizontalArrangement = Arrangement.spacedBy(dockGap),
            ) {
                items.forEachIndexed { index, item ->
                    DockIcon(
                        item = item,
                        mouseX = pointerX,
                        iconCenterX = restingCenterFor(index),
                        size = iconSize,
                        magnification = iconMagnification,
                        distancePx = distancePx,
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

    // Spring matched to motion/react { mass: 0.1, stiffness: 150, damping: 12 }
    // (k/m = 1500, damping > critical -> crisp smooth glide with zero bounce)
    val scaleSize by animateDpAsState(
        targetValue = targetSize,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 1500f,
        ),
        label = "dock_icon_size_${item.id}",
    )

    val containerBg by animateColorAsState(
        targetValue = if (item.selected) {
            if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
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

    // Real layout width/height expansion lets neighboring icons push apart smoothly,
    // and requiredSize allows 60dp height to overflow the 58dp capsule without clipping.
    Box(
        modifier = Modifier
            .width(scaleSize)
            .height(scaleSize)
            .requiredSize(scaleSize)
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
            modifier = Modifier.size((scaleSize - itemPadding * 2).coerceAtLeast(18.dp)),
        )
    }
}
