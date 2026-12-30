package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ShiftGreetingEvent
import com.example.model.ShiftGreetingKind
import com.example.ui.theme.ShiftTheme
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen fading greeting overlay displayed at the start ("درود بر شما")
 * and end ("خداقوت") of the work shift in large, readable Persian typography.
 */
@Composable
fun ShiftGreetingOverlay(
    event: ShiftGreetingEvent?,
    onFinished: () -> Unit,
) {
    if (event == null) return

    val palette = ShiftTheme.palette
    val isStart = event.kind == ShiftGreetingKind.SHIFT_START
    val accent = if (isStart) palette.workBright else palette.restBright
    val icon = if (isStart) Icons.Rounded.WbSunny else Icons.Rounded.VolunteerActivism
    val headline = stringResource(if (isStart) R.string.greeting_shift_start else R.string.greeting_shift_end)
    val subtitle = stringResource(if (isStart) R.string.greeting_shift_start_sub else R.string.greeting_shift_end_sub)

    val alphaAnim = remember(event.triggeredAtMillis) { Animatable(0f) }
    val scaleAnim = remember(event.triggeredAtMillis) { Animatable(0.90f) }

    LaunchedEffect(event.triggeredAtMillis) {
        // Gentle concurrent fade in + soft settle scale
        coroutineScope {
            launch {
                alphaAnim.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
            }
            launch {
                scaleAnim.animateTo(1f, tween(durationMillis = 1000, easing = FastOutSlowInEasing))
            }
        }
        delay(3000L)
        // Graceful fade out
        alphaAnim.animateTo(0f, tween(durationMillis = 1400, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alphaAnim.value)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.28f),
                        Color(0xE8060B12),
                        Color(0xF504070C)
                    )
                )
            )
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onFinished
            )
            .padding(horizontal = 28.dp)
            .testTag("shift_greeting_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.scale(scaleAnim.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.90f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = headline,
                        tint = Color(0xFF0A1118),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            Text(
                text = headline,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 48.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 64.sp
                ),
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = accent.copy(alpha = 0.92f),
                textAlign = TextAlign.Center
            )
        }
    }
}
