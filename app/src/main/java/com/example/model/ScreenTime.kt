package com.example.model

import androidx.compose.runtime.Immutable

/** Today's phone use, shown under the clock on the home screen. */
@Immutable
data class ScreenTimeState(
    val hasUsageAccess: Boolean = false,
    val totalMs: Long = 0L,
    val distractingMs: Long = 0L,
    /** Finished days in a row with social time under the daily limit. */
    val streakDays: Int = 0
)

/** Daily allowance for social / distracting apps. 0 means no limit. */
object DailyLimit {
    const val OFF = 0
    const val DEFAULT_MINUTES = 60
    val MINUTE_OPTIONS = listOf(OFF, 30, 60, 120)

    fun sanitize(minutes: Int?): Int =
        if (minutes != null && minutes in MINUTE_OPTIONS) minutes else DEFAULT_MINUTES

    /** True once today's social time has reached [limitMinutes]. Always false when the limit is off. */
    fun isReached(screenTime: ScreenTimeState, limitMinutes: Int): Boolean =
        limitMinutes > OFF && screenTime.hasUsageAccess &&
            screenTime.distractingMs >= limitMinutes * 60_000L

    /** The streak to show and celebrate: only while a limit is set and today is still within it. */
    fun activeStreak(screenTime: ScreenTimeState, limitMinutes: Int): Int =
        if (limitMinutes > OFF && screenTime.hasUsageAccess && !isReached(screenTime, limitMinutes)) {
            screenTime.streakDays
        } else {
            0
        }
}

/** The saved streak: its length and the last finished day (yyyyMMdd) already counted. */
data class StreakRecord(
    val days: Int = 0,
    val lastDayKey: Int = 0
)

object Streak {
    /** How many finished days back we read usage for. Android keeps only about a week of events. */
    const val MAX_BACKFILL_DAYS = 7

    /**
     * Brings [record] up to date.
     * [recentDayKeys] are finished days, newest (yesterday) first. [isUnderLimit] is asked only for
     * days not yet counted, by their index in [recentDayKeys]. If the last counted day is older than
     * the window (or there is none yet), the streak is rebuilt from the window alone.
     */
    fun catchUp(
        record: StreakRecord,
        recentDayKeys: List<Int>,
        isUnderLimit: (index: Int) -> Boolean
    ): StreakRecord {
        if (recentDayKeys.isEmpty()) return record
        val lastCountedIndex = recentDayKeys.indexOf(record.lastDayKey)
        if (lastCountedIndex == 0) return record

        val startDays = if (lastCountedIndex > 0) record.days else 0
        val pendingCount = if (lastCountedIndex > 0) lastCountedIndex else recentDayKeys.size
        var days = startDays
        for (index in pendingCount - 1 downTo 0) {
            days = if (isUnderLimit(index)) days + 1 else 0
        }
        return StreakRecord(days = days, lastDayKey = recentDayKeys.first())
    }
}

/** A foreground/background change for one app, reduced from Android's usage events. */
data class AppUsageEvent(
    val packageName: String,
    val timestamp: Long,
    val kind: Kind
) {
    enum class Kind {
        /** The app came to the foreground. */
        FOREGROUND,

        /** The app left the foreground. */
        BACKGROUND,

        /** The screen turned off or the phone shut down: nothing is in use any more. */
        SCREEN_OFF
    }
}

object ScreenTimeCalculator {

    /**
     * Adds up how long each app was in the foreground between [windowStart] and [windowEnd].
     * [events] must be in time order. An app already open at [windowStart] (its first event is a
     * BACKGROUND with no FOREGROUND before it) is counted from [windowStart].
     */
    fun foregroundTimeByPackage(
        events: List<AppUsageEvent>,
        windowStart: Long,
        windowEnd: Long
    ): Map<String, Long> {
        val totals = HashMap<String, Long>()
        var currentPackage: String? = null
        var currentStart = windowStart
        val seenPackages = HashSet<String>()

        fun close(at: Long) {
            val pkg = currentPackage ?: return
            val end = at.coerceIn(windowStart, windowEnd)
            val start = currentStart.coerceIn(windowStart, windowEnd)
            if (end > start) totals[pkg] = (totals[pkg] ?: 0L) + (end - start)
            currentPackage = null
        }

        for (event in events) {
            when (event.kind) {
                AppUsageEvent.Kind.FOREGROUND -> {
                    if (currentPackage != event.packageName) {
                        close(event.timestamp)
                        currentPackage = event.packageName
                        currentStart = event.timestamp
                    }
                }

                AppUsageEvent.Kind.BACKGROUND -> {
                    if (currentPackage == event.packageName) {
                        close(event.timestamp)
                    } else if (currentPackage == null && event.packageName !in seenPackages) {
                        // Opened before the window began and never seen since: count from the start.
                        val end = event.timestamp.coerceIn(windowStart, windowEnd)
                        if (end > windowStart) {
                            totals[event.packageName] = (totals[event.packageName] ?: 0L) + (end - windowStart)
                        }
                    }
                }

                AppUsageEvent.Kind.SCREEN_OFF -> close(event.timestamp)
            }
            seenPackages += event.packageName
        }
        close(windowEnd)
        return totals
    }

    /** "2h 14m", "1h", "45m" or "0m". */
    fun formatDuration(ms: Long): String {
        val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes == 0L -> "${hours}h"
            hours > 0L -> "${hours}h ${minutes}m"
            else -> "${minutes}m"
        }
    }
}
