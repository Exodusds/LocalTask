package com.localtask.app

import com.localtask.app.core.Placement
import com.localtask.app.core.Rules
import com.localtask.app.core.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RulesTest {
    private fun day(text: String) = LocalDate.parse(text).toEpochDay()
    private val today = day("2026-12-22")
    private val inToday = Placement(Section.TODAY, null)
    private val inFuture = Placement(Section.FUTURE, null)

    @Test fun unfinishedTodayTaskRollsToPending() {
        assertEquals(Placement(Section.PENDING, today - 1), Rules.rollover(inToday, today - 1, today, true))
    }

    @Test fun toggleOffKeepsTaskInToday() {
        assertEquals(inToday, Rules.rollover(inToday, today - 1, today, false))
    }

    @Test fun rolloverIsRepeatable() {
        val once = Rules.rollover(inToday, today - 3, today, true)
        assertEquals(once, Rules.rollover(once, today - 3, today, true))
    }

    @Test fun futureTaskArrives() {
        assertEquals(inToday, Rules.rollover(inFuture, today, today, true))
        assertEquals(inToday, Rules.rollover(inFuture, today - 2, today, false))
        assertEquals(Placement(Section.PENDING, today - 2), Rules.rollover(inFuture, today - 2, today, true))
        assertEquals(inFuture, Rules.rollover(inFuture, today + 1, today, true))
    }

    @Test fun weeklySkipsMissedWeeks() {
        assertEquals(today + 7, Rules.nextOccurrence("WEEKLY", today, today))
        assertEquals(today + 4, Rules.nextOccurrence("WEEKLY", today - 24, today))
    }

    @Test fun monthlyKeepsItsDay() {
        val jan31 = day("2027-01-31")
        val rule = Rules.monthlyRule(jan31)
        val feb = Rules.nextOccurrence(rule, jan31, jan31)!!
        assertEquals(day("2027-02-28"), feb)
        assertEquals(day("2027-03-31"), Rules.nextOccurrence(rule, feb, feb))
        assertNull(Rules.nextOccurrence(null, jan31, jan31))
    }

    @Test fun binPruning() {
        val d = 86_400_000L
        assertTrue(Rules.shouldPrune(0, 30 * d, 30))
        assertFalse(Rules.shouldPrune(0, 30 * d - 1, 30))
        assertFalse(Rules.shouldPrune(0, 999 * d, 0))
        assertFalse(Rules.shouldPrune(null, 999 * d, 30))
    }

    @Test fun searchAndCsv() {
        assertTrue(Rules.matches("contract q4", "Review Q4", null, "contract"))
        assertFalse(Rules.matches("budget", "Review Q4"))
        assertEquals("\"'=1+1\"", Rules.csvCell("=1+1"))
        assertEquals("\"a \"\"b\"\"\"", Rules.csvCell("a \"b\""))
    }
}
