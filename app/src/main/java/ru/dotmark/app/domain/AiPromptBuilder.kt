package ru.dotmark.app.domain

import ru.dotmark.app.data.local.TextbookEntity

object AiPromptBuilder {
    const val DEFAULT_TEMPLATE = """Помоги разобраться, как решить это домашнее задание. Объясни пошагово и понятно, чтобы я сам(а) понял(а) логику решения, а не просто списал(а) готовый ответ.

Предмет: {subject}
Учебник: {textbooks}
Дата / урок: {date}
Задание:
{homework}

Если в задании указаны номера упражнений или параграфов из учебника, опирайся на указанный учебник и сначала кратко напомни нужные правила или формулы."""

    fun formatTextbook(book: TextbookEntity): String {
        val sb = StringBuilder(book.title.trim())
        if (book.author.isNotBlank()) {
            sb.append(" — ").append(book.author.trim())
        }
        if (book.gradeOrEdition.isNotBlank()) {
            sb.append(" (").append(book.gradeOrEdition.trim()).append(")")
        }
        if (book.notes.isNotBlank()) {
            sb.append(" [").append(book.notes.trim()).append("]")
        }
        return sb.toString()
    }

    fun build(
        template: String = DEFAULT_TEMPLATE,
        subject: String,
        homework: String,
        textbooks: List<TextbookEntity> = emptyList(),
        date: String = "",
        lessonTopic: String = ""
    ): String {
        val booksText = if (textbooks.isEmpty()) {
            "не указан"
        } else if (textbooks.size == 1) {
            formatTextbook(textbooks.first())
        } else {
            textbooks.joinToString("\n") { "• ${formatTextbook(it)}" }
        }

        val effectiveDate = when {
            date.isNotBlank() && lessonTopic.isNotBlank() -> "$date ($lessonTopic)"
            date.isNotBlank() -> date
            lessonTopic.isNotBlank() -> lessonTopic
            else -> "не указана"
        }

        val effectiveTemplate = template.ifBlank { DEFAULT_TEMPLATE }
        return effectiveTemplate
            .replace("{subject}", subject.ifBlank { "не указан" })
            .replace("{textbooks}", booksText)
            .replace("{homework}", homework.trim().ifBlank { "текст задания пуст" })
            .replace("{date}", effectiveDate)
            .replace("{lesson_topic}", lessonTopic.ifBlank { "не указана" })
            .trim()
    }
}
