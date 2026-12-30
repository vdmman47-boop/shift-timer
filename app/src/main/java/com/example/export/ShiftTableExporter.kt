package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.BuildConfig
import com.example.R
import com.example.domain.PersianCalendarUtil
import com.example.domain.ShiftScheduleEngine
import com.example.model.ShiftConfig
import com.example.model.ShiftHistoryRecord
import com.example.model.ShiftPhaseType
import com.example.model.ShiftType
import java.io.File
import java.io.FileOutputStream

object ShiftTableExporter {

    private fun exportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun exportAndShareTablePng(context: Context, config: ShiftConfig): Boolean {
        return runCatching {
            val bitmap = renderTableBitmap(context, config)
            val file = File(exportDir(context), "shift_table.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()
            shareFile(context, file, "image/png")
            true
        }.getOrDefault(false)
    }

    fun exportAndShareTablePdf(context: Context, config: ShiftConfig): Boolean {
        return runCatching {
            val bitmap = renderTableBitmap(context, config)
            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
            val page = pdf.startPage(pageInfo)
            page.canvas.drawBitmap(bitmap, 0f, 0f, null)
            pdf.finishPage(page)
            bitmap.recycle()

            val file = File(exportDir(context), "shift_table.pdf")
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()
            shareFile(context, file, "application/pdf")
            true
        }.getOrDefault(false)
    }

    fun exportAndShareHistoryCsv(
        context: Context,
        year: Int,
        month: Int,
        records: List<ShiftHistoryRecord>,
    ): Boolean {
        return runCatching {
            val sb = StringBuilder()
            sb.appendLine("تاریخ,شیفت,حالت استراحت,کار (دقیقه),استراحت (دقیقه)")
            records.sortedBy { it.epochDay }.forEach { rec ->
                val date = PersianCalendarUtil.epochDayToJalali(rec.epochDay).formatNumeric()
                val typeLabel = if (rec.shiftType == ShiftType.MORNING) "صبح" else "شب"
                sb.appendLine("$date,$typeLabel,${rec.modeName},${rec.workMinutes},${rec.restMinutes}")
            }
            val totalWork = records.sumOf { it.workMinutes }
            val totalRest = records.sumOf { it.restMinutes }
            sb.appendLine("جمع کل ($year/${month.toString().padStart(2, '0')}),,,$totalWork,$totalRest")

            val file = File(exportDir(context), "shift_report_${year}_${month}.csv")
            // Write UTF-8 with BOM so Excel displays Persian text correctly
            FileOutputStream(file).use { out ->
                out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                out.write(sb.toString().toByteArray(Charsets.UTF_8))
            }
            shareFile(context, file, "text/csv")
            true
        }.getOrDefault(false)
    }

    fun shareTextSummary(context: Context, config: ShiftConfig): Boolean {
        return runCatching {
            val today = PersianCalendarUtil.formatReadableDate(PersianCalendarUtil.todayEpochDay())
            val shiftTypeLabel = if (config.activeShiftType == ShiftType.NIGHT) "شیفت شب" else "شیفت صبح"
            val startStr = ShiftScheduleEngine.formatClockHHMM(config.shiftStartHour, config.shiftStartMinute)
            val endStr = ShiftScheduleEngine.formatClockHHMM(config.shiftEndHour, config.shiftEndMinute)
            val activeMode = config.activeMode
            val timeline = ShiftScheduleEngine.buildTimeline(config, activeMode)
            val totalWork = timeline.filter { it.type == ShiftPhaseType.WORK }.sumOf { it.durationMinutes }
            val totalRest = timeline.filter { it.type == ShiftPhaseType.REST }.sumOf { it.durationMinutes }
            val pattern = ShiftScheduleEngine.describeStartPattern(config, activeMode)

            val body = buildString {
                appendLine("برنامه شیفت کار — $today")
                appendLine("$shiftTypeLabel: $startStr تا $endStr")
                appendLine("حالت فعال: ${activeMode.name} (${activeMode.workMinutes}/${activeMode.restMinutes})")
                appendLine("ترتیب شروع: $pattern")
                appendLine("جمع کار: ${ShiftScheduleEngine.formatDurationShort(totalWork)} | جمع استراحت: ${ShiftScheduleEngine.formatDurationShort(totalRest)}")
                appendLine("──────────────")
                timeline.forEach { block ->
                    val phaseLabel = if (block.type == ShiftPhaseType.WORK) "کار" else "استراحت"
                    val s = ShiftScheduleEngine.formatClockHHMM(block.startClockMinutes)
                    val e = ShiftScheduleEngine.formatClockHHMM(block.endClockMinutes)
                    appendLine("$s–$e  •  $phaseLabel (${block.durationMinutes} دقیقه)")
                }
                appendLine("──────────────")
                append("شیفت کار • Vahidrum • v${BuildConfig.VERSION_NAME}")
                val link = config.downloadLink.trim()
                if (isValidHttpUrl(link)) {
                    appendLine()
                    append("لینک دانلود: $link")
                }
            }

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.app_name))
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(intent, context.getString(R.string.export_share_title)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun isValidHttpUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        val uri = runCatching { android.net.Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host ?: return false
        return (scheme == "http" || scheme == "https") && host.contains('.')
    }

    fun shareDownloadLink(context: Context, url: String): Boolean {
        val trimmed = url.trim()
        if (!isValidHttpUrl(trimmed)) return false
        return runCatching {
            val text = "دانلود برنامه ${context.getString(R.string.app_name)} (v${BuildConfig.VERSION_NAME}):\n$trimmed"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.app_name))
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(intent, context.getString(R.string.download_link_share_btn)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.app_name))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.export_share_title)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun renderTableBitmap(context: Context, config: ShiftConfig): Bitmap {
        val table = ShiftScheduleEngine.buildComparisonTable(config)
        val faFont = runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn) }.getOrNull() ?: Typeface.SANS_SERIF
        val monoFont = runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull() ?: Typeface.MONOSPACE

        val width = 1080
        val padding = 48f
        val headerHeight = 212f
        val colHeaderHeight = 68f
        val rowHeight = 56f
        val footerHeight = 96f
        val signatureHeight = 54f
        val height = (headerHeight + colHeaderHeight + table.rows.size * rowHeight + footerHeight + signatureHeight + padding * 2).toInt()

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Palette (crisp dark theme card style)
        val bg = Color.parseColor("#0B141E")
        val cardBg = Color.parseColor("#13202E")
        val headerBg = Color.parseColor("#1A2B3D")
        val workBg = Color.parseColor("#133A39")
        val workFg = Color.parseColor("#2DD4BF")
        val restBg = Color.parseColor("#3B2B11")
        val restFg = Color.parseColor("#FBBF24")
        val textWhite = Color.parseColor("#F8FAFC")
        val textMuted = Color.parseColor("#94A3B8")
        val divider = Color.parseColor("#223447")

        canvas.drawColor(bg)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cardRect = RectF(padding, padding, width - padding, height - padding - signatureHeight)
        paint.color = cardBg
        canvas.drawRoundRect(cardRect, 28f, 28f, paint)

        // Title & Shift Range Header
        paint.color = textWhite
        paint.typeface = Typeface.create(faFont, Typeface.BOLD)
        paint.textSize = 42f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(context.getString(R.string.app_name) + " — جدول کامل برنامه", width / 2f, padding + 64f, paint)

        val startStr = ShiftScheduleEngine.formatClockHHMM(config.shiftStartHour, config.shiftStartMinute)
        val endStr = ShiftScheduleEngine.formatClockHHMM(config.shiftEndHour, config.shiftEndMinute)
        paint.color = workFg
        paint.typeface = Typeface.create(monoFont, Typeface.BOLD)
        paint.textSize = 30f
        canvas.drawText("$startStr  →  $endStr   (${ShiftScheduleEngine.formatDurationShort(config.shiftDurationMinutes)})", width / 2f, padding + 116f, paint)

        val todayStr = PersianCalendarUtil.formatReadableDate(PersianCalendarUtil.todayEpochDay())
        paint.color = textMuted
        paint.typeface = Typeface.create(faFont, Typeface.NORMAL)
        paint.textSize = 23f
        canvas.drawText(todayStr, width / 2f, padding + 154f, paint)

        val mode = config.activeMode
        paint.color = restFg
        paint.typeface = Typeface.create(faFont, Typeface.BOLD)
        paint.textSize = 25f
        canvas.drawText(
            "حالت فعال: ${mode.name} (${mode.workMinutes}/${mode.restMinutes} دقیقه)",
            width / 2f,
            padding + 190f,
            paint
        )

        // Columns (RTL visual order: Time on right, Mode 1, Mode 2, Mode 3 to the left)
        val tableLeft = padding + 24f
        val tableRight = width - padding - 24f
        val tableW = tableRight - tableLeft
        val timeColW = tableW * 0.28f
        val modeColW = (tableW - timeColW) / 3f

        fun colBounds(visualIdx: Int): Pair<Float, Float> {
            // 0 = Time (rightmost), 1 = Mode 0, 2 = Mode 1, 3 = Mode 2 (leftmost)
            return when (visualIdx) {
                0 -> (tableRight - timeColW) to tableRight
                1 -> (tableRight - timeColW - modeColW) to (tableRight - timeColW)
                2 -> (tableRight - timeColW - modeColW * 2f) to (tableRight - timeColW - modeColW)
                else -> tableLeft to (tableRight - timeColW - modeColW * 2f)
            }
        }

        // Column header background
        var y = padding + headerHeight
        paint.color = headerBg
        canvas.drawRoundRect(RectF(tableLeft, y, tableRight, y + colHeaderHeight), 16f, 16f, paint)

        paint.color = textWhite
        paint.typeface = Typeface.create(faFont, Typeface.BOLD)
        paint.textSize = 26f
        paint.textAlign = Paint.Align.CENTER
        val baseOff = -(paint.descent() + paint.ascent()) / 2f

        val (tl, tr) = colBounds(0)
        canvas.drawText("ساعت", (tl + tr) / 2f, y + colHeaderHeight / 2f + baseOff, paint)
        config.modes.forEachIndexed { i, mode ->
            val (cl, cr) = colBounds(i + 1)
            canvas.drawText(mode.name, (cl + cr) / 2f, y + colHeaderHeight / 2f + baseOff, paint)
        }

        y += colHeaderHeight + 10f

        // Data rows
        table.rows.forEach { row ->
            // Time cell
            val (rl, rr) = colBounds(0)
            paint.color = headerBg
            canvas.drawRoundRect(RectF(rl + 4f, y + 3f, rr - 4f, y + rowHeight - 3f), 10f, 10f, paint)
            paint.color = textWhite
            paint.typeface = Typeface.create(monoFont, Typeface.BOLD)
            paint.textSize = 22f
            val timeOff = -(paint.descent() + paint.ascent()) / 2f
            val tText = "${ShiftScheduleEngine.formatClockHHMM(row.startClockMinutes)}–${ShiftScheduleEngine.formatClockHHMM(row.endClockMinutes)}"
            canvas.drawText(tText, (rl + rr) / 2f, y + rowHeight / 2f + timeOff, paint)

            row.modePhases.forEachIndexed { idx, phase ->
                val isWork = phase == ShiftPhaseType.WORK
                val (cl, cr) = colBounds(idx + 1)
                paint.color = if (isWork) workBg else restBg
                canvas.drawRoundRect(RectF(cl + 4f, y + 3f, cr - 4f, y + rowHeight - 3f), 10f, 10f, paint)
                paint.color = if (isWork) workFg else restFg
                paint.typeface = Typeface.create(faFont, Typeface.BOLD)
                paint.textSize = 23f
                val phOff = -(paint.descent() + paint.ascent()) / 2f
                canvas.drawText(if (isWork) "کار" else "استراحت", (cl + cr) / 2f, y + rowHeight / 2f + phOff, paint)
            }
            y += rowHeight
        }

        // Totals Footer Row
        y += 8f
        paint.color = headerBg
        canvas.drawRoundRect(RectF(tableLeft, y, tableRight, y + footerHeight - 12f), 16f, 16f, paint)

        paint.color = textWhite
        paint.typeface = Typeface.create(faFont, Typeface.BOLD)
        paint.textSize = 25f
        val footCenterY = y + (footerHeight - 12f) / 2f
        val footOff = -(paint.descent() + paint.ascent()) / 2f
        canvas.drawText("جمع کل", (tl + tr) / 2f, footCenterY + footOff, paint)

        config.modes.forEachIndexed { idx, _ ->
            val (cl, cr) = colBounds(idx + 1)
            val w = table.workMinutesPerMode.getOrElse(idx) { 0 }
            val r = table.restMinutesPerMode.getOrElse(idx) { 0 }
            paint.typeface = Typeface.create(monoFont, Typeface.BOLD)
            paint.textSize = 21f
            paint.color = workFg
            canvas.drawText("کار ${ShiftScheduleEngine.formatDurationShort(w)}", (cl + cr) / 2f, footCenterY - 12f, paint)
            paint.color = restFg
            canvas.drawText("استراحت ${ShiftScheduleEngine.formatDurationShort(r)}", (cl + cr) / 2f, footCenterY + 20f, paint)
        }

        // Bottom divider & Vahidrum signature
        paint.color = divider
        paint.strokeWidth = 2f
        canvas.drawLine(padding + 30f, height - signatureHeight - 20f, width - padding - 30f, height - signatureHeight - 20f, paint)

        paint.color = textMuted
        paint.typeface = Typeface.create(monoFont, Typeface.BOLD)
        paint.textSize = 21f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("Shift Work Clock  •  Vahidrum  •  v${BuildConfig.VERSION_NAME}", width / 2f, height - 22f, paint)

        return bitmap
    }
}
