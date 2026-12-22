package com.localtask.app.core

import java.time.LocalDate
import java.time.YearMonth

/** Pure Kotlin business rules. Dates are epoch days, so time zones cannot shift a due date. */

enum class Priority { HIGH, NORMAL, LOW }

enum class Section { PENDING, TODAY, FUTURE }

data class Placement(val section: Section, val pendingSince: Long?)

object Rules {
    private const val DAY_MILLIS = 86_400_000L

    /** Where a task belongs when the user picks a date. */
    fun placementFor(due: Long, today: Long): Placement = when {
        due > today -> Placement(Section.FUTURE, null)
        due == today -> Placement(Section.TODAY, null)
        else -> Placement(Section.PENDING, due)
    }

    /** Day-change rule. Safe to run any number of times. */
    fun rollover(current: Placement, due: Long, today: Long, autoMove: Boolean): Placement = when {
        current.section == Section.PENDING -> current
        due > today -> current
        due < today && autoMove -> Placement(Section.PENDING, due)
        current.section == Section.FUTURE -> Placement(Section.TODAY, null)
        else -> current
    }

    /** "WEEKLY" or "MONTHLY:<day>". The stored day stops 31 Jan drifting to the 28th forever. */
    fun monthlyRule(due: Long): String = "MONTHLY:" + LocalDate.ofEpochDay(due).dayOfMonth

    /** First occurrence after both the old due date and today, or null if not repeating. */
    fun nextOccurrence(rule: String?, due: Long, today: Long): Long? {
        if (rule == null) return null
        val after = maxOf(due, today)
        if (rule == "WEEKLY") return due + ((after - due) / 7 + 1) * 7
        if (!rule.startsWith("MONTHLY")) return null
        val start = LocalDate.ofEpochDay(due)
        val anchor = rule.substringAfter(':', "").toIntOrNull()?.coerceIn(1, 31) ?: start.dayOfMonth
        var month = YearMonth.from(start)
        while (true) {
            month = month.plusMonths(1)
            val next = month.atDay(minOf(anchor, month.lengthOfMonth())).toEpochDay()
            if (next > after) return next
        }
    }

    /** retentionDays <= 0 means keep forever. */
    fun shouldPrune(deletedAt: Long?, now: Long, retentionDays: Int): Boolean =
        deletedAt != null && retentionDays > 0 && now - deletedAt >= retentionDays * DAY_MILLIS

    /** Every word of the query must appear somewhere in the given fields. */
    fun matches(query: String, vararg fields: String?): Boolean {
        val haystack = fields.filterNotNull().joinToString(" ").lowercase()
        return query.lowercase().split(' ').filter { it.isNotBlank() }.all { it in haystack }
    }

    /** Quotes a CSV cell and neutralises spreadsheet formulas. */
    fun csvCell(value: Any?): String {
        var text = value?.toString() ?: ""
        if (value is String && text.isNotEmpty() && text[0] in "=+-@\t\r") text = "'$text"
        return "\"" + text.replace("\"", "\"\"") + "\""
    }
}
