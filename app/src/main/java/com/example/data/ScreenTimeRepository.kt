package com.example.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.example.model.AppUsageEvent
import com.example.model.ScreenTimeCalculator
import com.example.model.ScreenTimeState
import com.example.model.Streak
import com.example.model.StreakRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Reads today's app usage from Android. Needs the user to grant Usage Access in settings. */
class ScreenTimeRepository(private val context: Context) {

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Today's total phone time and the part spent in [distractingPackages].
     * Unhook itself is left out, since time on the home screen is not screen time worth counting.
     */
    suspend fun loadToday(distractingPackages: Set<String>): ScreenTimeState = withContext(Dispatchers.IO) {
        if (!hasUsageAccess()) return@withContext ScreenTimeState(hasUsageAccess = false)

        val usageStats = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext ScreenTimeState(hasUsageAccess = true)

        val now = System.currentTimeMillis()
        val byPackage = foregroundTime(usageStats, startOfDay(now), now)

        ScreenTimeState(
            hasUsageAccess = true,
            totalMs = byPackage.values.sum(),
            distractingMs = byPackage.filterKeys { it in distractingPackages }.values.sum()
        )
    }

    /**
     * Counts any finished days since [record] into the streak: a day keeps the streak going when
     * its social time stayed under [limitMinutes]. Returns [record] unchanged without Usage Access.
     */
    suspend fun catchUpStreak(
        record: StreakRecord,
        distractingPackages: Set<String>,
        limitMinutes: Int
    ): StreakRecord = withContext(Dispatchers.IO) {
        if (!hasUsageAccess()) return@withContext record
        val usageStats = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext record

        // Finished days, newest first, as [start, end) ranges and yyyyMMdd keys.
        val cal = Calendar.getInstance().apply { timeInMillis = startOfDay(System.currentTimeMillis()) }
        val ranges = ArrayList<LongRange>()
        val keys = ArrayList<Int>()
        repeat(Streak.MAX_BACKFILL_DAYS) {
            val end = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, -1)
            ranges += cal.timeInMillis until end
            keys += dayKey(cal)
        }

        val limitMs = limitMinutes * 60_000L
        Streak.catchUp(record, keys) { index ->
            val range = ranges[index]
            val social = foregroundTime(usageStats, range.first, range.last + 1)
                .filterKeys { it in distractingPackages }
                .values.sum()
            social < limitMs
        }
    }

    private fun foregroundTime(usageStats: UsageStatsManager, start: Long, end: Long): Map<String, Long> =
        ScreenTimeCalculator.foregroundTimeByPackage(readEvents(usageStats, start, end), start, end)
            .filterKeys { it != context.packageName }

    private fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun dayKey(cal: Calendar): Int =
        cal.get(Calendar.YEAR) * 10_000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)

    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun readEvents(usageStats: UsageStatsManager, start: Long, end: Long): List<AppUsageEvent> {
        val result = ArrayList<AppUsageEvent>()
        val usageEvents = usageStats.queryEvents(start, end) ?: return result
        val event = UsageEvents.Event()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val kind = when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> AppUsageEvent.Kind.FOREGROUND
                UsageEvents.Event.MOVE_TO_BACKGROUND -> AppUsageEvent.Kind.BACKGROUND
                EVENT_SCREEN_NON_INTERACTIVE, EVENT_DEVICE_SHUTDOWN -> AppUsageEvent.Kind.SCREEN_OFF
                else -> null
            } ?: continue
            result += AppUsageEvent(event.packageName ?: "", event.timeStamp, kind)
        }
        return result
    }

    private companion object {
        // Constant values from UsageEvents.Event, spelled out because they need newer API levels
        // than minSdk; older systems simply never send them.
        const val EVENT_SCREEN_NON_INTERACTIVE = 16 // API 28
        const val EVENT_DEVICE_SHUTDOWN = 26 // API 29
    }
}
