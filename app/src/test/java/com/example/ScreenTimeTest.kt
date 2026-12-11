package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.model.AppUsageEvent
import com.example.model.DailyLimit
import com.example.model.AppUsageEvent.Kind.BACKGROUND
import com.example.model.AppUsageEvent.Kind.FOREGROUND
import com.example.model.AppUsageEvent.Kind.SCREEN_OFF
import com.example.model.ScreenTimeCalculator
import com.example.model.ScreenTimeState
import com.example.model.Streak
import com.example.model.StreakRecord
import com.example.model.AppEntry
import com.example.ui.components.EmuExpressionPresets
import com.example.ui.components.EmuFacialExpression
import com.example.ui.components.MindfulPauseDialog
import com.example.ui.components.ScreenTimeLine
import com.example.ui.theme.UnhookTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScreenTimeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val min = 60_000L

    private fun ev(pkg: String, minute: Long, kind: AppUsageEvent.Kind) =
        AppUsageEvent(pkg, minute * min, kind)

    @Test
    fun `adds up foreground time per app`() {
        val totals = ScreenTimeCalculator.foregroundTimeByPackage(
            listOf(
                ev("insta", 10, FOREGROUND),
                ev("insta", 25, BACKGROUND),
                ev("chrome", 25, FOREGROUND),
                ev("chrome", 30, BACKGROUND),
                ev("insta", 40, FOREGROUND),
                ev("insta", 45, BACKGROUND)
            ),
            windowStart = 0L,
            windowEnd = 60 * min
        )
        assertEquals(20 * min, totals["insta"])
        assertEquals(5 * min, totals["chrome"])
    }

    @Test
    fun `switching apps without a background event closes the previous app`() {
        val totals = ScreenTimeCalculator.foregroundTimeByPackage(
            listOf(ev("a", 0, FOREGROUND), ev("b", 7, FOREGROUND), ev("b", 10, BACKGROUND)),
            windowStart = 0L,
            windowEnd = 60 * min
        )
        assertEquals(7 * min, totals["a"])
        assertEquals(3 * min, totals["b"])
    }

    @Test
    fun `screen off stops the clock`() {
        val totals = ScreenTimeCalculator.foregroundTimeByPackage(
            listOf(ev("yt", 0, FOREGROUND), ev("android", 12, SCREEN_OFF), ev("yt", 30, BACKGROUND)),
            windowStart = 0L,
            windowEnd = 60 * min
        )
        assertEquals(12 * min, totals["yt"])
    }

    @Test
    fun `app open since before midnight counts from the start of the day`() {
        val totals = ScreenTimeCalculator.foregroundTimeByPackage(
            listOf(ev("tiktok", 15, BACKGROUND)),
            windowStart = 0L,
            windowEnd = 60 * min
        )
        assertEquals(15 * min, totals["tiktok"])
    }

    @Test
    fun `app still open counts up to now`() {
        val totals = ScreenTimeCalculator.foregroundTimeByPackage(
            listOf(ev("reddit", 50, FOREGROUND)),
            windowStart = 0L,
            windowEnd = 60 * min
        )
        assertEquals(10 * min, totals["reddit"])
    }

    @Test
    fun `formats durations`() {
        assertEquals("0m", ScreenTimeCalculator.formatDuration(30_000L))
        assertEquals("45m", ScreenTimeCalculator.formatDuration(45 * min))
        assertEquals("2h 14m", ScreenTimeCalculator.formatDuration(134 * min))
        assertEquals("1h", ScreenTimeCalculator.formatDuration(60 * min))
    }

    @Test
    fun `home line shows today's totals`() {
        composeRule.setContent {
            UnhookTheme {
                ScreenTimeLine(
                    screenTime = ScreenTimeState(hasUsageAccess = true, totalMs = 134 * min, distractingMs = 45 * min),
                    onRequestAccess = {}
                )
            }
        }
        composeRule.onNodeWithText("Today 2h 14m · social 45m").assertIsDisplayed()
    }

    @Test
    fun `home line asks for access when it is missing`() {
        var asked = false
        composeRule.setContent {
            UnhookTheme {
                ScreenTimeLine(screenTime = ScreenTimeState(hasUsageAccess = false), onRequestAccess = { asked = true })
            }
        }
        composeRule.onNodeWithText("Tap to see today's screen time").assertIsDisplayed().performClick()
        assertTrue(asked)
    }

    @Test
    fun `daily limit is reached only when social time hits it`() {
        val used = ScreenTimeState(hasUsageAccess = true, totalMs = 200 * min, distractingMs = 60 * min)
        assertTrue(DailyLimit.isReached(used, 60))
        assertFalse(DailyLimit.isReached(used, 120))
        assertFalse(DailyLimit.isReached(used, DailyLimit.OFF))
        assertFalse(DailyLimit.isReached(used.copy(hasUsageAccess = false), 30))
    }

    @Test
    fun `daily limit falls back to one hour for unknown values`() {
        assertEquals(60, DailyLimit.sanitize(null))
        assertEquals(60, DailyLimit.sanitize(45))
        assertEquals(0, DailyLimit.sanitize(0))
        assertEquals(120, DailyLimit.sanitize(120))
    }

    @Test
    fun `sad face has droopy lids and outer brows pulled down`() {
        val sad = EmuExpressionPresets.forExpression(EmuFacialExpression.SAD)
        assertTrue(sad.left.topLidDrop > 0.2f)
        assertTrue(sad.left.browSlantDegrees > 0f)
        assertEquals(sad.left, sad.right)
    }

    @Test
    fun `home line shows the limit next to social time`() {
        composeRule.setContent {
            UnhookTheme {
                ScreenTimeLine(
                    screenTime = ScreenTimeState(hasUsageAccess = true, totalMs = 134 * min, distractingMs = 65 * min),
                    onRequestAccess = {},
                    dailyLimitMinutes = 60
                )
            }
        }
        composeRule.onNodeWithText("Today 2h 14m · social 1h 5m / 1h").assertIsDisplayed()
    }

    @Test
    fun `pause dialog mentions a used-up limit`() {
        composeRule.setContent {
            UnhookTheme {
                MindfulPauseDialog(
                    app = AppEntry("Instagram", "com.instagram.android", "Main", isKnownDistracting = true),
                    onContinue = {},
                    onDismiss = {},
                    limitReachedMinutes = 30
                )
            }
        }
        composeRule.onNodeWithText("You've passed today's 30m social limit. Emu misses you.").assertIsDisplayed()
    }

    // Day keys newest first: yesterday (12th) back to the 6th.
    private val week = listOf(20261211, 20261210, 20261209, 20261208, 20261207, 20261206, 20261205)

    @Test
    fun `first run builds the streak from the last week`() {
        // Under the limit for the last 3 days, over it 4 days ago.
        val under = setOf(0, 1, 2)
        val result = Streak.catchUp(StreakRecord(), week) { it in under }
        assertEquals(StreakRecord(days = 3, lastDayKey = 20261211), result)
    }

    @Test
    fun `a good new day adds one, asking only about that day`() {
        val asked = mutableListOf<Int>()
        val result = Streak.catchUp(StreakRecord(days = 4, lastDayKey = 20261210), week) {
            asked += it
            true
        }
        assertEquals(StreakRecord(days = 5, lastDayKey = 20261211), result)
        assertEquals(listOf(0), asked)
    }

    @Test
    fun `a day over the limit resets the streak`() {
        val result = Streak.catchUp(StreakRecord(days = 9, lastDayKey = 20261209), week) { index ->
            index == 0 // the 10th went over, the 11th was fine
        }
        assertEquals(StreakRecord(days = 1, lastDayKey = 20261211), result)
    }

    @Test
    fun `already counted today stays the same`() {
        val record = StreakRecord(days = 6, lastDayKey = 20261211)
        assertEquals(record, Streak.catchUp(record, week) { error("should not be asked") })
    }

    @Test
    fun `active streak hides once the limit is reached or switched off`() {
        val good = ScreenTimeState(hasUsageAccess = true, distractingMs = 10 * min, streakDays = 4)
        assertEquals(4, DailyLimit.activeStreak(good, 60))
        assertEquals(0, DailyLimit.activeStreak(good.copy(distractingMs = 70 * min), 60))
        assertEquals(0, DailyLimit.activeStreak(good, DailyLimit.OFF))
    }

    @Test
    fun `home line shows the streak`() {
        composeRule.setContent {
            UnhookTheme {
                ScreenTimeLine(
                    screenTime = ScreenTimeState(hasUsageAccess = true, totalMs = 90 * min, distractingMs = 20 * min, streakDays = 3),
                    onRequestAccess = {},
                    dailyLimitMinutes = 60
                )
            }
        }
        composeRule.onNodeWithText("🔥 3-day streak").assertIsDisplayed()
    }

    @Test
    fun `pause dialog encourages keeping the streak`() {
        composeRule.setContent {
            UnhookTheme {
                MindfulPauseDialog(
                    app = AppEntry("YouTube", "com.google.android.youtube", "Main", isKnownDistracting = true),
                    onContinue = {},
                    onDismiss = {},
                    streakDays = 5
                )
            }
        }
        composeRule.onNodeWithText("🔥 Don't break your 5-day streak.").assertIsDisplayed()
    }
}
