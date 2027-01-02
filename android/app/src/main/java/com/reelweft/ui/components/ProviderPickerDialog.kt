package com.reelweft.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.reelweft.data.PROVIDER_OPTIONS
import com.reelweft.data.ProviderOption
import com.reelweft.data.normalizeProviderId
import com.reelweft.ui.focusOutline
import com.reelweft.ui.rememberInteractionMotion

@Composable
fun ProviderPickerDialog(
    selectedId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    options: List<ProviderOption> = PROVIDER_OPTIONS,
) {
    val colors = MaterialTheme.colorScheme
    val current = normalizeProviderId(selectedId)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Default search provider") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "Used when Search opens. You can still switch providers on the Search screen.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                val rowShape = MaterialTheme.shapes.large
                options.forEach { option ->
                    val interaction = remember { MutableInteractionSource() }
                    val motion = rememberInteractionMotion(
                        interactionSource = interaction,
                        pressedScale = 0.98f,
                        focusedScale = 1.02f,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .graphicsLayer {
                                scaleX = motion.scale.value
                                scaleY = motion.scale.value
                            }
                            .background(
                                if (motion.focused) colors.secondaryContainer else Color.Transparent,
                                rowShape,
                            )
                            .focusOutline(motion.focused, rowShape)
                            .clip(rowShape)
                            .clickable(
                                interactionSource = interaction,
                                indication = LocalIndication.current,
                            ) { onSelect(option.id) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = option.id == current,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = colors.primary,
                                unselectedColor = colors.outline,
                            ),
                        )
                        Text(
                            option.label,
                            color = if (motion.focused) colors.onSecondaryContainer else colors.onSurface,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            FocusTextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}
