package com.reelweft.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRowScope
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.reelweft.ui.focusOutline
import com.reelweft.ui.rememberInteractionMotion

/**
 * Surface with spring press feedback and a high-contrast TV focus ring. Use this
 * instead of a plain clickable Surface for cards, menu rows and settings rows.
 */
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.large,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    border: BorderStroke? = null,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    pressedScale: Float = 0.985f,
    focusedScale: Float = 1.02f,
    focusRingColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val ringColor = focusRingColor ?: MaterialTheme.colorScheme.primary
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = pressedScale,
        focusedScale = focusedScale,
    )
    Surface(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = motion.scale.value
            scaleY = motion.scale.value
        },
        enabled = enabled,
        shape = shape,
        color = color,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = if (motion.focused) BorderStroke(3.dp, ringColor) else border,
        interactionSource = interaction,
        content = content,
    )
}

/** Single-choice segmented button with press motion, a clear selected tick and a TV focus ring. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SingleChoiceSegmentedButtonRowScope.FocusSegmentedButton(
    selected: Boolean,
    onClick: () -> Unit,
    shape: Shape,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.97f,
        focusedScale = 1.035f,
    )
    // Draw the focus ring and default outline through Surface's border so it
    // follows the segmented item's visible 40dp shape instead of the 48dp
    // minimum touch target box, which looked like a misplaced rectangle on
    // phones (and TV when focused).
    val border = if (motion.focused) {
        BorderStroke(3.dp, colors.primary)
    } else {
        SegmentedButtonDefaults.borderStroke(colors.outline)
    }
    SegmentedButton(
        selected = selected,
        onClick = onClick,
        shape = shape,
        modifier = modifier.graphicsLayer {
            scaleX = motion.scale.value
            scaleY = motion.scale.value
        },
        enabled = enabled,
        border = border,
        interactionSource = interaction,
        label = { Text(label, maxLines = 1) },
    )
}

/** Filter chip with a visible focus ring and press lift for TV remotes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.96f,
        focusedScale = 1.045f,
    )
    val border = when {
        motion.focused -> BorderStroke(3.dp, colors.primary)
        selected -> BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.65f))
        else -> BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f))
    }
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = modifier.graphicsLayer {
            scaleX = motion.scale.value
            scaleY = motion.scale.value
        },
        enabled = enabled,
        shape = shape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = colors.secondaryContainer,
            selectedLabelColor = colors.onSecondaryContainer,
            containerColor = colors.surfaceContainerLow,
            labelColor = colors.onSurfaceVariant,
        ),
        border = border,
        interactionSource = interaction,
    )
}

/** Switch with a focus outline around the track instead of relying on a faint state layer. */
@Composable
fun FocusSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.92f,
        focusedScale = 1.08f,
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .then(if (motion.focused) Modifier.border(3.dp, colors.primary, CircleShape) else Modifier)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            interactionSource = interaction,
        )
    }
}

/**
 * Whole-row switch setting. The row is the focus target so TV users can see a
 * large outline and click/OK to toggle without hunting for the small switch.
 */
@Composable
fun PreferenceSwitchRow(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.985f,
        focusedScale = 1.012f,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .clip(shape)
            .focusOutline(motion.focused, shape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = LocalIndication.current,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.42f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                detail,
                color = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.5f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
        )
    }
}

@Composable
fun FocusButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.large,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.965f,
        focusedScale = 1.025f,
    )
    Button(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .focusOutline(motion.focused, shape),
        enabled = enabled,
        shape = shape,
        interactionSource = interaction,
        content = content,
    )
}

@Composable
fun FocusOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.large,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.965f,
        focusedScale = 1.025f,
    )
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .focusOutline(motion.focused, shape),
        enabled = enabled,
        shape = shape,
        interactionSource = interaction,
        content = content,
    )
}

@Composable
fun FocusFilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.large,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.965f,
        focusedScale = 1.025f,
    )
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .focusOutline(motion.focused, shape),
        enabled = enabled,
        shape = shape,
        interactionSource = interaction,
        content = content,
    )
}

@Composable
fun FocusTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.large,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.95f,
        focusedScale = 1.04f,
    )
    TextButton(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .focusOutline(motion.focused, shape),
        enabled = enabled,
        shape = shape,
        interactionSource = interaction,
        content = content,
    )
}

@Composable
fun FocusIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    focusRingColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.9f,
        focusedScale = 1.08f,
    )
    IconButton(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .focusOutline(motion.focused, CircleShape, color = focusRingColor),
        enabled = enabled,
        colors = colors,
        interactionSource = interaction,
        content = content,
    )
}

@Composable
fun FocusFilledIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(),
    focusRingColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.9f,
        focusedScale = 1.08f,
    )
    FilledIconButton(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .focusOutline(motion.focused, shape, color = focusRingColor),
        enabled = enabled,
        shape = shape,
        colors = colors,
        interactionSource = interaction,
        content = content,
    )
}

@Composable
fun FocusFilledTonalIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
    focusRingColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        enabled = enabled,
        pressedScale = 0.9f,
        focusedScale = 1.08f,
    )
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .focusOutline(motion.focused, shape, color = focusRingColor),
        enabled = enabled,
        shape = shape,
        colors = colors,
        interactionSource = interaction,
        content = content,
    )
}
