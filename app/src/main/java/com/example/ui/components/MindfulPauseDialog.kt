package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.AppEntry
import com.example.model.MindfulPause
import com.example.model.ScreenTimeCalculator

@Composable
fun MindfulPauseDialog(
    app: AppEntry,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
    pauseSeconds: Int = MindfulPause.DEFAULT_SECONDS,
    /** Today's social limit in minutes when it has already been used up; null otherwise. */
    limitReachedMinutes: Int? = null,
    /** Current streak, mentioned as encouragement while today is still within the limit. */
    streakDays: Int = 0
) {
    val pauseDurationMs = pauseSeconds.coerceAtLeast(1) * 1000L
    var elapsedMs by remember(app.packageName, pauseDurationMs) { mutableLongStateOf(0L) }
    var started by remember(app.packageName, pauseDurationMs) { mutableStateOf(false) }

    LaunchedEffect(app.packageName, pauseDurationMs) {
        elapsedMs = 0L
        started = true
        val startNanos = withFrameNanos { it }
        while (elapsedMs < pauseDurationMs) {
            withFrameNanos { nowNanos ->
                elapsedMs = ((nowNanos - startNanos) / 1_000_000L).coerceAtLeast(0L)
            }
        }
    }

    val secondsRemaining = ((pauseDurationMs - elapsedMs + 999L) / 1000L)
        .toInt()
        .coerceIn(0, pauseSeconds)

    val canContinue = elapsedMs >= pauseDurationMs

    // Guided breathing: the ring grows while breathing in and shrinks while breathing out.
    val breathingIn = (elapsedMs / BREATH_PHASE_MS) % 2L == 0L
    val ringTarget = when {
        canContinue -> 1f
        !started -> 0.78f
        breathingIn -> 1.18f
        else -> 0.78f
    }
    val ringScale by animateFloatAsState(
        targetValue = ringTarget,
        animationSpec = tween(durationMillis = BREATH_PHASE_MS.toInt(), easing = FastOutSlowInEasing),
        label = "breathing_ring"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
                .padding(horizontal = 32.dp)
                .testTag("mindful_pause_dialog"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .scale(ringScale)
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.onBackground.copy(
                                alpha = if (canContinue) 0.7f else 0.35f
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (canContinue) "·" else "${secondsRemaining}s",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = stringResource(
                        when {
                            canContinue -> R.string.mindful_pause_breathing
                            breathingIn -> R.string.mindful_pause_breathe_in
                            else -> R.string.mindful_pause_breathe_out
                        }
                    ),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                if (limitReachedMinutes != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(
                            R.string.mindful_pause_limit_reached,
                            ScreenTimeCalculator.formatDuration(limitReachedMinutes * 60_000L)
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("mindful_limit_reached")
                    )
                }

                if (limitReachedMinutes == null && streakDays > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.mindful_pause_streak, streakDays),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("mindful_streak")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.mindful_pause_question, app.label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(36.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("mindful_stay_present_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.mindful_pause_cancel),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onContinue,
                    enabled = canContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("mindful_continue_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = if (canContinue) {
                            stringResource(R.string.mindful_pause_continue, app.label)
                        } else {
                            stringResource(R.string.mindful_pause_wait, secondsRemaining)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private const val BREATH_PHASE_MS = 4000L
