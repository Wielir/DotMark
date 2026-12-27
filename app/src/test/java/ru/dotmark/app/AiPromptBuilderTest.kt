package ru.dotmark.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dotmark.app.data.local.TextbookEntity
import ru.dotmark.app.domain.AiPromptBuilder

class AiPromptBuilderTest {

    @Test
    fun buildWithNoTextbooks() {
        val result = AiPromptBuilder.build(
            subject = "Алгебра",
            homework = "№ 376 (а, б)",
            textbooks = emptyList(),
            date = "2026-12-28"
        )
        assertTrue(result.contains("Алгебра"))
        assertTrue(result.contains("не указан"))
        assertTrue(result.contains("№ 376 (а, б)"))
        assertTrue(result.contains("2026-12-28"))
    }

    @Test
    fun buildWithSingleTextbook() {
        val book = TextbookEntity(
            id = 1,
            subjectName = "Алгебра",
            title = "Алгебра 9 класс",
            author = "Макарычев",
            gradeOrEdition = "2023",
            notes = "часть 1"
        )
        val result = AiPromptBuilder.build(
            subject = "Алгебра",
            homework = "№ 12",
            textbooks = listOf(book),
            date = "2026-12-28",
            lessonTopic = "Неравенства"
        )
        assertTrue(result.contains("Алгебра 9 класс — Макарычев (2023) [часть 1]"))
        assertTrue(result.contains("2026-12-28 (Неравенства)"))
    }

    @Test
    fun buildWithMultipleTextbooks() {
        val books = listOf(
            TextbookEntity(id = 1, subjectName = "Алгебра", title = "Макарычев"),
            TextbookEntity(id = 2, subjectName = "Алгебра", title = "Галицкий", author = "Галицкий М.Л.")
        )
        val result = AiPromptBuilder.build(
            subject = "Алгебра",
            homework = "§14 № 1",
            textbooks = books
        )
        assertTrue(result.contains("• Макарычев"))
        assertTrue(result.contains("• Галицкий — Галицкий М.Л."))
    }

    @Test
    fun buildWithCustomTemplate() {
        val result = AiPromptBuilder.build(
            template = "Реши {subject}: {homework} по {textbooks}",
            subject = "Физика",
            homework = "Задача 23.4",
            textbooks = listOf(TextbookEntity(id = 1, subjectName = "Физика", title = "Пёрышкин"))
        )
        assertEquals("Реши Физика: Задача 23.4 по Пёрышкин", result)
    }
}
