package ru.dotmark.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import ru.dotmark.app.data.api.DiaryEvent
import ru.dotmark.app.data.api.DiaryEventType
import ru.dotmark.app.data.api.FlexibleParsers
import ru.dotmark.app.ui.events.EventsFilterEngine
import ru.dotmark.app.ui.events.EventsFilterState
import java.time.LocalDate

class EventsFilterAndMailTest {

    private val sampleEvents = listOf(
        DiaryEvent("1", DiaryEventType.HOMEWORK, "Алгебра", "ДЗ", "№ 10", "2026-12-26"),
        DiaryEvent("2", DiaryEventType.HOMEWORK, "Музыка", "ДЗ", "---Не указана---", "2026-12-27"),
        DiaryEvent("3", DiaryEventType.GRADE, "Биология", "Оценка", "", "2026-12-20", markValue = "5"),
        DiaryEvent("4", DiaryEventType.TERM_TOTAL, "История", "Итог", "", "2026-11-01", markValue = "5")
    )

    @Test
    fun filtersByTypePeriodSubjectAndPlaceholder() {
        val today = LocalDate.of(2026, 12, 27)
        val onlyRealHw = EventsFilterEngine.apply(
            sampleEvents,
            EventsFilterState(showGrades = false, showTermTotals = false, showYearTotals = false, hideEmptyPlaceholders = true),
            today
        )
        assertEquals(listOf("1"), onlyRealHw.map { it.key })

        val last7Days = EventsFilterEngine.apply(sampleEvents, EventsFilterState(periodDays = 7), today)
        assertEquals(listOf("2", "1", "3"), last7Days.map { it.key })

        val asc = EventsFilterEngine.apply(sampleEvents, EventsFilterState(sortDescending = false), today)
        assertEquals(listOf("4", "3", "1", "2"), asc.map { it.key })

        val bySubject = EventsFilterEngine.apply(sampleEvents, EventsFilterState(selectedSubjects = setOf("Биология")), today)
        assertEquals(listOf("3"), bySubject.map { it.key })
    }

    @Test
    fun parseSingleMessageHandlesNestedAndStringAuthor() {
        val raw = """
            {"id":42,"subject":"Консультация","text":"<p>В среду в 304 каб.</p>","sent":"2026-12-27T14:00:00","author":{"id":9,"name":"Иванова Е.П."},"read":false}
        """.trimIndent()
        val msg = FlexibleParsers.parseSingleMessage(raw)
        assertNotNull(msg)
        assertEquals(42, msg!!.id)
        assertEquals("Консультация", msg.subject)
        assertEquals("В среду в 304 каб.", msg.body)
        assertEquals("Иванова Е.П.", msg.authorName)
        assertEquals(9, msg.authorId)
        assertEquals("2026-12-27 14:00", msg.date)
    }
}
