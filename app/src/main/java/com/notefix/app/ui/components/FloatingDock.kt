package com.notefix.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

data class DockDestination(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
)

enum class DockDirection { Top, Middle, Bottom }

/**
 * Floating translucent dock modeled directly on the Magic UI Dock / DockIcon:
 * - Fixed 58dp rounded-2xl (16dp) frosted glass pill with subtle hairline border
 * - Smooth spring magnification (40dp -> 60dp, distance 140dp) with overflow
 * - Tracks both hover pointer movement and touch slide, plus a snappy tap pulse
 */
@Composable
fun FloatingDock(
    items: List<DockDestination>,
    modifier: Modifier = Modifier,
    iconSize: Dp = 40.dp,
    iconMagnification: Dp = 60.dp,
    iconDistance: Dp = 140.dp,
    direction: DockDirection = DockDirection.Middle,
    disableMagnification: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val hPad = 8.dp
    val hPadPx = with(density) { hPad.toPx() }
    val distancePx = with(density) { iconDistance.toPx() }

    // Pointer X in the Row's local coordinate space (Float.POSITIVE_INFINITY when idle)
    var pointerX by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }

    val glassShape = RoundedCornerShape(16.dp)
    val glassBg = if (isDark) {
        Color(0xB8181816) // frosted translucent obsidian
    } else {
        Color(0xCCFFFFFF) // frosted translucent glass
    }
    val glassBorderBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.06f))
        } else {
            listOf(Color.White.copy(alpha = 0.90f), Color.Black.copy(alpha = 0.10f))
        }
    )

    val verticalAlign = when (direction) {
        DockDirection.Top -> Alignment.Top
        DockDirection.Middle -> Alignment.CenterVertically
        DockDirection.Bottom -> Alignment.Bottom
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Note: background/shadow/border applied on a sibling behind the Row so magnified
        // icons (up to 60dp) smoothly overflow the 58dp glass capsule without clipping!
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .pointerInput(hPadPx) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull()
                            when (event.type) {
                                PointerEventType.Move,
                                PointerEventType.Press,
                                PointerEventType.Enter,
                                -> {
                                    if (change != null) {
                                        pointerX = change.position.x - hPadPx
                                    }
                                }
                                PointerEventType.Release,
                                PointerEventType.Exit,
                                -> {
                                    pointerX = Float.POSITIVE_INFINITY
                                }
                                else -> Unit
                            }
                        }
                    }
                },
        ) {
            // Frosted 58dp capsule backdrop
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .shadow(
                        elevation = if (isDark) 12.dp else 10.dp,
                        shape = glassShape,
                        ambientColor = Color.Black.copy(alpha = 0.18f),
                        spotColor = Color.Black.copy(alpha = 0.14f),
                    )
                    .clip(glassShape)
                    .background(glassBg)
                    .border(width = 1.dp, brush = glassBorderBrush, shape = glassShape),
            )

            Row(
                modifier = Modifier
                    .height(58.dp)
                    .padding(horizontal = hPad)
                    .selectableGroup(),
                verticalAlignment = verticalAlign,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { item ->
                    DockIcon(
                        item = item,
                        pointerX = pointerX,
                        baseSize = iconSize,
                        magnifiedSize = if (disableMagnification) iconSize else iconMagnification,
                        distancePx = distancePx,
                        isDark = isDark,
                        onSelect = {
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
    pointerX: Float,
    baseSize: Dp,
    magnifiedSize: Dp,
    distancePx: Float,
    isDark: Boolean,
    onSelect: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var centerX by remember { mutableStateOf<Float?>(null) }
    val tapPulse = remember { Animatable(1f) }
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(item.selected) {
        if (item.selected) {
            tapPulse.snapTo(1f)
            tapPulse.animateTo(
                targetValue = 1.18f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
            )
            tapPulse.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
            )
        }
    }

    val targetSize = remember(pointerX, centerX, baseSize, magnifiedSize, distancePx) {
        val c = centerX
        if (pointerX.isFinite() && c != null && distancePx > 0f) {
            val delta = abs(pointerX - c)
            val fraction = (1f - (delta / distancePx)).coerceIn(0f, 1f)
            // Smooth cosine-like ease matches Magic UI's feel around the cursor
            val eased = fraction * fraction * (3f - 2f * fraction)
            baseSize + (magnifiedSize - baseSize) * eased
        } else {
            baseSize
        }
    }

    // Matches Magic UI spring: { mass: 0.1, stiffness: 150, damping: 12 }
    val animatedSize by animateDpAsState(
        targetValue = targetSize,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = 280f,
        ),
        label = "dock_icon_size_${item.id}",
    )

    val containerBg by animateColorAsState(
        targetValue = if (item.selected) {
            if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(180),
        label = "dock_icon_bg_${item.id}",
    )

    val iconTint by animateColorAsState(
        targetValue = if (item.selected) cs.onSurface else cs.onSurfaceVariant,
        animationSpec = tween(180),
        label = "dock_icon_tint_${item.id}",
    )

    val scaleFactor = (animatedSize.value / baseSize.value) * tapPulse.value

    Box(
        modifier = Modifier
            .size(baseSize)
            .onGloballyPositioned { coords ->
                centerX = coords.positionInParent().x + coords.size.width / 2f
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(baseSize)
                .graphicsLayer {
                    scaleX = scaleFactor
                    scaleY = scaleFactor
                }
                .clip(CircleShape)
                .background(containerBg)
                .selectable(
                    selected = item.selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = {
                        scope.launch {
                            tapPulse.animateTo(
                                targetValue = 0.90f,
                                animationSpec = tween(60),
                            )
                            tapPulse.animateTo(
                                targetValue = 1.18f,
                                animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
                            )
                            tapPulse.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
                            )
                        }
                        onSelect()
                    },
                )
                .testTag("nav_${item.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
