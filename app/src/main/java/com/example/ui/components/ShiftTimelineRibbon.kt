package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.ShiftBlock
import com.example.model.ShiftPhaseType
import com.example.ui.theme.ShiftTheme

/**
 * Lightweight Canvas-drawn horizontal shift ribbon bar.
 * Handles high-frequency schedules (like 1m work / 1m rest) smoothly with zero layout overhead.
 */
@Composable
fun ShiftTimelineRibbon(
    timeline: List<ShiftBlock>,
    currentBlockIndex: Int?,
    totalShiftMinutes: Int,
    height: Dp = 10.dp,
    splitOffsetMinutes: Int? = null,
    modifier: Modifier = Modifier,
) {
    val palette = ShiftTheme.palette
    val total = totalShiftMinutes.toFloat().coerceAtLeast(1f)
    val gapPx = when {
        timeline.size > 90 -> 0f
        timeline.size > 36 -> 1.5f
        else -> 4f
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(palette.dialTrack)
    ) {
        val barWidth = size.width
        val barHeight = size.height
        timeline.forEach { block ->
            val left = (block.startOffsetMinutes / total) * barWidth + gapPx / 2f
            val right = (block.endOffsetMinutes / total) * barWidth - gapPx / 2f
            val segWidth = (right - left).coerceAtLeast(0.5f)
            val baseColor = if (block.type == ShiftPhaseType.WORK) palette.work else palette.rest
            val isCurrent = currentBlockIndex == block.index
            val isPast = currentBlockIndex != null && block.index < currentBlockIndex
            val drawColor = when {
                isCurrent -> baseColor
                isPast -> baseColor.copy(alpha = 0.34f)
                else -> baseColor.copy(alpha = 0.78f)
            }
            drawRect(
                color = drawColor,
                topLeft = Offset(left.coerceAtLeast(0f), 0f),
                size = Size(segWidth, barHeight)
            )
        }

        if (splitOffsetMinutes != null && splitOffsetMinutes in 1 until totalShiftMinutes) {
            val splitX = ((splitOffsetMinutes / total) * barWidth).coerceIn(2f, barWidth - 2f)
            drawLine(
                color = androidx.compose.ui.graphics.Color.White,
                start = Offset(splitX, 0f),
                end = Offset(splitX, barHeight),
                strokeWidth = 6f
            )
            drawLine(
                color = palette.preShift,
                start = Offset(splitX, 0f),
                end = Offset(splitX, barHeight),
                strokeWidth = 3f
            )
        }
    }
}
