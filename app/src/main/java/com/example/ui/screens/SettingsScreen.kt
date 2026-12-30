package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.domain.PersianCalendarUtil
import com.example.domain.ShiftScheduleEngine
import com.example.export.ShiftTableExporter
import com.example.model.AlertKind
import com.example.model.MelodyStyle
import com.example.model.RestModeConfig
import com.example.model.ShiftConfig
import com.example.model.ShiftGreetingKind
import com.example.model.ShiftPhaseType
import com.example.model.SoundProfile
import com.example.ui.components.CustomPresetsContent
import com.example.ui.components.RestModeEditorContent
import com.example.ui.theme.ShiftTheme
import com.example.ui.theme.digitTextStyle

@Composable
fun SettingsScreen(
    config: ShiftConfig,
    previewingKey: String?,
    onUpdateMode: (RestModeConfig) -> Unit,
    onSelectActiveMode: (Int) -> Unit,
    onSetManualScheduleMode: (Boolean) -> Unit,
    onSetFirstRestMinutes: (Int) -> Unit,
    onApplySmartCycle: (workMinutes: Int, restMinutes: Int) -> Unit,
    onUpdateManualOpening: (modeId: Int, startPhase: ShiftPhaseType, openingDurationMinutes: Int) -> Unit,
    onResetModeToSmart: (modeId: Int) -> Unit,
    onWorkMelodyChange: (MelodyStyle) -> Unit,
    onRestMelodyChange: (MelodyStyle) -> Unit,
    onEndMelodyChange: (MelodyStyle) -> Unit,
    onPreAlertMelodyChange: (MelodyStyle) -> Unit,
    onApplySoundProfile: (SoundProfile) -> Unit,
    onExportBackupJson: () -> String,
    onRestoreBackupJson: (String) -> Boolean,
    onSetCustomSound: (AlertKind, uri: String?, displayName: String?) -> Unit,
    onPreviewMelody: (key: String, style: MelodyStyle, kind: AlertKind) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onRepeatChange: (Int) -> Unit,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit,
    onToggleBackgroundNotify: () -> Unit,
    onToggleOngoingNotification: () -> Unit,
    onToggleRepeatUntilDismissed: () -> Unit,
    onPreAlertMinutesChange: (Int) -> Unit,
    onTestFullAlarm: () -> Unit,
    onPreviewGreeting: (ShiftGreetingKind) -> Unit,
    onToggleDarkTheme: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onResetDefaults: () -> Unit,
    onSaveCustomPreset: (slotId: Int, name: String) -> Unit = { _, _ -> },
    onApplyCustomPreset: (slotId: Int) -> Unit = {},
    onRenameCustomPreset: (slotId: Int, newName: String) -> Unit = { _, _ -> },
    onDeleteCustomPreset: (slotId: Int) -> Unit = {},
    onUpdateDailyRotationDay: (dayIndex: Int, modeId: Int) -> Unit = { _, _ -> },
    onUpdateEntireDailyRotation: (schedule: List<Int>) -> Unit = {},
    onResetDailyRotation: () -> Unit = {},
    onClearMidShiftOverride: () -> Unit = {},
    onUpdateDownloadLink: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = ShiftTheme.palette
    var editingModeId by remember(config.activeModeId) { mutableIntStateOf(config.activeModeId) }
    val editingMode = config.modes.firstOrNull { it.id == editingModeId } ?: config.modes.first()
    var pendingPickerKind by remember { mutableStateOf<AlertKind?>(null) }
    var expandModes by remember { mutableStateOf(true) }
    var expandCustomPresets by remember { mutableStateOf(true) }
    var expandSound by remember { mutableStateOf(false) }
    var expandDisplay by remember { mutableStateOf(false) }

    // Zero-permission system audio document picker (no READ_MEDIA_AUDIO / READ_EXTERNAL_STORAGE required)
    val audioDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val kind = pendingPickerKind
        pendingPickerKind = null
        if (uri != null && kind != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = resolveAudioDisplayName(context, uri)
            onSetCustomSound(kind, uri.toString(), displayName)
        }
    }

    // Zero-permission SAF JSON Backup launcher
    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                val json = onExportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("null output stream")
                true
            }.getOrDefault(false)
            Toast.makeText(
                context,
                context.getString(if (ok) R.string.backup_success_msg else R.string.backup_error_msg),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Zero-permission SAF JSON Restore launcher
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                val content = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@runCatching false
                onRestoreBackupJson(content)
            }.getOrDefault(false)
            Toast.makeText(
                context,
                context.getString(if (ok) R.string.restore_success_msg else R.string.restore_error_msg),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.nav_settings),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.saved_auto_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
        }

        // 1. Customize the 3 Rest Scheduling Modes
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CollapsibleSectionHeader(
                        icon = Icons.Rounded.Workspaces,
                        title = stringResource(R.string.rest_mode_title),
                        subtitle = "${config.activeMode.name} (${config.activeMode.workMinutes}/${config.activeMode.restMinutes})",
                        accent = palette.workBright,
                        expanded = expandModes,
                        onToggle = { expandModes = !expandModes },
                        tag = "toggle_section_modes"
                    )

                    AnimatedVisibility(visible = expandModes) {
                        RestModeEditorContent(
                            config = config,
                            editingMode = editingMode,
                            onSelectEditingMode = { modeId ->
                                editingModeId = modeId
                                onSelectActiveMode(modeId)
                            },
                            onUpdateMode = onUpdateMode,
                            onSetManualScheduleMode = onSetManualScheduleMode,
                            onSetFirstRestMinutes = onSetFirstRestMinutes,
                            onApplySmartCycle = onApplySmartCycle,
                            onUpdateManualOpening = onUpdateManualOpening,
                            onResetModeToSmart = onResetModeToSmart,
                            onClearMidShiftOverride = onClearMidShiftOverride,
                        )
                    }
                }
            }
        }

        // 1b. 3 User-Named Savable Custom Preset Slots
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CollapsibleSectionHeader(
                        icon = Icons.Rounded.Bookmarks,
                        title = stringResource(R.string.custom_presets_title),
                        subtitle = "${config.customPresets.size} / 3",
                        accent = palette.preShift,
                        expanded = expandCustomPresets,
                        onToggle = { expandCustomPresets = !expandCustomPresets },
                        tag = "toggle_section_custom_presets"
                    )

                    AnimatedVisibility(visible = expandCustomPresets) {
                        CustomPresetsContent(
                            config = config,
                            onSavePreset = onSaveCustomPreset,
                            onApplyPreset = onApplyCustomPreset,
                            onRenamePreset = onRenameCustomPreset,
                            onDeletePreset = onDeleteCustomPreset,
                        )
                    }
                }
            }
        }

        // 2. Melody & Alarm Sound Settings
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CollapsibleSectionHeader(
                        icon = Icons.Rounded.MusicNote,
                        title = stringResource(R.string.melody_settings_title),
                        subtitle = if (config.soundEnabled) stringResource(R.string.sound_on) else stringResource(R.string.sound_off),
                        accent = palette.restBright,
                        expanded = expandSound,
                        onToggle = { expandSound = !expandSound },
                        tag = "toggle_section_sound"
                    )

                    AnimatedVisibility(visible = expandSound) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                    // One-tap Sound Profiles: Silent / Normal / Loud
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.sound_profile_label),
                            style = MaterialTheme.typography.titleSmall
                        )
                        val isSilent = !config.soundEnabled
                        val isLoud = config.soundEnabled && config.volume >= 0.95f && config.repeatUntilDismissed
                        val isNormal = config.soundEnabled && !isLoud
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SoundProfilePill(
                                label = stringResource(R.string.sound_profile_silent),
                                icon = Icons.Rounded.NotificationsOff,
                                selected = isSilent,
                                accent = palette.textMuted,
                                container = MaterialTheme.colorScheme.surfaceVariant,
                                onClick = { onApplySoundProfile(SoundProfile.SILENT) },
                                tag = "sound_profile_silent",
                                modifier = Modifier.weight(1f)
                            )
                            SoundProfilePill(
                                label = stringResource(R.string.sound_profile_normal),
                                icon = Icons.Rounded.MusicNote,
                                selected = isNormal,
                                accent = palette.workBright,
                                container = palette.workContainer,
                                onClick = { onApplySoundProfile(SoundProfile.NORMAL) },
                                tag = "sound_profile_normal",
                                modifier = Modifier.weight(1f)
                            )
                            SoundProfilePill(
                                label = stringResource(R.string.sound_profile_loud),
                                icon = Icons.Rounded.VolumeUp,
                                selected = isLoud,
                                accent = palette.shiftEnd,
                                container = palette.restContainer,
                                onClick = { onApplySoundProfile(SoundProfile.LOUD) },
                                tag = "sound_profile_loud",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsToggleRow(
                        icon = Icons.Rounded.VolumeUp,
                        label = stringResource(R.string.auto_alarm_label),
                        checked = config.soundEnabled,
                        onToggle = onToggleSound,
                        accent = palette.workBright
                    )
                    SettingsToggleRow(
                        icon = Icons.Rounded.Vibration,
                        label = stringResource(R.string.vibration_label),
                        checked = config.vibrationEnabled,
                        onToggle = onToggleVibration,
                        accent = palette.restBright
                    )
                    SettingsToggleRow(
                        icon = Icons.Rounded.NotificationsActive,
                        label = stringResource(R.string.background_notify_label),
                        checked = config.backgroundNotifyEnabled,
                        onToggle = onToggleBackgroundNotify,
                        accent = palette.preShift
                    )

                    SettingsToggleRow(
                        icon = Icons.Rounded.NotificationsActive,
                        label = stringResource(R.string.ongoing_notif_toggle),
                        checked = config.ongoingStatusNotification,
                        onToggle = onToggleOngoingNotification,
                        accent = palette.workBright
                    )

                    SettingsToggleRow(
                        icon = Icons.Rounded.VolumeUp,
                        label = stringResource(R.string.repeat_until_dismissed_label),
                        checked = config.repeatUntilDismissed,
                        onToggle = onToggleRepeatUntilDismissed,
                        accent = palette.shiftEnd
                    )

                    // Pre-Alert warning minutes (0 = off, 2, 5, 10)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.pre_alert_label),
                            style = MaterialTheme.typography.titleSmall
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(0, 2, 5, 10)) { mins ->
                                val active = config.preAlertMinutes == mins
                                FilterChip(
                                    selected = active,
                                    onClick = { onPreAlertMinutesChange(mins) },
                                    label = {
                                        if (mins == 0) {
                                            Text(stringResource(R.string.pre_alert_off), style = MaterialTheme.typography.labelMedium)
                                        } else {
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text("${mins}m", style = digitTextStyle(13, FontWeight.Bold))
                                            }
                                        }
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.preShiftContainer,
                                        selectedLabelColor = palette.preShift
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onTestFullAlarm,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("test_full_alarm_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = palette.restBright
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.test_full_alarm_label),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onPreviewGreeting(ShiftGreetingKind.SHIFT_START) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("preview_greeting_start_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = palette.workBright
                            )
                            Spacer(modifier = Modifier.size(5.dp))
                            Text(
                                text = stringResource(R.string.preview_greeting_start),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { onPreviewGreeting(ShiftGreetingKind.SHIFT_END) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("preview_greeting_end_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolunteerActivism,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = palette.restBright
                            )
                            Spacer(modifier = Modifier.size(5.dp))
                            Text(
                                text = stringResource(R.string.preview_greeting_end),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    MelodyPickerBlock(
                        title = stringResource(R.string.work_melody_label),
                        icon = Icons.Rounded.Workspaces,
                        accent = palette.workBright,
                        selected = config.workMelody,
                        customSoundName = config.workCustomSoundName,
                        hasCustomSound = !config.workCustomSoundUri.isNullOrBlank(),
                        isPlaying = previewingKey == "work",
                        onSelect = onWorkMelodyChange,
                        onPickAudioFile = {
                            pendingPickerKind = AlertKind.WORK_START
                            runCatching { audioDocumentLauncher.launch(arrayOf("audio/*")) }
                        },
                        onClearCustomSound = { onSetCustomSound(AlertKind.WORK_START, null, null) },
                        onPreview = { onPreviewMelody("work", config.workMelody, AlertKind.WORK_START) }
                    )

                    MelodyPickerBlock(
                        title = stringResource(R.string.rest_melody_label),
                        icon = Icons.Rounded.Coffee,
                        accent = palette.restBright,
                        selected = config.restMelody,
                        customSoundName = config.restCustomSoundName,
                        hasCustomSound = !config.restCustomSoundUri.isNullOrBlank(),
                        isPlaying = previewingKey == "rest",
                        onSelect = onRestMelodyChange,
                        onPickAudioFile = {
                            pendingPickerKind = AlertKind.REST_START
                            runCatching { audioDocumentLauncher.launch(arrayOf("audio/*")) }
                        },
                        onClearCustomSound = { onSetCustomSound(AlertKind.REST_START, null, null) },
                        onPreview = { onPreviewMelody("rest", config.restMelody, AlertKind.REST_START) }
                    )

                    MelodyPickerBlock(
                        title = stringResource(R.string.end_melody_label),
                        icon = Icons.Rounded.NotificationsActive,
                        accent = palette.shiftEnd,
                        selected = config.endMelody,
                        customSoundName = config.endCustomSoundName,
                        hasCustomSound = !config.endCustomSoundUri.isNullOrBlank(),
                        isPlaying = previewingKey == "end",
                        onSelect = onEndMelodyChange,
                        onPickAudioFile = {
                            pendingPickerKind = AlertKind.SHIFT_END
                            runCatching { audioDocumentLauncher.launch(arrayOf("audio/*")) }
                        },
                        onClearCustomSound = { onSetCustomSound(AlertKind.SHIFT_END, null, null) },
                        onPreview = { onPreviewMelody("end", config.endMelody, AlertKind.SHIFT_END) }
                    )

                    // Pre-alert chime style selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = palette.preShift,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.pre_alert_melody_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            FilledIconButton(
                                onClick = { onPreviewMelody("pre", config.preAlertMelody, AlertKind.PRE_ALERT) },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = palette.preShift.copy(alpha = 0.2f),
                                    contentColor = palette.preShift
                                )
                            ) {
                                Icon(
                                    imageVector = if (previewingKey == "pre") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(
                                        if (previewingKey == "pre") R.string.cd_stop_melody else R.string.cd_play_melody
                                    ),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(MelodyStyle.entries.filter { it != MelodyStyle.CUSTOM }) { style ->
                                val active = style == config.preAlertMelody
                                FilterChip(
                                    selected = active,
                                    onClick = { onPreAlertMelodyChange(style) },
                                    label = { Text(melodyLabel(style), style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.preShiftContainer,
                                        selectedLabelColor = palette.preShift
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Volume Slider
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.volume_label),
                                style = MaterialTheme.typography.titleSmall
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "${(config.volume * 100).toInt()}%",
                                    style = digitTextStyle(14, FontWeight.Bold),
                                    color = palette.workBright
                                )
                            }
                        }
                        Slider(
                            value = config.volume,
                            onValueChange = onVolumeChange,
                            valueRange = 0.1f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.workBright,
                                activeTrackColor = palette.workBright
                            )
                        )
                    }

                    // Repeat count
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.repeat_label),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..4).forEach { count ->
                                val selected = config.repeatCount == count
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) palette.workContainer else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) palette.workBright else Color.Transparent,
                                            CircleShape
                                        )
                                        .clickable { onRepeatChange(count) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = "${count}x",
                                            style = digitTextStyle(13, FontWeight.Bold),
                                            color = if (selected) palette.workBright else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                        }
                    }
                }
            }
        }

        // 3. Appearance & Screen Awake
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CollapsibleSectionHeader(
                        icon = Icons.Rounded.DarkMode,
                        title = stringResource(R.string.display_settings_title),
                        subtitle = if (config.darkTheme) stringResource(R.string.dark_theme_label) else stringResource(R.string.keep_screen_on_label),
                        accent = palette.preShift,
                        expanded = expandDisplay,
                        onToggle = { expandDisplay = !expandDisplay },
                        tag = "toggle_section_display"
                    )

                    AnimatedVisibility(visible = expandDisplay) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

                    SettingsToggleRow(
                        icon = Icons.Rounded.DarkMode,
                        label = stringResource(R.string.dark_theme_label),
                        checked = config.darkTheme,
                        onToggle = onToggleDarkTheme,
                        accent = palette.preShift
                    )

                    SettingsToggleRow(
                        icon = Icons.Rounded.BrightnessHigh,
                        label = stringResource(R.string.keep_screen_on_label),
                        checked = config.keepScreenOn,
                        onToggle = onToggleKeepScreenOn,
                        accent = palette.restBright
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = stringResource(R.string.backup_section_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val fileName = "shift_clock_backup_${PersianCalendarUtil.todayJalali().formatNumeric().replace('/', '-')}.json"
                                runCatching { createBackupLauncher.launch(fileName) }
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("create_backup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                tint = palette.workBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.backup_create_btn),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.workBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching { openBackupLauncher.launch(arrayOf("application/json", "text/*")) }
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("restore_backup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = palette.restBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.backup_restore_btn),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.restBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onResetDefaults,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("reset_defaults_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(stringResource(R.string.reset_defaults_label))
                    }
                        }
                    }
                }
            }
        }

        // 4. Information & Version
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_info_card"),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = palette.workBright,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.info_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_vm_shift_clock_1798084517309),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(18.dp)
                                )
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.info_version_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.workContainer
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = digitTextStyle(13, FontWeight.Bold),
                                    color = palette.workBright,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.info_creator_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = stringResource(R.string.info_creator_name),
                                style = digitTextStyle(14, FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Download Link (user-configurable real http/https URL — zero hardcoded fake links)
                    var draftLink by remember(config.downloadLink) { mutableStateOf(config.downloadLink) }
                    val savedLink = config.downloadLink.trim()
                    val hasValidSavedLink = ShiftTableExporter.isValidHttpUrl(savedLink)
                    val isLinkDirty = draftLink.trim() != savedLink

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = palette.workBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.download_link_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = stringResource(R.string.download_link_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = draftLink,
                                onValueChange = { if (it.length <= 300) draftLink = it },
                                placeholder = { Text(stringResource(R.string.download_link_placeholder)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("download_link_input")
                            )
                        }
                        if (isLinkDirty) {
                            OutlinedButton(
                                onClick = {
                                    val candidate = draftLink.trim()
                                    when {
                                        candidate.isEmpty() -> {
                                            onUpdateDownloadLink("")
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.download_link_cleared_toast),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        ShiftTableExporter.isValidHttpUrl(candidate) -> {
                                            onUpdateDownloadLink(candidate)
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.download_link_saved_toast),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        else -> {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.download_link_invalid_toast),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("download_link_save_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = null,
                                    tint = palette.workBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = stringResource(R.string.download_link_save_btn),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.workBright
                                )
                            }
                        }
                        if (hasValidSavedLink) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(savedLink)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(viewIntent)
                                        }.onFailure {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.download_link_invalid_toast),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("download_link_open_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = palette.workBright
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text(
                                        text = stringResource(R.string.download_link_open_btn),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = palette.workBright,
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name), savedLink))
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.download_link_copied_toast),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("download_link_copy_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = palette.restBright
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text(
                                        text = stringResource(R.string.download_link_copy_btn),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = palette.restBright,
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val ok = ShiftTableExporter.shareDownloadLink(context, savedLink)
                                        if (!ok) {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.share_error_msg),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("download_link_share_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = palette.preShift
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text(
                                        text = stringResource(R.string.download_link_share_btn),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = palette.preShift,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    OutlinedButton(
                        onClick = {
                            val ok = ShiftTableExporter.shareTextSummary(context, config)
                            if (!ok) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.share_error_msg),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_share_shift_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = palette.workBright
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.share_shift_button),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.workBright
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun MelodyPickerBlock(
    title: String,
    icon: ImageVector,
    accent: Color,
    selected: MelodyStyle,
    customSoundName: String?,
    hasCustomSound: Boolean,
    isPlaying: Boolean,
    onSelect: (MelodyStyle) -> Unit,
    onPickAudioFile: () -> Unit,
    onClearCustomSound: () -> Unit,
    onPreview: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FilledIconButton(
                onClick = onPreview,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = accent.copy(alpha = 0.2f),
                    contentColor = accent
                )
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.cd_stop_melody else R.string.cd_play_melody
                    ),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MelodyStyle.entries) { style ->
                val active = style == selected
                FilterChip(
                    selected = active,
                    onClick = { onSelect(style) },
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(melodyLabel(style), style = MaterialTheme.typography.labelMedium)
                            if (style.isLoud) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = stringResource(R.string.loud_alarm_badge),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.22f),
                        selectedLabelColor = accent
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        // Zero-permission custom phone audio picker
        OutlinedButton(
            onClick = onPickAudioFile,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("pick_audio_file_${title.hashCode()}"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AudioFile,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = accent
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = stringResource(R.string.pick_audio_file),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (hasCustomSound) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.custom_sound_selected),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = customSoundName ?: stringResource(R.string.melody_custom),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onClearCustomSound) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.clear_custom_sound),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun resolveAudioDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment
}

@Composable
private fun melodyLabel(style: MelodyStyle): String = when (style) {
    MelodyStyle.VDM_FX_1 -> stringResource(R.string.melody_vdm_fx_1)
    MelodyStyle.VDM_FX_2 -> stringResource(R.string.melody_vdm_fx_2)
    MelodyStyle.VDM_FX_3 -> stringResource(R.string.melody_vdm_fx_3)
    MelodyStyle.VDM_FX_4 -> stringResource(R.string.melody_vdm_fx_4)
    MelodyStyle.SEIKO -> stringResource(R.string.melody_seiko)
    MelodyStyle.SIREN -> stringResource(R.string.melody_siren)
    MelodyStyle.TRIPLE_BEEP -> stringResource(R.string.melody_triple_beep)
    MelodyStyle.CUSTOM -> stringResource(R.string.melody_custom)
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    accent: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent
            )
        )
    }
}

@Composable
private fun CollapsibleSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    tag: String,
) {
    val palette = ShiftTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!expanded) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = stringResource(
                if (expanded) R.string.cd_collapse_section else R.string.cd_expand_section
            ),
            tint = palette.textMuted,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun SoundProfilePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) container else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
