package com.mafplanner.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CoreTest {
    @Test fun jalaliNowruz1404() {
        assertArrayEquals(intArrayOf(1404, 1, 1), Jal.toJalali(LocalDate.of(2025, 3, 21)))
    }

    @Test fun jalaliDecember2026() {
        assertArrayEquals(intArrayOf(1405, 9, 27), Jal.toJalali(LocalDate.of(2026, 12, 18)))
    }

    @Test fun weekStartIsSaturday() {
        assertEquals(LocalDate.of(2026, 12, 12), weekStart(LocalDate.of(2026, 12, 18)))
        assertEquals(LocalDate.of(2026, 12, 19), weekStart(LocalDate.of(2026, 12, 19)))
    }

    @Test fun mafValidParses() {
        val json = """{"format":"MAF","version":1,"week":{"startDate":"2026-12-19","endDate":"2026-12-25"},
            "tasks":[{"date":"2026-12-19","subject":"Math","startTime":"09:00","durationMinutes":60,"priority":"high"}]}"""
        val r = Maf.parse(json)
        assertTrue(r is MafResult.Ok)
        assertEquals(1, (r as MafResult.Ok).week.tasks.size)
        assertEquals(2, r.week.tasks[0].priority)
    }

    @Test fun mafInvalidRejected() {
        assertTrue(Maf.parse("not json") is MafResult.Error)
        assertTrue(Maf.parse("""{"format":"MAF","version":99,"week":{},"tasks":[]}""") is MafResult.Error)
        val badTask = """{"format":"MAF","version":1,"week":{"startDate":"2026-12-19","endDate":"2026-12-25"},"tasks":[{"date":"x"}]}"""
        assertTrue(Maf.parse(badTask) is MafResult.Error)
    }

    @Test fun timerElapsedUsesTimestamps() {
        val s = TimerState(mode = 1, running = true, accMs = 1000, sinceMs = 5000, countdownMin = 1)
        assertEquals(4000L, s.elapsed(8000))
        assertEquals(60_000L, s.phaseMs())
    }
}
