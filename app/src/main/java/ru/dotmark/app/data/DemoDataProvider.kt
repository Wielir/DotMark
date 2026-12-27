package ru.dotmark.app.data

import ru.dotmark.app.data.api.AnnouncementItem
import ru.dotmark.app.data.api.AttachmentInfo
import ru.dotmark.app.data.api.DiaryEvent
import ru.dotmark.app.data.api.DiaryEventType
import ru.dotmark.app.data.api.HomeworkInfo
import ru.dotmark.app.data.api.LessonItem
import ru.dotmark.app.data.api.MailMessage
import ru.dotmark.app.data.api.MailRecipient
import ru.dotmark.app.data.api.MarkInfo
import ru.dotmark.app.data.api.SubjectInfo
import ru.dotmark.app.data.api.SubjectTotal
import ru.dotmark.app.data.api.TermInfo
import ru.dotmark.app.data.local.TextbookEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object DemoDataProvider {
    private val fmt = DateTimeFormatter.ISO_LOCAL_DATE

    val sampleTextbooks = listOf(
        TextbookEntity(
            subjectName = "Алгебра",
            title = "Алгебра 9 класс",
            author = "Макарычев Ю.Н., Миндюк Н.Г.",
            gradeOrEdition = "Просвещение, 2023",
            notes = "Учебник основной части"
        ),
        TextbookEntity(
            subjectName = "Алгебра",
            title = "Сборник задач по алгебре",
            author = "Галицкий М.Л., Гольдман А.М.",
            gradeOrEdition = "8–9 класс",
            notes = "Повышенный уровень",
            enabledByDefault = false
        ),
        TextbookEntity(
            subjectName = "Физика",
            title = "Физика 9 класс",
            author = "Пёрышкин А.В., Гутник Е.М.",
            gradeOrEdition = "Дрофа, 2022"
        ),
        TextbookEntity(
            subjectName = "Русский язык",
            title = "Русский язык 9 класс",
            author = "Бархударов С.Г., Крючков С.Е.",
            gradeOrEdition = "Просвещение, 2023"
        ),
        TextbookEntity(
            subjectName = "Геометрия",
            title = "Геометрия 7–9 класс",
            author = "Атанасян Л.С.",
            gradeOrEdition = "Просвещение"
        )
    )

    val subjects = listOf(
        SubjectInfo(1, "Алгебра", "Алг"),
        SubjectInfo(2, "Геометрия", "Геом"),
        SubjectInfo(3, "Физика", "Физ"),
        SubjectInfo(4, "Русский язык", "Рус"),
        SubjectInfo(5, "Литература", "Лит"),
        SubjectInfo(6, "История", "Ист"),
        SubjectInfo(7, "Информатика", "Инф"),
        SubjectInfo(8, "Английский язык", "Англ")
    )

    val terms = listOf(
        TermInfo(1, "1 четверть", isCurrent = false, "2026-09-01", "2026-10-25"),
        TermInfo(2, "2 четверть", isCurrent = true, "2026-11-05", "2026-12-28"),
        TermInfo(3, "Год", isCurrent = false, "2026-09-01", "2027-05-31")
    )

    fun events(today: LocalDate = LocalDate.now()): List<DiaryEvent> = listOf(
        DiaryEvent(
            key = "demo_g1",
            type = DiaryEventType.GRADE,
            subjectName = "Алгебра",
            title = "Контрольная работа",
            text = "Квадратичные неравенства и метод интервалов",
            date = today.format(fmt),
            markValue = "5",
            markWeight = 2.0,
            comment = "Отлично оформлены все шаги"
        ),
        DiaryEvent(
            key = "demo_hw1",
            type = DiaryEventType.HOMEWORK,
            subjectName = "Алгебра",
            title = "Домашнее задание",
            text = "§14, № 376 (а, б, в), № 382. Решить методом интервалов и начертить числовую ось.",
            date = today.plusDays(1).format(fmt),
            assignmentId = 1001,
            attachments = listOf(AttachmentInfo(11, "Памятка_метод_интервалов.pdf", 245_000))
        ),
        DiaryEvent(
            key = "demo_hw2",
            type = DiaryEventType.HOMEWORK,
            subjectName = "Физика",
            title = "Домашнее задание",
            text = "§23 (Закон сохранения импульса), задачи 23.4 и 23.7 письменно в тетради с дано и рисунком.",
            date = today.plusDays(1).format(fmt),
            assignmentId = 1002
        ),
        DiaryEvent(
            key = "demo_g2",
            type = DiaryEventType.GRADE,
            subjectName = "Физика",
            title = "Лабораторная работа",
            text = "Исследование равноускоренного движения",
            date = today.minusDays(1).format(fmt),
            markValue = "4",
            markWeight = 1.5,
            comment = "Забыта погрешность во втором измерении"
        ),
        DiaryEvent(
            key = "demo_hw3",
            type = DiaryEventType.HOMEWORK,
            subjectName = "Русский язык",
            title = "Домашнее задание",
            text = "Упр. 184 — переписать, расставить знаки препинания в сложноподчинённом предложении, выделить грамматические основы.",
            date = today.plusDays(2).format(fmt),
            assignmentId = 1003
        ),
        DiaryEvent(
            key = "demo_g3",
            type = DiaryEventType.GRADE,
            subjectName = "История",
            title = "Устный ответ",
            text = "Реформы XIX века",
            date = today.minusDays(2).format(fmt),
            markValue = "5",
            markWeight = 1.0
        ),
        DiaryEvent(
            key = "demo_hw4",
            type = DiaryEventType.HOMEWORK,
            subjectName = "Геометрия",
            title = "Домашнее задание",
            text = "П. 80–81 (Векторы), № 756, № 763 (а, б). Доказать через правило параллелограмма.",
            date = today.plusDays(2).format(fmt),
            assignmentId = 1004
        ),
        DiaryEvent(
            key = "demo_g4",
            type = DiaryEventType.GRADE,
            subjectName = "Информатика",
            title = "Практическая работа",
            text = "Рекурсивные алгоритмы на Python",
            date = today.minusDays(3).format(fmt),
            markValue = "5",
            markWeight = 2.0
        ),
        DiaryEvent(
            key = "demo_g5",
            type = DiaryEventType.GRADE,
            subjectName = "Английский язык",
            title = "Самостоятельная работа",
            text = "Passive Voice & Reported Speech",
            date = today.minusDays(4).format(fmt),
            markValue = "3",
            markWeight = 1.0,
            comment = "Повторить неправильные глаголы"
        )
    )

    fun lessonsForRange(start: LocalDate, end: LocalDate): List<LessonItem> {
        val result = mutableListOf<LessonItem>()
        var d = start
        while (!d.isAfter(end)) {
            val dow = d.dayOfWeek.value
            val ds = d.format(fmt)
            if (dow in 1..6) {
                result.addAll(dayTemplate(dow, ds))
            }
            d = d.plusDays(1)
        }
        return result
    }

    private fun dayTemplate(dow: Int, ds: String): List<LessonItem> = when (dow % 3) {
        1 -> listOf(
            LessonItem(
                classmeetingId = dow * 10 + 1, number = 1, date = ds,
                startTime = "08:30", endTime = "09:15", subjectId = 1, subjectName = "Алгебра",
                teacherName = "Иванова Е.П.", room = "304",
                topic = "Решение систем неравенств",
                marks = listOf(MarkInfo("5", 5, 2.0, "Отлично оформлено", "Контрольная работа")),
                homeworks = listOf(
                    HomeworkInfo(1001, "§14, № 376 (а, б, в), № 382. Решить методом интервалов и начертить числовую ось.", dueDate = ds,
                        attachments = listOf(AttachmentInfo(11, "Памятка_метод_интервалов.pdf", 245_000)))
                )
            ),
            LessonItem(
                classmeetingId = dow * 10 + 2, number = 2, date = ds,
                startTime = "09:25", endTime = "10:10", subjectId = 3, subjectName = "Физика",
                teacherName = "Соколов Д.А.", room = "218",
                topic = "Закон сохранения импульса",
                homeworks = listOf(
                    HomeworkInfo(1002, "§23, задачи 23.4 и 23.7 письменно в тетради с дано и рисунком.", dueDate = ds)
                )
            ),
            LessonItem(
                classmeetingId = dow * 10 + 3, number = 3, date = ds,
                startTime = "10:30", endTime = "11:15", subjectId = 4, subjectName = "Русский язык",
                teacherName = "Морозова О.В.", room = "112",
                topic = "Сложноподчинённые предложения с несколькими придаточными",
                homeworks = listOf(
                    HomeworkInfo(1003, "Упр. 184 — переписать, расставить знаки препинания и выделить основы.", dueDate = ds)
                )
            ),
            LessonItem(
                classmeetingId = dow * 10 + 4, number = 4, date = ds,
                startTime = "11:30", endTime = "12:15", subjectId = 7, subjectName = "Информатика",
                teacherName = "Лебедев А.С.", room = "401",
                topic = "Рекурсия и мемоизация",
                marks = listOf(MarkInfo("5", 5, 2.0, "", "Практическая работа"))
            )
        )
        2 -> listOf(
            LessonItem(
                classmeetingId = dow * 10 + 1, number = 1, date = ds,
                startTime = "08:30", endTime = "09:15", subjectId = 2, subjectName = "Геометрия",
                teacherName = "Иванова Е.П.", room = "304",
                topic = "Сложение и вычитание векторов",
                homeworks = listOf(
                    HomeworkInfo(1004, "П. 80–81 (Векторы), № 756, № 763 (а, б). Доказать через правило параллелограмма.", dueDate = ds)
                )
            ),
            LessonItem(
                classmeetingId = dow * 10 + 2, number = 2, date = ds,
                startTime = "09:25", endTime = "10:10", subjectId = 6, subjectName = "История",
                teacherName = "Волков Н.И.", room = "205",
                topic = "Великие реформы 1860–1870-х гг.",
                marks = listOf(MarkInfo("5", 5, 1.0, "Уверенный ответ"))
            ),
            LessonItem(
                classmeetingId = dow * 10 + 3, number = 3, date = ds,
                startTime = "10:30", endTime = "11:15", subjectId = 8, subjectName = "Английский язык",
                teacherName = "Смирнова А.К.", room = "108",
                topic = "Passive Voice Practice",
                marks = listOf(MarkInfo("3", 3, 1.0, "Повторить неправильные глаголы")),
                homeworks = listOf(
                    HomeworkInfo(1005, "SB p. 54 ex. 3, 4; выучить таблицу неправильных глаголов (группа B).", dueDate = ds)
                )
            )
        )
        else -> listOf(
            LessonItem(
                classmeetingId = dow * 10 + 1, number = 1, date = ds,
                startTime = "08:30", endTime = "09:15", subjectId = 5, subjectName = "Литература",
                teacherName = "Морозова О.В.", room = "112",
                topic = "А.С. Грибоедов «Горе от ума»",
                homeworks = listOf(
                    HomeworkInfo(1006, "Выучить монолог Чацкого «А судьи кто?» (до строки «Где, укажите нам...»).", dueDate = ds)
                )
            ),
            LessonItem(
                classmeetingId = dow * 10 + 2, number = 2, date = ds,
                startTime = "09:25", endTime = "10:10", subjectId = 1, subjectName = "Алгебра",
                teacherName = "Иванова Е.П.", room = "304",
                topic = "Дробно-рациональные неравенства",
                marks = listOf(MarkInfo("4", 4, 1.0))
            ),
            LessonItem(
                classmeetingId = dow * 10 + 3, number = 3, date = ds,
                startTime = "10:30", endTime = "11:15", subjectId = 3, subjectName = "Физика",
                teacherName = "Соколов Д.А.", room = "218",
                topic = "Лабораторная работа №3",
                marks = listOf(MarkInfo("4", 4, 1.5, "Забыта погрешность"))
            )
        )
    }

    val totals = listOf(
        SubjectTotal(
            subjectId = 1, subjectName = "Алгебра", termId = 2, termName = "2 четверть",
            marks = listOf(
                MarkInfo("5", 5, 2.0, "", "Контрольная"),
                MarkInfo("4", 4, 1.0, "", "Самостоятельная"),
                MarkInfo("5", 5, 1.0, "", "Устный ответ"),
                MarkInfo("4", 4, 1.5, "", "Тест")
            ),
            averageMark = 4.55,
            classAverage = 3.92
        ),
        SubjectTotal(
            subjectId = 2, subjectName = "Геометрия", termId = 2, termName = "2 четверть",
            marks = listOf(
                MarkInfo("4", 4, 2.0, "", "Контрольная"),
                MarkInfo("4", 4, 1.0, "", "Работа у доски"),
                MarkInfo("5", 5, 1.0, "", "ДЗ")
            ),
            averageMark = 4.25,
            classAverage = 3.80
        ),
        SubjectTotal(
            subjectId = 3, subjectName = "Физика", termId = 2, termName = "2 четверть",
            marks = listOf(
                MarkInfo("4", 4, 1.5, "", "Лабораторная"),
                MarkInfo("5", 5, 1.0, "", "Ответ у доски"),
                MarkInfo("4", 4, 1.0, "", "Тест")
            ),
            averageMark = 4.29,
            classAverage = 3.74
        ),
        SubjectTotal(
            subjectId = 4, subjectName = "Русский язык", termId = 2, termName = "2 четверть",
            marks = listOf(
                MarkInfo("5", 5, 2.0, "", "Диктант"),
                MarkInfo("5", 5, 1.0, "", "Сочинение"),
                MarkInfo("4", 4, 1.0, "", "Упражнение")
            ),
            averageMark = 4.75,
            classAverage = 4.05
        ),
        SubjectTotal(
            subjectId = 7, subjectName = "Информатика", termId = 2, termName = "2 четверть",
            marks = listOf(
                MarkInfo("5", 5, 2.0, "", "Практическая"),
                MarkInfo("5", 5, 1.0, "", "Тест")
            ),
            averageMark = 5.0,
            finalMark = "5",
            classAverage = 4.35
        ),
        SubjectTotal(
            subjectId = 8, subjectName = "Английский язык", termId = 2, termName = "2 четверть",
            marks = listOf(
                MarkInfo("4", 4, 1.0, "", "Аудирование"),
                MarkInfo("3", 3, 1.0, "", "Самостоятельная"),
                MarkInfo("4", 4, 1.5, "", "Чтение")
            ),
            averageMark = 3.71,
            classAverage = 3.95
        )
    )

    val mailMessages = listOf(
        MailMessage(
            id = 501,
            subject = "Консультация по алгебре перед итоговой",
            body = "Добрый день! В среду после 6-го урока состоится дополнительная консультация в кабинете 304. Разберём сложные задания с параметрами и метод интервалов.",
            authorName = "Иванова Елена Петровна",
            authorId = 201,
            date = "2026-12-27 14:20",
            isRead = false,
            boxType = "Inbox"
        ),
        MailMessage(
            id = 502,
            subject = "Справка для олимпиады по физике",
            body = "Пожалуйста, подтвердите участие в муниципальном этапе до пятницы. Бланк согласия прикреплён ниже.",
            authorName = "Соколов Дмитрий Андреевич",
            authorId = 202,
            date = "2026-12-26 09:45",
            isRead = true,
            boxType = "Inbox",
            attachments = listOf(AttachmentInfo(99, "Согласие_Олимпиада.docx", 38_400))
        ),
        MailMessage(
            id = 503,
            subject = "Вопрос по лабораторной работе №3",
            body = "Здравствуйте, Дмитрий Андреевич! Можно ли донести расчёт погрешности к следующему уроку?",
            authorName = "Вы",
            authorId = 1,
            date = "2026-12-25 18:10",
            isRead = true,
            boxType = "Sent"
        )
    )

    val announcements = listOf(
        AnnouncementItem(
            id = 701,
            title = "График зимних каникул",
            text = "Учебная четверть завершается 28 декабря. Зимние каникулы продлятся с 29 декабря по 11 января включительно. Выход в школу — 12 января.",
            date = "2026-12-24",
            author = "Администрация школы"
        ),
        AnnouncementItem(
            id = 702,
            title = "Олимпиада по информатике",
            text = "Регистрация на школьный этап открыта до 30 декабря. Участие бесплатное, с собой иметь пропуск и тетрадь для черновиков.",
            date = "2026-12-22",
            author = "Кафедра информатики"
        )
    )

    val recipients = listOf(
        MailRecipient(201, "Иванова Елена Петровна", "Учитель математики", "ГБОУ Школа №1"),
        MailRecipient(202, "Соколов Дмитрий Андреевич", "Учитель физики", "ГБОУ Школа №1"),
        MailRecipient(203, "Морозова Ольга Васильевна", "Учитель русского языка", "ГБОУ Школа №1"),
        MailRecipient(204, "Лебедев Алексей Сергеевич", "Учитель информатики", "ГБОУ Школа №1")
    )
}
