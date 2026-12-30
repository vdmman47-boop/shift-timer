package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.ShiftScheduleEngine
import com.example.model.DialDisplayMode
import com.example.model.ShiftConfig
import com.example.model.ShiftPhaseType
import com.example.model.ShiftRuntimeState
import com.example.ui.theme.ShiftTheme
import com.example.ui.theme.digitTextStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ShiftClockDial(
    config: ShiftConfig,
    runtime: ShiftRuntimeState,
    modifier: Modifier = Modifier,
) {
    val palette = ShiftTheme.palette
    val dialCd = stringResource(R.string.cd_clock_dial)

    val phaseColorTarget = when (runtime.phase) {
        ShiftPhaseType.WORK -> palette.work
        ShiftPhaseType.REST -> palette.rest
        ShiftPhaseType.BEFORE_SHIFT -> palette.preShift
        ShiftPhaseType.AFTER_SHIFT -> palette.work
    }
    val phaseBrightTarget = when (runtime.phase) {
        ShiftPhaseType.WORK -> palette.workBright
        ShiftPhaseType.REST -> palette.restBright
        ShiftPhaseType.BEFORE_SHIFT -> palette.preShift
        ShiftPhaseType.AFTER_SHIFT -> palette.workBright
    }
    val phaseContainerTarget = when (runtime.phase) {
        ShiftPhaseType.WORK -> palette.workContainer
        ShiftPhaseType.REST -> palette.restContainer
        ShiftPhaseType.BEFORE_SHIFT -> palette.preShiftContainer
        ShiftPhaseType.AFTER_SHIFT -> palette.workContainer
    }
    val onPhaseContainerTarget = when (runtime.phase) {
        ShiftPhaseType.WORK -> palette.onWorkContainer
        ShiftPhaseType.REST -> palette.onRestContainer
        ShiftPhaseType.BEFORE_SHIFT -> palette.preShift
        ShiftPhaseType.AFTER_SHIFT -> palette.onWorkContainer
    }

    val phaseColor by animateColorAsState(phaseColorTarget, tween(450), label = "phaseColor")
    val phaseBright by animateColorAsState(phaseBrightTarget, tween(450), label = "phaseBright")
    val phaseContainer by animateColorAsState(phaseContainerTarget, tween(450), label = "phaseContainer")
    val onPhaseContainer by animateColorAsState(onPhaseContainerTarget, tween(450), label = "onPhaseContainer")

    val animatedProgress by animateFloatAsState(
        targetValue = if (runtime.phase == ShiftPhaseType.BEFORE_SHIFT) 0f else runtime.currentBlockProgress,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "blockProgress"
    )

    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val phaseLabel = when (runtime.phase) {
        ShiftPhaseType.WORK -> stringResource(R.string.phase_work)
        ShiftPhaseType.REST -> stringResource(R.string.phase_rest)
        ShiftPhaseType.BEFORE_SHIFT -> stringResource(R.string.phase_before_shift)
        ShiftPhaseType.AFTER_SHIFT -> stringResource(R.string.phase_after_shift)
    }

    val remainingLabel = when (runtime.phase) {
        ShiftPhaseType.WORK -> stringResource(R.string.remaining_to_rest)
        ShiftPhaseType.REST -> stringResource(R.string.remaining_to_work)
        ShiftPhaseType.BEFORE_SHIFT -> stringResource(R.string.remaining_to_shift_start)
        ShiftPhaseType.AFTER_SHIFT -> stringResource(R.string.phase_after_shift)
    }

    val countdownText = ShiftScheduleEngine.formatCountdown(runtime.remainingPhaseSeconds)
    val clockText = ShiftScheduleEngine.formatClockHHMMSS(
        runtime.currentHour,
        runtime.currentMinute,
        runtime.currentSecond
    )

    val phaseIcon = when (runtime.phase) {
        ShiftPhaseType.WORK -> Icons.Rounded.Workspaces
        ShiftPhaseType.REST -> Icons.Rounded.Coffee
        else -> Icons.Rounded.Schedule
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .aspectRatio(1f)
            .semantics { contentDescription = "$dialCd: $phaseLabel $countdownText" },
        contentAlignment = Alignment.Center
    ) {
        val dialSizeDp = minOf(maxWidth, maxHeight)
        val dialValue = dialSizeDp.value.coerceAtLeast(180f)
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        // Compute crisp target visual dp sizes and normalize by fontScale so the
        // circular dial geometry never overflows or collides on large-font devices.
        fun dialSp(targetDp: Float, minDp: Float, maxDp: Float): Int {
            val clampedDp = targetDp.coerceIn(minDp, maxDp)
            return (clampedDp / fontScale).toInt().coerceAtLeast(9)
        }
        val is12hMode = config.dialDisplayMode == DialDisplayMode.ANALOG_12H
        val countdownSp = if (countdownText.length >= 8) {
            dialSp(dialValue * 0.102f, 20f, 38f)
        } else {
            dialSp(dialValue * 0.145f, 28f, 52f)
        }
        val clockSp = dialSp(dialValue * 0.068f, 14f, 24f)
        val phaseSp = dialSp(dialValue * 0.043f, 10f, 14f)
        val labelSp = dialSp(dialValue * 0.039f, 9f, 13f)
        val nextTimeSp = dialSp(dialValue * 0.041f, 10f, 13f)
        val cardinalSp = dialSp(dialValue * 0.046f, 10f, 16f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val minSide = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRingStroke = minSide * 0.060f
            val innerRingStroke = minSide * 0.018f
            val outerRadius = (minSide / 2f) - outerRingStroke * 0.65f
            val innerRadius = outerRadius - outerRingStroke * 0.90f
            val faceRadius = innerRadius - innerRingStroke * 0.85f

            // Soft radial glow behind the dial matching the active phase
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = pulseAlpha * 0.24f),
                        phaseColor.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minSide * 0.56f
                ),
                center = center,
                radius = minSide * 0.56f
            )

            // Outer recessed track background
            drawCircle(
                color = palette.dialTrack,
                radius = outerRadius,
                center = center,
                style = Stroke(width = outerRingStroke)
            )

            val outerTopLeft = Offset(center.x - outerRadius, center.y - outerRadius)
            val outerArcSize = Size(outerRadius * 2f, outerRadius * 2f)

            if (config.dialDisplayMode == DialDisplayMode.ANALOG_12H) {
                // Paint the next 12 hours onto the 12-hour analog clock face in color!
                // Slice into 144 segments of 5 minutes each (360° / 144 = 2.5° per segment)
                val nowMinuteOfDay = runtime.currentHour * 60 + runtime.currentMinute
                val windowStartMinute = nowMinuteOfDay - 60 // Show 1h past + 11h ahead clearly
                val stepMinutes = if (config.activeMode.workMinutes < 5 || config.activeMode.restMinutes < 5) 1 else 5
                val totalSteps = (12 * 60) / stepMinutes

                for (i in 0 until totalSteps) {
                    val absMinute = windowStartMinute + i * stepMinutes
                    val normMinute12 = ((absMinute % 720) + 720) % 720
                    val startAngle = -90f + (normMinute12 / 720f) * 360f
                    val sweepAngle = (stepMinutes / 720f) * 360f + 0.35f

                    val segPhase = ShiftScheduleEngine.phaseAtClockMinute(config, runtime.timeline, absMinute)
                    val isPast = absMinute < nowMinuteOfDay
                    val baseColor = when (segPhase) {
                        ShiftPhaseType.WORK -> palette.work
                        ShiftPhaseType.REST -> palette.rest
                        ShiftPhaseType.BEFORE_SHIFT, ShiftPhaseType.AFTER_SHIFT -> palette.dialTrack
                    }
                    val drawColor = if (segPhase == ShiftPhaseType.BEFORE_SHIFT || segPhase == ShiftPhaseType.AFTER_SHIFT) {
                        palette.dialTrack
                    } else if (isPast) {
                        baseColor.copy(alpha = 0.28f)
                    } else {
                        baseColor.copy(alpha = 0.92f)
                    }
                    drawArc(
                        color = drawColor,
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerArcSize,
                        style = Stroke(width = outerRingStroke, cap = StrokeCap.Butt)
                    )
                }

                // Subtle hour divider lines (skip 12, 3, 6, 9 so no line overlaps cardinal numbers)
                for (h in 0 until 12) {
                    if (h % 3 == 0) continue
                    val angleRad = (-90.0 + h * 30.0) * PI / 180.0
                    val rStart = outerRadius - outerRingStroke * 0.52f
                    val rEnd = outerRadius + outerRingStroke * 0.52f
                    drawLine(
                        color = if (palette.isDark) Color(0xFF0A1118) else Color.White,
                        start = Offset(
                            center.x + (rStart * cos(angleRad)).toFloat(),
                            center.y + (rStart * sin(angleRad)).toFloat()
                        ),
                        end = Offset(
                            center.x + (rEnd * cos(angleRad)).toFloat(),
                            center.y + (rEnd * sin(angleRad)).toFloat()
                        ),
                        strokeWidth = minSide * 0.006f
                    )
                }

                // Live current time indicator dot on the 12-hour analog ring
                val curMin12 = ((runtime.currentHour % 12) * 60 + runtime.currentMinute + runtime.currentSecond / 60f)
                val markerAngleRad = (-90.0 + (curMin12 / 720.0) * 360.0) * PI / 180.0
                val markerCenter = Offset(
                    center.x + (outerRadius * cos(markerAngleRad)).toFloat(),
                    center.y + (outerRadius * sin(markerAngleRad)).toFloat()
                )
                drawCircle(
                    color = phaseBright.copy(alpha = pulseAlpha * 0.7f),
                    radius = outerRingStroke * 0.85f,
                    center = markerCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = outerRingStroke * 0.44f,
                    center = markerCenter
                )
                drawCircle(
                    color = phaseColor,
                    radius = outerRingStroke * 0.24f,
                    center = markerCenter
                )
            } else {
                // Full Shift Mode: Entire shift painted clockwise from 12 o'clock (0% -> 100%)
                val shiftTotal = config.shiftDurationMinutes.toFloat().coerceAtLeast(1f)
                val gapDegrees = when {
                    runtime.timeline.size > 90 -> 0f
                    runtime.timeline.size > 36 -> 0.5f
                    else -> 1.6f
                }
                runtime.timeline.forEach { block ->
                    val startAngle = -90f + (block.startOffsetMinutes / shiftTotal) * 360f + gapDegrees / 2f
                    val rawSweep = (block.durationMinutes / shiftTotal) * 360f - gapDegrees
                    val sweepAngle = rawSweep.coerceAtLeast(0.4f)

                    val baseColor = if (block.type == ShiftPhaseType.WORK) palette.work else palette.rest
                    val isCurrent = runtime.currentBlock?.index == block.index
                    val isCompleted = runtime.currentBlock != null && block.index < runtime.currentBlock.index

                    val drawColor = when {
                        runtime.phase == ShiftPhaseType.BEFORE_SHIFT -> baseColor.copy(alpha = 0.78f)
                        isCurrent -> baseColor
                        isCompleted -> baseColor.copy(alpha = 0.26f)
                        else -> baseColor.copy(alpha = 0.72f)
                    }
                    drawArc(
                        color = drawColor,
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerArcSize,
                        style = Stroke(width = if (isCurrent) outerRingStroke * 1.08f else outerRingStroke * 0.92f, cap = StrokeCap.Butt)
                    )
                }

                // Live position marker for full shift
                if (runtime.phase != ShiftPhaseType.BEFORE_SHIFT) {
                    val shiftAngleRad = (-90.0 + runtime.shiftProgress * 360.0) * PI / 180.0
                    val markerCenter = Offset(
                        center.x + (outerRadius * cos(shiftAngleRad)).toFloat(),
                        center.y + (outerRadius * sin(shiftAngleRad)).toFloat()
                    )
                    drawCircle(
                        color = phaseBright.copy(alpha = pulseAlpha * 0.75f),
                        radius = outerRingStroke * 0.85f,
                        center = markerCenter
                    )
                    drawCircle(
                        color = Color.White,
                        radius = outerRingStroke * 0.44f,
                        center = markerCenter
                    )
                    drawCircle(
                        color = phaseColor,
                        radius = outerRingStroke * 0.24f,
                        center = markerCenter
                    )
                }
            }

            // Mid-shift split divider marker on the outer bezel ring
            runtime.activeSplitOffsetMinutes?.takeIf { it in 1 until config.shiftDurationMinutes }?.let { splitOffset ->
                val splitAngleDeg = if (config.dialDisplayMode == DialDisplayMode.ANALOG_12H) {
                    val splitClockMin = ((config.shiftStartHour * 60 + config.shiftStartMinute + splitOffset) % 720 + 720) % 720
                    -90.0 + (splitClockMin / 720.0) * 360.0
                } else {
                    val shiftTotal = config.shiftDurationMinutes.toDouble().coerceAtLeast(1.0)
                    -90.0 + (splitOffset / shiftTotal) * 360.0
                }
                val splitRad = splitAngleDeg * PI / 180.0
                val innerSplitR = outerRadius - outerRingStroke * 0.68f
                val outerSplitR = outerRadius + outerRingStroke * 0.68f
                drawLine(
                    color = Color.White,
                    start = Offset(
                        center.x + (innerSplitR * cos(splitRad)).toFloat(),
                        center.y + (innerSplitR * sin(splitRad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (outerSplitR * cos(splitRad)).toFloat(),
                        center.y + (outerSplitR * sin(splitRad)).toFloat()
                    ),
                    strokeWidth = minSide * 0.018f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = palette.preShift,
                    start = Offset(
                        center.x + (innerSplitR * cos(splitRad)).toFloat(),
                        center.y + (innerSplitR * sin(splitRad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (outerSplitR * cos(splitRad)).toFloat(),
                        center.y + (outerSplitR * sin(splitRad)).toFloat()
                    ),
                    strokeWidth = minSide * 0.010f,
                    cap = StrokeCap.Round
                )
                val dotPos = Offset(
                    center.x + (outerSplitR * cos(splitRad)).toFloat(),
                    center.y + (outerSplitR * sin(splitRad)).toFloat()
                )
                drawCircle(
                    color = Color.White,
                    radius = outerRingStroke * 0.24f,
                    center = dotPos
                )
                drawCircle(
                    color = palette.preShift,
                    radius = outerRingStroke * 0.16f,
                    center = dotPos
                )
            }

            // Inner background face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.dialFaceOuter, palette.dialFaceInner),
                    center = Offset(center.x, center.y - faceRadius * 0.22f),
                    radius = faceRadius * 1.18f
                ),
                radius = faceRadius,
                center = center
            )

            // Inner countdown progress ring track
            val innerTopLeft = Offset(center.x - innerRadius, center.y - innerRadius)
            val innerArcSize = Size(innerRadius * 2f, innerRadius * 2f)
            drawCircle(
                color = palette.dialTrack.copy(alpha = 0.65f),
                radius = innerRadius,
                center = center,
                style = Stroke(width = innerRingStroke)
            )
            // Active phase countdown progress sweep
            if (animatedProgress > 0.001f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(phaseColor, phaseBright, phaseColor)
                    ),
                    startAngle = -90f,
                    sweepAngle = (animatedProgress * 360f).coerceIn(1f, 360f),
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerArcSize,
                    style = Stroke(width = innerRingStroke, cap = StrokeCap.Round)
                )
            }

            // Fine minute ticks inside the clock face edge (skip 12, 3, 6, 9 lines in 12h analog mode)
            val tickOuter = faceRadius * 0.94f
            for (i in 0 until 60) {
                val isMajor = i % 5 == 0
                val isCardinal = i % 15 == 0
                if (isCardinal && config.dialDisplayMode == DialDisplayMode.ANALOG_12H) continue
                val tickInner = when {
                    isCardinal -> faceRadius * 0.855f
                    isMajor -> faceRadius * 0.885f
                    else -> faceRadius * 0.91f
                }
                val rad = (-90.0 + i * 6.0) * PI / 180.0
                drawLine(
                    color = when {
                        isCardinal -> phaseBright.copy(alpha = 0.85f)
                        isMajor -> palette.textMuted.copy(alpha = 0.55f)
                        else -> palette.textMuted.copy(alpha = 0.2f)
                    },
                    start = Offset(
                        center.x + (tickInner * cos(rad)).toFloat(),
                        center.y + (tickInner * sin(rad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (tickOuter * cos(rad)).toFloat(),
                        center.y + (tickOuter * sin(rad)).toFloat()
                    ),
                    strokeWidth = if (isCardinal) 3.5f else if (isMajor) 2.2f else 1.2f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Cardinal English Hour Numbers (12 top, 3 right, 6 bottom, 9 left) strictly in LTR coordinates
        if (is12hMode) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val badgeSize = (dialSizeDp * 0.082f).coerceIn(20.dp, 26.dp)
                val cardinalCenterRadius = dialSizeDp * 0.336f
                val outerEdgePad = ((dialSizeDp / 2f) - cardinalCenterRadius - badgeSize / 2f).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(outerEdgePad)
                ) {
                    val numStyle = digitTextStyle(
                        sizeSp = cardinalSp,
                        weight = FontWeight.Bold
                    )
                    val numColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                    Box(
                        modifier = Modifier
                            .size(badgeSize)
                            .align(Alignment.TopCenter),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("12", style = numStyle, color = numColor, maxLines = 1, softWrap = false)
                    }
                    Box(
                        modifier = Modifier
                            .size(badgeSize)
                            .align(Alignment.BottomCenter),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("6", style = numStyle, color = numColor, maxLines = 1, softWrap = false)
                    }
                    Box(
                        modifier = Modifier
                            .size(badgeSize)
                            .align(Alignment.CenterEnd),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("3", style = numStyle, color = numColor, maxLines = 1, softWrap = false)
                    }
                    Box(
                        modifier = Modifier
                            .size(badgeSize)
                            .align(Alignment.CenterStart),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("9", style = numStyle, color = numColor, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Center Information Stack — sized precisely to stay cleanly inside the dial face
        val hPad = if (is12hMode) dialSizeDp * 0.21f else dialSizeDp * 0.165f
        val vPad = if (is12hMode) dialSizeDp * 0.205f else dialSizeDp * 0.165f
        val stackGap = (dialSizeDp * 0.018f).coerceIn(3.dp, 8.dp)
        val pillIconSize = (dialSizeDp * 0.048f).coerceIn(12.dp, 16.dp)
        val pillHPad = (dialSizeDp * 0.036f).coerceIn(8.dp, 13.dp)
        val pillVPad = (dialSizeDp * 0.014f).coerceIn(3.dp, 5.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = hPad, vertical = vPad),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Phase Badge Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(phaseContainer)
                    .padding(horizontal = pillHPad, vertical = pillVPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = phaseIcon,
                    contentDescription = null,
                    tint = onPhaseContainer,
                    modifier = Modifier.size(pillIconSize)
                )
                Text(
                    text = phaseLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = phaseSp.sp,
                        lineHeight = (phaseSp * 1.25f).sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = onPhaseContainer,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(stackGap))

            // Current Wall Clock Time in Crisp English Digits
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = clockText,
                    style = digitTextStyle(sizeSp = clockSp, weight = FontWeight.SemiBold, letterSpacingSp = 0.4f),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(stackGap))

            // Remaining Label
            Text(
                text = remainingLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = labelSp.sp,
                    lineHeight = (labelSp * 1.3f).sp
                ),
                color = palette.textMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            // Large Readable English Remaining Countdown
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = countdownText,
                    style = digitTextStyle(
                        sizeSp = countdownSp,
                        weight = FontWeight.Bold,
                        letterSpacingSp = if (countdownText.length >= 8) -1.0f else -1.2f
                    ).copy(lineHeight = (countdownSp * 1.06f).sp),
                    color = phaseBright,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }

            // Small bottom indicator showing next switch time inside the dial
            runtime.nextTransitionClockMinutes?.let { nextMin ->
                Spacer(modifier = Modifier.height((stackGap * 0.7f).coerceAtLeast(2.dp)))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size((dialSizeDp * 0.02f).coerceIn(5.dp, 7.dp))
                            .clip(CircleShape)
                            .background(phaseBright)
                    )
                    Text(
                        text = stringResource(R.string.next_transition_label),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = labelSp.sp,
                            lineHeight = (labelSp * 1.25f).sp
                        ),
                        color = palette.textMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = ShiftScheduleEngine.formatClockHHMM(nextMin),
                            style = digitTextStyle(sizeSp = nextTimeSp, weight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
