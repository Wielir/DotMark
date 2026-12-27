package ru.dotmark.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dotmark.app.data.api.DiaryEvent
import ru.dotmark.app.data.api.DiaryEventType
import ru.dotmark.app.domain.NotificationDiff

class NotificationDiffTest {
    private fun ev(key: String) = DiaryEvent(
        key = key,
        type = DiaryEventType.GRADE,
        subjectName = "Алгебра",
        title = "Оценка",
        text = "",
        date = "2026-12-27",
        markValue = "5"
    )

    @Test
    fun firstRunSeedsWithoutSpamming() {
        val res = NotificationDiff.computeNewEvents(emptySet(), listOf(ev("a"), ev("b")))
        assertTrue(res.shouldSeedOnly)
        assertTrue(res.newEvents.isEmpty())
    }

    @Test
    fun subsequentRunReturnsOnlyUnseenEvents() {
        val res = NotificationDiff.computeNewEvents(setOf("a"), listOf(ev("a"), ev("b"), ev("c")))
        assertFalse(res.shouldSeedOnly)
        assertEquals(listOf("b", "c"), res.newEvents.map { it.key })
    }
}
