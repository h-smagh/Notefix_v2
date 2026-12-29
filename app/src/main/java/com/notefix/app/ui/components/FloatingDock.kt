package com.notefix.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.notefix.app.ui.theme.LocalNoteFixColors
import kotlin.math.abs

data class DockDestination(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
)

/**
 * Floating macOS/Magic-UI style dock with smooth spring magnification
 * responding to both touch slide and hover pointer movement.
 */
@Composable
fun FloatingDock(
    items: List<DockDestination>,
    modifier: Modifier = Modifier,
    iconSize: Dp = 40.dp,
    iconMagnification: Dp = 50.dp,
    iconDistance: Dp = 110.dp,
) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val hPad = 10.dp
    val hPadPx = with(density) { hPad.toPx() }
    val distancePx = with(density) { iconDistance.toPx() }

    // Pointer X in the Row's local coordinate space (Float.POSITIVE_INFINITY when idle)
    var pointerX by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 14.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.headerSurface.copy(alpha = 0.94f),
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, cs.outline),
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
            Row(
                modifier = Modifier
                    .height(68.dp)
                    .padding(horizontal = hPad, vertical = 6.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { item ->
                    DockIcon(
                        item = item,
                        pointerX = pointerX,
                        baseSize = iconSize,
                        magnifiedSize = iconMagnification,
                        distancePx = distancePx,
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
    onSelect: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    var centerX by remember { mutableStateOf<Float?>(null) }

    val targetSize = remember(pointerX, centerX, baseSize, magnifiedSize, distancePx, item.selected) {
        val c = centerX
        if (pointerX.isFinite() && c != null && distancePx > 0f) {
            val delta = abs(pointerX - c)
            val fraction = (1f - (delta / distancePx)).coerceIn(0f, 1f)
            baseSize + (magnifiedSize - baseSize) * fraction
        } else {
            if (item.selected) baseSize + 2.dp else baseSize
        }
    }

    val animatedSize by animateDpAsState(
        targetValue = targetSize,
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = Spring.StiffnessLow * 1.4f,
        ),
        label = "dock_icon_size_${item.id}",
    )

    val containerBg by animateColorAsState(
        targetValue = if (item.selected) colors.accentContainer else Color.Transparent,
        animationSpec = tween(180),
        label = "dock_icon_bg_${item.id}",
    )
    val iconTint by animateColorAsState(
        targetValue = if (item.selected) colors.onAccentContainer else cs.onSurfaceVariant,
        animationSpec = tween(180),
        label = "dock_icon_tint_${item.id}",
    )

    val glyphSize = (animatedSize.value * 0.50f).coerceIn(20f, 28f).dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
        modifier = Modifier.onGloballyPositioned { coords ->
            centerX = coords.positionInParent().x + coords.size.width / 2f
        },
    ) {
        Box(
            modifier = Modifier
                .size(animatedSize)
                .clip(CircleShape)
                .background(containerBg)
                .selectable(
                    selected = item.selected,
                    role = Role.Tab,
                    onClick = onSelect,
                )
                .testTag("nav_${item.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = iconTint,
                modifier = Modifier.size(glyphSize),
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .width(if (item.selected) 5.dp else 0.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(if (item.selected) cs.primary else Color.Transparent),
        )
    }
}
