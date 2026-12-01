package com.cablejudge.app

import com.cablejudge.app.alarm.AlarmAction
import com.cablejudge.app.alarm.HeatAlarm
import com.cablejudge.app.battery.Heat
import com.cablejudge.app.judge.Grade
import com.cablejudge.app.judge.Judge
import com.cablejudge.app.judge.Sample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Runs on the PC, no phone needed: right-click this file > Run 'JudgeTest'. */
class JudgeTest {
    @Test
    fun currentIsNormalisedToMilliamps() {
        assertEquals(1500, Judge.toMilliamps(1_500_000))   // microamps
        assertEquals(1500, Judge.toMilliamps(-1_500_000))  // microamps, negative sign (e.g. Samsung)
        assertEquals(1500, Judge.toMilliamps(1500))        // already milliamps
        assertEquals(900, Judge.toMilliamps(-900))
    }

    @Test
    fun wattsAreCurrentTimesVoltage() {
        assertEquals(12.0, Sample(3000, 4000).watts, 0.0001)
    }

    @Test
    fun gradeBoundaries() {
        assertEquals(Grade.S, Judge.grade(25.0))
        assertEquals(Grade.S, Judge.grade(18.0))
        assertEquals(Grade.A, Judge.grade(12.0))
        assertEquals(Grade.B, Judge.grade(8.0))
        assertEquals(Grade.C, Judge.grade(4.5))
        assertEquals(Grade.D, Judge.grade(2.0))
        assertEquals(Grade.F, Judge.grade(0.5))
    }

    @Test
    fun heatBoundaries() {
        assertEquals(Heat.COOL, Heat.of(34.9))
        assertEquals(Heat.WARM, Heat.of(35.0))
        assertEquals(Heat.WARM, Heat.of(39.9))
        assertEquals(Heat.HOT, Heat.of(40.0))
    }

    @Test
    fun heatAlarmFiresOnceThenRearmsWhenCool() {
        assertEquals(AlarmAction.NONE, HeatAlarm.decide(alreadyAlerted = false, pluggedIn = true, celsius = 39.9))
        assertEquals(AlarmAction.FIRE, HeatAlarm.decide(alreadyAlerted = false, pluggedIn = true, celsius = 40.0))
        assertEquals(AlarmAction.NONE, HeatAlarm.decide(alreadyAlerted = false, pluggedIn = false, celsius = 45.0)) // not charging
        assertEquals(AlarmAction.NONE, HeatAlarm.decide(alreadyAlerted = true, pluggedIn = true, celsius = 41.0))  // no repeat beeps
        assertEquals(AlarmAction.NONE, HeatAlarm.decide(alreadyAlerted = true, pluggedIn = true, celsius = 38.5))  // still warm
        assertEquals(AlarmAction.REARM, HeatAlarm.decide(alreadyAlerted = true, pluggedIn = true, celsius = 37.9))
        assertEquals(AlarmAction.REARM, HeatAlarm.decide(alreadyAlerted = true, pluggedIn = false, celsius = 41.0)) // taken off the pad
    }

    @Test
    fun summaryNeedsEnoughSamples() {
        val ramp = listOf(100, 500, 1000, 1500, 2000).map { Sample(it, 4000) }
        assertNull(Judge.summarize(ramp))
    }

    @Test
    fun summaryIgnoresWarmupAndSpikes() {
        val ramp = listOf(100, 500, 1000, 1500, 2000).map { Sample(it, 4000) }
        val steady = listOf(2000, 2100, 9000, 1900, 2000, 2050).map { Sample(it, 4000) } // 9000 = spike
        assertEquals(8.1, Judge.summarize(ramp + steady)!!, 0.0001)
    }
}
