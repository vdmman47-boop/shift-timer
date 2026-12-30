package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.ShiftScheduleEngine
import com.example.model.DialDisplayMode
import com.example.model.ShiftConfig
import com.example.model.ShiftPhaseType
import com.example.model.ShiftRuntimeState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object ShiftWidgetRenderer {

    fun renderDialBitmap(
        context: Context,
        config: ShiftConfig,
        runtime: ShiftRuntimeState,
        sizePx: Int = 520,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val isDark = config.darkTheme

        val workColor = Color.parseColor(if (isDark) "#14B8A6" else "#0D9488")
        val workBright = Color.parseColor(if (isDark) "#2DD4BF" else "#14B8A6")
        val restColor = Color.parseColor(if (isDark) "#F59E0B" else "#D97706")
        val restBright = Color.parseColor(if (isDark) "#FBBF24" else "#F59E0B")
        val preColor = Color.parseColor(if (isDark) "#38BDF8" else "#0284C7")
        val trackColor = Color.parseColor(if (isDark) "#1A2837" else "#DCE5EE")
        val faceColor = Color.parseColor(if (isDark) "#101A25" else "#FFFFFF")
        val dividerColor = Color.parseColor(if (isDark) "#0E1721" else "#F8FAFC")
        val mutedText = Color.parseColor(if (isDark) "#94A3B8" else "#64748B")

        val phaseColor = when (runtime.phase) {
            ShiftPhaseType.WORK -> workColor
            ShiftPhaseType.REST -> restColor
            ShiftPhaseType.BEFORE_SHIFT -> preColor
            ShiftPhaseType.AFTER_SHIFT -> Color.parseColor("#FB7185")
        }
        val phaseBright = when (runtime.phase) {
            ShiftPhaseType.WORK -> workBright
            ShiftPhaseType.REST -> restBright
            ShiftPhaseType.BEFORE_SHIFT -> preColor
            ShiftPhaseType.AFTER_SHIFT -> Color.parseColor("#FB7185")
        }

        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val outerStroke = sizePx * 0.082f
        val innerStroke = sizePx * 0.026f
        val outerRadius = sizePx / 2f - outerStroke * 0.72f
        val innerRadius = outerRadius - outerStroke * 0.90f
        val faceRadius = innerRadius - innerStroke * 0.95f

        val outerRect = RectF(cx - outerRadius, cy - outerRadius, cx + outerRadius, cy + outerRadius)
        val innerRect = RectF(cx - innerRadius, cy - innerRadius, cx + innerRadius, cy + innerRadius)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }

        // Base recessed track ring
        paint.color = trackColor
        paint.strokeWidth = outerStroke
        canvas.drawCircle(cx, cy, outerRadius, paint)

        if (config.dialDisplayMode == DialDisplayMode.ANALOG_12H) {
            val nowMinuteOfDay = runtime.currentHour * 60 + runtime.currentMinute
            val windowStartMinute = nowMinuteOfDay - 60
            val stepMinutes = if (config.activeMode.workMinutes < 5 || config.activeMode.restMinutes < 5) 1 else 5
            val totalSteps = (12 * 60) / stepMinutes

            paint.strokeWidth = outerStroke
            paint.strokeCap = Paint.Cap.BUTT
            for (i in 0 until totalSteps) {
                val absMinute = windowStartMinute + i * stepMinutes
                val norm12 = ((absMinute % 720) + 720) % 720
                val startAngle = -90f + (norm12 / 720f) * 360f
                val sweepAngle = (stepMinutes / 720f) * 360f + 0.45f

                val segPhase = ShiftScheduleEngine.phaseAtClockMinute(config, runtime.timeline, absMinute)
                if (segPhase == ShiftPhaseType.BEFORE_SHIFT || segPhase == ShiftPhaseType.AFTER_SHIFT) continue
                val baseColor = if (segPhase == ShiftPhaseType.WORK) workColor else restColor
                val alpha = if (absMinute < nowMinuteOfDay) 72 else 238
                paint.color = Color.argb(alpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                canvas.drawArc(outerRect, startAngle, sweepAngle, false, paint)
            }

            // Hour ticks around the outer ring (skip 12, 3, 6, 9)
            paint.color = dividerColor
            for (h in 0 until 12) {
                if (h % 3 == 0) continue
                val rad = (-90.0 + h * 30.0) * PI / 180.0
                val r0 = outerRadius - outerStroke * 0.54f
                val r1 = outerRadius + outerStroke * 0.54f
                paint.strokeWidth = sizePx * 0.006f
                canvas.drawLine(
                    cx + (r0 * cos(rad)).toFloat(),
                    cy + (r0 * sin(rad)).toFloat(),
                    cx + (r1 * cos(rad)).toFloat(),
                    cy + (r1 * sin(rad)).toFloat(),
                    paint
                )
            }
        } else {
            val shiftTotal = config.shiftDurationMinutes.toFloat().coerceAtLeast(1f)
            val gap = when {
                runtime.timeline.size > 90 -> 0f
                runtime.timeline.size > 36 -> 0.5f
                else -> 1.8f
            }
            paint.strokeCap = Paint.Cap.BUTT
            runtime.timeline.forEach { block ->
                val startAngle = -90f + (block.startOffsetMinutes / shiftTotal) * 360f + gap / 2f
                val sweepAngle = ((block.durationMinutes / shiftTotal) * 360f - gap).coerceAtLeast(0.45f)
                val base = if (block.type == ShiftPhaseType.WORK) workColor else restColor
                val isCurrent = runtime.currentBlock?.index == block.index
                val isPast = runtime.currentBlock != null && block.index < runtime.currentBlock.index
                val alpha = when {
                    runtime.phase == ShiftPhaseType.BEFORE_SHIFT -> 195
                    isCurrent -> 255
                    isPast -> 68
                    else -> 185
                }
                paint.strokeWidth = if (isCurrent) outerStroke * 1.06f else outerStroke * 0.90f
                paint.color = Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base))
                canvas.drawArc(outerRect, startAngle, sweepAngle, false, paint)
            }
        }

        // Inner clock face fill
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = faceColor
        }
        canvas.drawCircle(cx, cy, faceRadius, fillPaint)

        // Inner countdown progress track
        paint.strokeWidth = innerStroke
        paint.color = Color.argb(165, Color.red(trackColor), Color.green(trackColor), Color.blue(trackColor))
        canvas.drawCircle(cx, cy, innerRadius, paint)

        // Inner active progress sweep
        val progress = if (runtime.phase == ShiftPhaseType.BEFORE_SHIFT) 0f else runtime.currentBlockProgress
        if (progress > 0.002f) {
            paint.color = phaseBright
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = innerStroke
            canvas.drawArc(innerRect, -90f, (progress * 360f).coerceIn(2f, 360f), false, paint)
        }

        // Hour ticks inside inner face (skip 12, 3, 6, 9 in ANALOG_12H mode)
        paint.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 12) {
            val isCardinal = i % 3 == 0
            if (isCardinal && config.dialDisplayMode == DialDisplayMode.ANALOG_12H) continue
            val rad = (-90.0 + i * 30.0) * PI / 180.0
            val rOut = faceRadius * 0.94f
            val rIn = if (isCardinal) faceRadius * 0.86f else faceRadius * 0.90f
            paint.color = if (isCardinal) phaseBright else Color.argb(105, Color.red(mutedText), Color.green(mutedText), Color.blue(mutedText))
            paint.strokeWidth = if (isCardinal) sizePx * 0.009f else sizePx * 0.0045f
            canvas.drawLine(
                cx + (rIn * cos(rad)).toFloat(),
                cy + (rIn * sin(rad)).toFloat(),
                cx + (rOut * cos(rad)).toFloat(),
                cy + (rOut * sin(rad)).toFloat(),
                paint
            )
        }

        // Cardinal English digits (12 top, 3 right, 6 bottom, 9 left) for ANALOG_12H mode
        if (config.dialDisplayMode == DialDisplayMode.ANALOG_12H) {
            val digitsTypeface = runCatching {
                ResourcesCompat.getFont(context, R.font.jetbrains_mono)
            }.getOrNull() ?: Typeface.MONOSPACE

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) Color.parseColor("#E2E8F0") else Color.parseColor("#0F172A")
                textSize = sizePx * 0.056f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(digitsTypeface, Typeface.BOLD)
            }
            val labelDist = faceRadius * 0.86f
            val baselineOffset = -(textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText("12", cx, cy - labelDist + baselineOffset, textPaint)
            canvas.drawText("6", cx, cy + labelDist + baselineOffset, textPaint)
            canvas.drawText("3", cx + labelDist, cy + baselineOffset, textPaint)
            canvas.drawText("9", cx - labelDist, cy + baselineOffset, textPaint)
        }

        // Current time marker dot on the outer ring
        val showMarker = config.dialDisplayMode == DialDisplayMode.ANALOG_12H || runtime.phase != ShiftPhaseType.BEFORE_SHIFT
        if (showMarker) {
            val angleDeg = if (config.dialDisplayMode == DialDisplayMode.ANALOG_12H) {
                val min12 = ((runtime.currentHour % 12) * 60 + runtime.currentMinute + runtime.currentSecond / 60f)
                -90.0 + (min12 / 720.0) * 360.0
            } else {
                -90.0 + runtime.shiftProgress * 360.0
            }
            val rad = angleDeg * PI / 180.0
            val mx = cx + (outerRadius * cos(rad)).toFloat()
            val my = cy + (outerRadius * sin(rad)).toFloat()

            fillPaint.color = Color.argb(120, Color.red(phaseBright), Color.green(phaseBright), Color.blue(phaseBright))
            canvas.drawCircle(mx, my, outerStroke * 0.76f, fillPaint)
            fillPaint.color = Color.WHITE
            canvas.drawCircle(mx, my, outerStroke * 0.42f, fillPaint)
            fillPaint.color = phaseColor
            canvas.drawCircle(mx, my, outerStroke * 0.22f, fillPaint)
        }

        return bitmap
    }

    fun renderRibbonBitmap(
        config: ShiftConfig,
        runtime: ShiftRuntimeState,
        widthPx: Int = 600,
        heightPx: Int = 20,
        highlightWarning: Boolean = false,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val isDark = config.darkTheme

        val workColor = Color.parseColor(if (isDark) "#14B8A6" else "#0D9488")
        val restColor = Color.parseColor(if (isDark) "#F59E0B" else "#D97706")
        val trackColor = Color.parseColor(if (isDark) "#1A2837" else "#DCE5EE")
        val warnColor = Color.parseColor("#EF4444")

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val clipPath = android.graphics.Path().apply {
            addRoundRect(
                RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()),
                heightPx / 2f,
                heightPx / 2f,
                android.graphics.Path.Direction.CW
            )
        }
        canvas.clipPath(clipPath)
        canvas.drawColor(trackColor)

        val total = config.shiftDurationMinutes.toFloat().coerceAtLeast(1f)
        val gap = when {
            runtime.timeline.size > 90 -> 0f
            runtime.timeline.size > 36 -> 1.5f
            else -> 4f
        }
        runtime.timeline.forEach { block ->
            val left = (block.startOffsetMinutes / total) * widthPx + gap / 2f
            val right = (block.endOffsetMinutes / total) * widthPx - gap / 2f
            val base = if (block.type == ShiftPhaseType.WORK) workColor else restColor
            val isCurrent = runtime.currentBlock?.index == block.index
            val isPast = runtime.currentBlock != null && block.index < runtime.currentBlock.index
            val alpha = when {
                isCurrent -> 255
                isPast -> 86
                else -> 196
            }
            paint.color = Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base))
            canvas.drawRect(left.coerceAtLeast(0f), 0f, right.coerceAtLeast(left + 1f), heightPx.toFloat(), paint)
            if (isCurrent && highlightWarning) {
                val edgeLeft = (right - 10f).coerceAtLeast(left)
                paint.color = warnColor
                canvas.drawRect(edgeLeft, 0f, right.coerceAtLeast(edgeLeft + 2f), heightPx.toFloat(), paint)
            }
        }

        return bitmap
    }
}
