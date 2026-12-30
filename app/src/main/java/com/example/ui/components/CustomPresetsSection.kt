package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ShiftScheduleEngine
import com.example.model.CustomShiftPreset
import com.example.model.ShiftConfig
import com.example.ui.theme.ShiftTheme
import com.example.ui.theme.digitTextStyle

@Composable
fun CustomPresetsContent(
    config: ShiftConfig,
    onSavePreset: (slotId: Int, name: String) -> Unit,
    onApplyPreset: (slotId: Int) -> Unit,
    onRenamePreset: (slotId: Int, newName: String) -> Unit,
    onDeletePreset: (slotId: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = ShiftTheme.palette
    var editingSlotId by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.custom_presets_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )

        for (slotId in 0..2) {
            val saved = config.customPresets.firstOrNull { it.slotId == slotId }
            val slotLabel = stringResource(R.string.custom_preset_slot_label, slotId + 1)

            if (saved == null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_preset_slot_$slotId")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = slotLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.custom_preset_empty),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }

                        OutlinedButton(
                            onClick = { editingSlotId = slotId },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("custom_preset_save_btn_$slotId")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                tint = palette.workBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.custom_preset_save_btn),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.workBright,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                val activeMode = saved.modes.firstOrNull { it.id == saved.activeModeId } ?: saved.modes.first()
                val rangeText = "${ShiftScheduleEngine.formatClockHHMM(saved.shiftStartHour, saved.shiftStartMinute)} → ${
                    ShiftScheduleEngine.formatClockHHMM(saved.shiftEndHour, saved.shiftEndMinute)
                }"
                val isCurrentMatch = config.shiftStartHour == saved.shiftStartHour &&
                    config.shiftStartMinute == saved.shiftStartMinute &&
                    config.shiftEndHour == saved.shiftEndHour &&
                    config.shiftEndMinute == saved.shiftEndMinute &&
                    config.activeModeId == saved.activeModeId &&
                    config.firstRestMinutes == saved.firstRestMinutes &&
                    config.manualScheduleMode == saved.manualScheduleMode &&
                    config.modes == saved.modes

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isCurrentMatch) palette.workContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        width = if (isCurrentMatch) 1.5.dp else 1.dp,
                        color = if (isCurrentMatch) palette.work else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_preset_slot_$slotId")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isCurrentMatch) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.workBright,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = saved.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isCurrentMatch) palette.onWorkContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = rangeText,
                                            style = digitTextStyle(12, FontWeight.SemiBold),
                                            color = palette.textMuted,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = "• ${activeMode.name} (${activeMode.workMinutes}/${activeMode.restMinutes})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { editingSlotId = slotId },
                                    modifier = Modifier.testTag("custom_preset_edit_btn_$slotId")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.custom_preset_edit_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onDeletePreset(slotId)
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.custom_preset_deleted_toast),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier.testTag("custom_preset_delete_btn_$slotId")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.custom_preset_delete_cd),
                                        tint = palette.shiftEnd,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onApplyPreset(slotId)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.custom_preset_applied_toast, saved.name),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCurrentMatch) palette.work else MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("custom_preset_apply_btn_$slotId")
                        ) {
                            Text(
                                text = stringResource(R.string.custom_preset_apply_btn),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }

    editingSlotId?.let { slotId ->
        val existing: CustomShiftPreset? = config.customPresets.firstOrNull { it.slotId == slotId }
        CustomPresetNameDialog(
            slotId = slotId,
            existing = existing,
            onDismiss = { editingSlotId = null },
            onRenameOnly = { newName ->
                onRenamePreset(slotId, newName)
                editingSlotId = null
                Toast.makeText(
                    context,
                    context.getString(R.string.custom_preset_saved_toast, newName),
                    Toast.LENGTH_SHORT
                ).show()
            },
            onSaveCurrent = { newName ->
                val finalName = newName.trim().ifBlank { context.getString(R.string.custom_preset_slot_label, slotId + 1) }
                onSavePreset(slotId, finalName)
                editingSlotId = null
                Toast.makeText(
                    context,
                    context.getString(R.string.custom_preset_saved_toast, finalName),
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}

@Composable
private fun CustomPresetNameDialog(
    slotId: Int,
    existing: CustomShiftPreset?,
    onDismiss: () -> Unit,
    onRenameOnly: (String) -> Unit,
    onSaveCurrent: (String) -> Unit,
) {
    val defaultName = existing?.name ?: stringResource(R.string.custom_preset_slot_label, slotId + 1)
    var nameText by remember(slotId, existing?.name) { mutableStateOf(defaultName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.custom_preset_rename_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { if (it.length <= 24) nameText = it },
                    label = { Text(stringResource(R.string.custom_preset_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_preset_name_input")
                )
                if (existing != null) {
                    OutlinedButton(
                        onClick = { onSaveCurrent(nameText) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("custom_preset_overwrite_button")
                    ) {
                        Text(
                            text = stringResource(R.string.custom_preset_overwrite_btn),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = nameText.trim()
                    if (existing != null) {
                        if (trimmed.isNotEmpty()) onRenameOnly(trimmed) else onDismiss()
                    } else {
                        onSaveCurrent(nameText)
                    }
                },
                modifier = Modifier.testTag("custom_preset_dialog_confirm")
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
