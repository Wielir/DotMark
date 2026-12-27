package ru.dotmark.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dotmark.app.data.TermMarksHelper
import ru.dotmark.app.data.api.DiaryEvent
import ru.dotmark.app.data.api.DiaryEventType
import ru.dotmark.app.data.api.MarkInfo
import ru.dotmark.app.data.api.SubjectTotal
import ru.dotmark.app.data.api.TermInfo
import ru.dotmark.app.domain.GradeCalculator

class GradeCalculatorTest {

    @Test
    fun weightedAverageComputesCorrectly() {
        val marks = listOf(
            MarkInfo("5", 5, weight = 2.0),
            MarkInfo("4", 4, weight = 1.0),
            MarkInfo("Осв", null, weight = 1.0, isSpecial = true)
        )
        val avg = GradeCalculator.weightedAverage(marks)!!
        assertEquals(14.0 / 3.0, avg, 0.001)
    }

    @Test
    fun weightedAverageEmptyReturnsNull() {
        assertNull(GradeCalculator.weightedAverage(emptyList()))
    }

    @Test
    fun gradesNeededForTargetCalculatesAccurately() {
        val marks = listOf(
            MarkInfo("4", 4, weight = 1.0),
            MarkInfo("4", 4, weight = 1.0)
        )
        // Current avg 4.0; need 2 fives to reach 4.5 (18 / 4 = 4.5)
        assertEquals(2, GradeCalculator.gradesNeededForTarget(marks, 4.5, gradeToAdd = 5))
        // Already at or above 4.0
        assertEquals(0, GradeCalculator.gradesNeededForTarget(marks, 4.0, gradeToAdd = 5))
        // Cannot reach 5.0 with 5s when avg < 5
        assertNull(GradeCalculator.gradesNeededForTarget(marks, 5.0, gradeToAdd = 5))
    }

    @Test
    fun mergeMarksStrictlyByTermNeverLeaksAcrossQuarters() {
        val terms = listOf(
            TermInfo(1, "1 четверть", false, "2026-09-01", "2026-11-04"),
            TermInfo(2, "2 четверть", true, "2026-11-05", "2027-01-10"),
            TermInfo(3, "3 четверть", false, "2027-01-11", "2027-04-04")
        )
        val totals = listOf(
            SubjectTotal(10, "Биология", termId = 1, termName = "1 четверть"),
            SubjectTotal(10, "Биология", termId = 2, termName = "2 четверть"),
            SubjectTotal(10, "Биология", termId = 3, termName = "3 четверть")
        )
        val q2Event = DiaryEvent(
            key = "g1",
            type = DiaryEventType.GRADE,
            subjectName = "Биология",
            title = "Оценка",
            text = "",
            date = "2026-12-20",
            markValue = "4",
            markWeight = 1.0
        )
        val merged = TermMarksHelper.mergeMarksStrictlyByTerm(totals, terms, listOf(q2Event))
        assertTrue(merged[0].marks.isEmpty())
        assertNull(merged[0].averageMark)
        assertEquals(listOf("4"), merged[1].marks.map { it.value })
        assertEquals(4.0, merged[1].averageMark!!, 0.001)
        assertTrue(merged[2].marks.isEmpty())
        assertNull(merged[2].averageMark)
    }
}
