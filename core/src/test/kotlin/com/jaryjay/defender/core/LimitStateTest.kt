package com.jaryjay.defender.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class LimitStateTest {
    private val news = Hardcoded.newsMeter
    private val start = 1.days.inWholeMilliseconds
    private val state = LimitState().start(emptyMap(), start).advanceTo(start, today = 1)

    private fun after(time: Duration) = start + time.inWholeMilliseconds

    @Test
    fun `daily time runs out and returns the next day`() {
        val used = state.spend(news, 10.minutes).spend(news, 6.minutes)
        assertTrue(used.isUsedUp(news, start))
        assertFalse(used.isUsedUp(Hardcoded.youTubeMeter, start))
        assertEquals(15.minutes, used.advanceTo(after(1.days), today = 2).remaining(news))
        assertTrue(used.advanceTo(start, today = 0).isUsedUp(news, start))
    }

    @Test
    fun `game time rolls over up to the cap`() {
        val used = state.spend(GameMeter, 45.minutes)
        assertEquals(15.minutes, used.advanceTo(after(13.days), today = 14).remaining(GameMeter))
        assertEquals(75.minutes, used.advanceTo(after(14.days), today = 15).remaining(GameMeter))
        assertEquals(135.minutes, used.advanceTo(after(28.days), today = 29).remaining(GameMeter))
        assertEquals(4.hours, used.advanceTo(after(365.days), today = 366).remaining(GameMeter))
    }

    @Test
    fun `game time is not granted twice`() {
        val granted = state.advanceTo(after(14.days), today = 15)
        assertEquals(2.hours, granted.advanceTo(after(14.days), today = 15).remaining(GameMeter))
    }

    @Test
    fun `overrides wait two minutes and last ten`() {
        val asked = state.spend(news, 15.minutes).requestOverride(news, "reason", start)
        assertTrue(asked.isUsedUp(news, after(1.minutes)))
        assertFalse(asked.isUsedUp(news, after(2.minutes)))
        assertFalse(asked.isUsedUp(news, after(11.minutes)))
        assertTrue(asked.isUsedUp(news, after(12.minutes)))
    }

    @Test
    fun `overrides are limited to two a week and never cover games`() {
        val both = state.requestOverride(news, "a", start).requestOverride(Hardcoded.youTubeMeter, "b", start)
        assertEquals(0, both.overridesLeft)
        assertEquals(both, both.requestOverride(siteMeter("a.com"), "c", start))
        assertEquals(2, both.advanceTo(after(8.days), today = 9).overridesLeft)
        assertEquals(state, state.requestOverride(GameMeter, "d", start))
    }

    @Test
    fun `nothing is limited before setup`() {
        assertFalse(LimitState().isUsedUp(GameMeter, start))
    }

    @Test
    fun `moving apps to a looser group waits a day`() {
        val allowed = SortedApp(AppGroup.GAME).moveTo(AppGroup.ALLOWED, start)
        assertEquals(AppGroup.GAME, allowed.groupAt(after(23.hours)))
        assertEquals(AppGroup.ALLOWED, allowed.groupAt(after(24.hours)))
        assertEquals(allowed, allowed.moveTo(AppGroup.ALLOWED, after(1.hours)))
        assertEquals(SortedApp(AppGroup.GAME), allowed.moveTo(AppGroup.GAME, after(1.hours)))
        assertEquals(AppGroup.GAME, SortedApp(AppGroup.ALLOWED).moveTo(AppGroup.GAME, start).groupAt(start))
    }

    @Test
    fun `meters survive being saved by key`() {
        listOf(GameMeter, news, Hardcoded.youTubeMeter, siteMeter("a.com"), newAppMeter("com.a"))
            .forEach { assertEquals(it, meterFor(it.key)) }
    }
}
