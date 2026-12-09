package com.jaryjay.defender.detect

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import com.jaryjay.defender.act.isInCall
import com.jaryjay.defender.core.GameMeter
import com.jaryjay.defender.core.Meter
import com.jaryjay.defender.core.newAppPackage
import com.jaryjay.defender.data.LimitStore
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val TICK = 1.seconds
private val LONGEST_TICK = 3.seconds

class TimeCounter(
    private val context: Context,
    private val limits: LimitStore,
    private val warn: (meter: Meter, minutesLeft: Long) -> Unit,
    private val onUsedUp: () -> Unit,
) {
    @Volatile var meters = emptySet<Meter>()

    private val power = context.getSystemService(PowerManager::class.java)
    private val keyguard = context.getSystemService(KeyguardManager::class.java)

    suspend fun run() {
        var last = SystemClock.elapsedRealtime()
        while (true) {
            delay(TICK)
            val now = SystemClock.elapsedRealtime()
            val elapsed = (now - last).milliseconds.coerceAtMost(LONGEST_TICK)
            last = now
            if (limits.state.value.isStarted && power.isInteractive && !keyguard.isKeyguardLocked) {
                meters.filterNot(::isCallInNewApp).forEach { count(it, elapsed) }
            }
        }
    }

    private fun isCallInNewApp(meter: Meter) = meter.newAppPackage != null && context.isInCall()

    private fun count(meter: Meter, elapsed: Duration) {
        var before = Duration.ZERO
        var isUsedUp = false
        val after = limits.update { now ->
            before = remaining(meter)
            spend(meter, elapsed).also { isUsedUp = it.isUsedUp(meter, now) }
        }.remaining(meter)

        val warnings = if (meter == GameMeter) listOf(15.minutes, 5.minutes) else listOf(1.minutes)
        warnings.find { it in after..<before }?.let { warn(meter, it.inWholeMinutes) }
        if (isUsedUp) onUsedUp()
    }
}
