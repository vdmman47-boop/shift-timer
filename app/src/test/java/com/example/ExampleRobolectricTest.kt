package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun backupManager_roundTripsSettingsNotesAndRejectsInvalidJson() {
    val preset = com.example.model.CustomShiftPreset(
      slotId = 0,
      name = "شیفت تابستانی",
      shiftStartHour = 6,
      shiftStartMinute = 0,
      shiftEndHour = 18,
      shiftEndMinute = 0,
      activeShiftType = com.example.model.ShiftType.MORNING,
      activeModeId = 1,
      modes = com.example.model.ShiftConfig.defaultModes(),
      firstRestMinutes = 60,
      manualScheduleMode = true,
    )
    val original = com.example.model.ShiftConfig(
      shiftStartHour = 7,
      shiftStartMinute = 15,
      firstRestMinutes = 60,
      manualScheduleMode = true,
      preAlertMinutes = 5,
      preAlertMelody = com.example.model.MelodyStyle.SEIKO,
      dayNotes = mapOf(20450L to "مرخصی", 20451L to "جایگزینی شیفت"),
      customPresets = listOf(preset),
      deskClockAnalog = false,
      deskClockDimMode = true,
      deskClockLandscapeLock = true,
      downloadLink = "https://github.com/example/shift-clock/releases/latest",
    )
    val json = com.example.data.ShiftBackupManager.exportToJson(original)
    val restored = com.example.data.ShiftBackupManager.importFromJson(json, com.example.model.ShiftConfig())
    assertEquals(7, restored?.shiftStartHour)
    assertEquals(15, restored?.shiftStartMinute)
    assertEquals(60, restored?.firstRestMinutes)
    assertEquals(true, restored?.manualScheduleMode)
    assertEquals(5, restored?.preAlertMinutes)
    assertEquals(com.example.model.MelodyStyle.SEIKO, restored?.preAlertMelody)
    assertEquals("مرخصی", restored?.dayNotes?.get(20450L))
    assertEquals("جایگزینی شیفت", restored?.dayNotes?.get(20451L))
    assertEquals(1, restored?.customPresets?.size)
    assertEquals("شیفت تابستانی", restored?.customPresets?.first()?.name)
    assertEquals(60, restored?.customPresets?.first()?.firstRestMinutes)
    assertEquals(false, restored?.deskClockAnalog)
    assertEquals(true, restored?.deskClockDimMode)
    assertEquals(true, restored?.deskClockLandscapeLock)
    assertEquals("https://github.com/example/shift-clock/releases/latest", restored?.downloadLink)

    assertEquals(null, com.example.data.ShiftBackupManager.importFromJson("{invalid", com.example.model.ShiftConfig()))
    assertEquals(null, com.example.data.ShiftBackupManager.importFromJson("{}", com.example.model.ShiftConfig()))
  }
}
