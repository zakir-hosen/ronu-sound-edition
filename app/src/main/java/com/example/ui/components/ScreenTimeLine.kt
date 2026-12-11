package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DailyLimit
import com.example.model.ScreenTimeCalculator
import com.example.model.ScreenTimeState

/**
 * One quiet line under the clock: today's phone time and the part spent on social apps.
 * Without Usage Access it invites the user to turn it on instead.
 */
@Composable
fun ScreenTimeLine(
    screenTime: ScreenTimeState,
    onRequestAccess: () -> Unit,
    modifier: Modifier = Modifier,
    dailyLimitMinutes: Int = DailyLimit.OFF
) {
    val baseModifier = modifier
        .clip(RoundedCornerShape(8.dp))
        .testTag("home_screen_time")

    if (!screenTime.hasUsageAccess) {
        Text(
            text = stringResource(R.string.screen_time_enable),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = baseModifier
                .clickable(onClick = onRequestAccess)
                .padding(vertical = 6.dp)
        )
        return
    }

    val total = ScreenTimeCalculator.formatDuration(screenTime.totalMs)
    val social = ScreenTimeCalculator.formatDuration(screenTime.distractingMs)
    val limitReached = DailyLimit.isReached(screenTime, dailyLimitMinutes)
    val streak = DailyLimit.activeStreak(screenTime, dailyLimitMinutes)
    Column(modifier = baseModifier.padding(vertical = 6.dp)) {
        Text(
            text = if (dailyLimitMinutes > DailyLimit.OFF) {
                stringResource(
                    R.string.screen_time_summary_with_limit,
                    total,
                    social,
                    ScreenTimeCalculator.formatDuration(dailyLimitMinutes * 60_000L)
                )
            } else {
                stringResource(R.string.screen_time_summary, total, social)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (limitReached) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (streak > 0) {
            Text(
                text = stringResource(R.string.streak_line, streak),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 2.dp).testTag("home_streak")
            )
        }
    }
}
