package com.jaryjay.defender.data

import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.core.content.edit

private const val LAST_TIME = "lastTime"
private const val LAST_UPTIME = "lastUptime"
private const val SAVE_INTERVAL = 60_000L

/** Network time, so that changing the phone's clock doesn't skip waits or add time. */
class TrustedClock(context: Context) {
    private val saved = context.getSharedPreferences("clock", Context.MODE_PRIVATE)

    @Synchronized
    fun now(): Long {
        val uptime = SystemClock.elapsedRealtime()
        val lastTime = saved.getLong(LAST_TIME, 0)
        val lastUptime = saved.getLong(LAST_UPTIME, 0)
        val sinceLast = if (uptime >= lastUptime) uptime - lastUptime else uptime

        val now = networkTime() ?: if (lastTime == 0L) return System.currentTimeMillis() else lastTime + sinceLast
        if (lastTime == 0L || uptime < lastUptime || sinceLast > SAVE_INTERVAL) {
            saved.edit {
                putLong(LAST_TIME, now)
                putLong(LAST_UPTIME, uptime)
            }
        }
        return now
    }

    private fun networkTime(): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        return runCatching { SystemClock.currentNetworkTimeClock().millis() }.getOrNull()
    }
}
