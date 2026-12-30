package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.digitTextStyle

@Composable
fun DurationStepperRow(
    label: String,
    valueMinutes: Int,
    accentColor: Color,
    valueRange: IntRange,
    stepMinutes: Int = 5,
    quickPresets: List<Int> = emptyList(),
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeStep = stepMinutes.coerceAtLeast(1)
    val clampedValue = valueMinutes.coerceIn(valueRange)
    val rangeSpan = (valueRange.last - valueRange.first).coerceAtLeast(0)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            val next = (clampedValue - safeStep).coerceIn(valueRange)
                            if (next != clampedValue) onValueChange(next)
                        },
                        enabled = clampedValue > valueRange.first,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = accentColor
                        ),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.cd_decrease),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = clampedValue.toString(),
                                style = digitTextStyle(22, FontWeight.Bold),
                                color = accentColor
                            )
                        }
                        Text(
                            text = stringResource(R.string.minutes_unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            val next = (clampedValue + safeStep).coerceIn(valueRange)
                            if (next != clampedValue) onValueChange(next)
                        },
                        enabled = clampedValue < valueRange.last,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = accentColor
                        ),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_increase),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (rangeSpan > 0) {
                Slider(
                    value = clampedValue.toFloat(),
                    onValueChange = { raw ->
                        val snapped = (kotlin.math.round(raw / safeStep).toInt() * safeStep).coerceIn(valueRange)
                        if (snapped != clampedValue) {
                            onValueChange(snapped)
                        }
                    },
                    valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = accentColor.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (quickPresets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(quickPresets) { preset ->
                        val selected = preset == valueMinutes
                        FilterChip(
                            selected = selected,
                            onClick = { onValueChange(preset.coerceIn(valueRange)) },
                            label = {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    val labelText = when (preset) {
                                        135 -> "135m (2/15)"
                                        150 -> "150m (2/5)"
                                        else -> "${preset}m"
                                    }
                                    Text(
                                        text = labelText,
                                        style = digitTextStyle(12, FontWeight.SemiBold)
                                    )
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor.copy(alpha = 0.22f),
                                selectedLabelColor = accentColor,
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        }
    }
}
