package ru.dotmark.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import ru.dotmark.app.data.api.AnnouncementItem
import ru.dotmark.app.data.api.AttachmentInfo
import ru.dotmark.app.data.api.DiaryEvent
import ru.dotmark.app.data.api.DiaryEventType
import ru.dotmark.app.data.api.FlexibleParsers
import ru.dotmark.app.data.api.LessonItem
import ru.dotmark.app.data.api.MailMessage
import ru.dotmark.app.data.api.MailRecipient
import ru.dotmark.app.data.api.MarkInfo
import ru.dotmark.app.data.api.RegionalApiClient
import ru.dotmark.app.data.api.SubjectInfo
import ru.dotmark.app.data.api.SubjectTotal
import ru.dotmark.app.data.api.TermInfo
import ru.dotmark.app.data.api.UserContext
import ru.dotmark.app.data.auth.TokenStorage
import ru.dotmark.app.data.local.CacheDao
import ru.dotmark.app.data.local.CachedPayloadEntity
import ru.dotmark.app.data.local.SeenEventDao
import ru.dotmark.app.data.local.TextbookDao
import ru.dotmark.app.data.local.TextbookEntity
import ru.dotmark.app.domain.GradeCalculator
import java.io.File
import java.time.LocalDate

data class DataResult<T>(
    val data: T,
    val fromCache: Boolean = false,
    val errorMessage: String? = null
)

object TermMarksHelper {
    /**
     * Enriches per-term [totals] using grade [events] STRICTLY matching each term's
     * [TermInfo.startDate]..[TermInfo.endDate] (ISO YYYY-MM-DD). Never leaks marks from
     * one quarter into another!
     */
    fun mergeMarksStrictlyByTerm(
        totals: List<SubjectTotal>,
        terms: List<TermInfo>,
        events: List<DiaryEvent>
    ): List<SubjectTotal> {
        if (totals.isEmpty() || events.isEmpty()) return totals
        val termsById = terms.associateBy { it.id }
        val gradeEvents = events.filter {
            it.type == DiaryEventType.GRADE && !it.markValue.isNullOrBlank() && it.date.length >= 10
        }
        if (gradeEvents.isEmpty()) return totals

        return totals.map { total ->
            if (total.marks.isNotEmpty()) return@map total
            val term = termsById[total.termId] ?: return@map total
            if (term.startDate.length < 10 || term.endDate.length < 10) return@map total

            val subjKey = total.subjectName.trim().lowercase()
            val matching = gradeEvents.filter { ev ->
                val d = ev.date.take(10)
                d >= term.startDate.take(10) &&
                    d <= term.endDate.take(10) &&
                    ev.subjectName.trim().lowercase() == subjKey
            }.map { e ->
                MarkInfo(
                    value = e.markValue!!,
                    numericValue = e.markValue.toIntOrNull(),
                    weight = e.markWeight,
                    comment = e.comment,
                    assignmentName = e.text,
                    assignmentType = e.title
                )
            }
            if (matching.isNotEmpty()) {
                total.copy(
                    marks = matching,
                    averageMark = total.averageMark ?: GradeCalculator.weightedAverage(matching)
                )
            } else total
        }
    }
}

class DiaryRepository(
    private val api: RegionalApiClient,
    private val tokenStorage: TokenStorage,
    private val cacheDao: CacheDao,
    val textbookDao: TextbookDao,
    val seenEventDao: SeenEventDao
) {
    private val json = FlexibleParsers.json

    val isDemo: Boolean
        get() = tokenStorage.current.isDemoMode

    fun observeTextbooks(): Flow<List<TextbookEntity>> = textbookDao.observeAll()

    suspend fun ensureDemoTextbooksSeeded() = withContext(Dispatchers.IO) {
        if (textbookDao.count() == 0) {
            DemoDataProvider.sampleTextbooks.forEach { textbookDao.insert(it) }
        }
    }

    suspend fun loadUserContext(): UserContext = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext UserContext(userId = 1, userName = "Александр (Демо)")
        val ctx = api.getUsers()
        val first = ctx.students.firstOrNull()
        if (first != null) {
            val prevSid = tokenStorage.current.selectedStudentId
            val yearId = if (first.schoolYearId > 0) first.schoolYearId else api.getSchoolYearId(first.id)
            tokenStorage.updateStudent(
                studentId = first.id,
                studentName = first.name,
                userId = if (ctx.userId > 0) ctx.userId else first.userId,
                schoolYearId = yearId
            )
            if (prevSid <= 0) {
                cacheDao.clearAll()
            }
        }
        ctx
    }

    suspend fun getCachedEvents(): List<DiaryEvent> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.events()
        val sid = tokenStorage.current.selectedStudentId
        if (sid <= 0) return@withContext emptyList()
        cacheDao.get("events_$sid")?.let {
            runCatching { json.decodeFromString<List<DiaryEvent>>(it.jsonData) }.getOrNull()
        }.orEmpty()
    }

    suspend fun getCachedLessons(startDate: LocalDate, endDate: LocalDate): List<LessonItem> =
        withContext(Dispatchers.IO) {
            if (isDemo) return@withContext DemoDataProvider.lessonsForRange(startDate, endDate)
            val sid = tokenStorage.current.selectedStudentId
            if (sid <= 0) return@withContext emptyList()
            cacheDao.get("lessons_${sid}_${startDate}_${endDate}")?.let {
                runCatching { json.decodeFromString<List<LessonItem>>(it.jsonData) }.getOrNull()
            }.orEmpty()
        }

    suspend fun getCachedTerms(): List<TermInfo> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.terms
        val sid = tokenStorage.current.selectedStudentId
        if (sid <= 0) return@withContext emptyList()
        cacheDao.get("terms_$sid")?.let {
            runCatching { json.decodeFromString<List<TermInfo>>(it.jsonData) }.getOrNull()
        }.orEmpty()
    }

    suspend fun getCachedSubjects(): List<SubjectInfo> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.subjects
        val sid = tokenStorage.current.selectedStudentId
        if (sid <= 0) return@withContext emptyList()
        cacheDao.get("subjects_$sid")?.let {
            runCatching { json.decodeFromString<List<SubjectInfo>>(it.jsonData) }.getOrNull()
        }.orEmpty()
    }

    suspend fun getCachedTotals(): List<SubjectTotal> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.totals
        val sid = tokenStorage.current.selectedStudentId
        if (sid <= 0) return@withContext emptyList()
        cacheDao.get("totals_$sid")?.let {
            runCatching { json.decodeFromString<List<SubjectTotal>>(it.jsonData) }.getOrNull()
        }.orEmpty()
    }

    suspend fun getCachedMessages(boxType: String): List<MailMessage> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.mailMessages.filter { it.boxType.equals(boxType, true) }
        val uid = tokenStorage.current.selectedUserId
        if (uid <= 0) return@withContext emptyList()
        cacheDao.get("mail_${uid}_$boxType")?.let {
            runCatching { json.decodeFromString<List<MailMessage>>(it.jsonData) }.getOrNull()
        }.orEmpty()
    }

    suspend fun getCachedAnnouncements(): List<AnnouncementItem> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.announcements
        val sid = tokenStorage.current.selectedStudentId
        if (sid <= 0) return@withContext emptyList()
        cacheDao.get("announcements_$sid")?.let {
            runCatching { json.decodeFromString<List<AnnouncementItem>>(it.jsonData) }.getOrNull()
        }.orEmpty()
    }

    suspend fun getEvents(preferCacheMs: Long = 0L): DataResult<List<DiaryEvent>> =
        withContext(Dispatchers.IO) {
            if (isDemo) return@withContext DataResult(DemoDataProvider.events())
            var activeSid = tokenStorage.current.selectedStudentId
            if (activeSid <= 0) {
                runCatching { loadUserContext() }
                activeSid = tokenStorage.current.selectedStudentId
            }
            if (activeSid <= 0) {
                return@withContext DataResult(emptyList(), errorMessage = "Не удалось определить профиль ученика")
            }
            val cacheKey = "events_$activeSid"
            if (preferCacheMs > 0L) {
                val cachedRow = cacheDao.get(cacheKey)
                if (cachedRow != null && System.currentTimeMillis() - cachedRow.updatedAt < preferCacheMs) {
                    val parsed = runCatching { json.decodeFromString<List<DiaryEvent>>(cachedRow.jsonData) }.getOrNull()
                    if (!parsed.isNullOrEmpty()) return@withContext DataResult(parsed, fromCache = true)
                }
            }
            try {
                val items = api.getPeriodEventsOrFallback(activeSid)
                cacheDao.put(CachedPayloadEntity(cacheKey, json.encodeToString(items)))
                DataResult(items)
            } catch (e: Exception) {
                val cached = cacheDao.get(cacheKey)?.let {
                    runCatching { json.decodeFromString<List<DiaryEvent>>(it.jsonData) }.getOrNull()
                }
                DataResult(cached.orEmpty(), fromCache = cached != null, errorMessage = e.message)
            }
        }

    suspend fun getLessons(
        startDate: LocalDate,
        endDate: LocalDate,
        eventsHint: List<DiaryEvent> = emptyList()
    ): DataResult<List<LessonItem>> =
        withContext(Dispatchers.IO) {
            if (isDemo) return@withContext DataResult(DemoDataProvider.lessonsForRange(startDate, endDate))
            val sid = tokenStorage.current.selectedStudentId
            val cacheKey = "lessons_${sid}_${startDate}_${endDate}"
            try {
                val apiItems = api.getClassmeetings(sid, startDate, endDate)
                val evSource = eventsHint.ifEmpty { getCachedEvents() }
                val items = enrichLessonsWithEvents(apiItems, evSource, startDate, endDate)
                cacheDao.put(CachedPayloadEntity(cacheKey, json.encodeToString(items)))
                DataResult(items)
            } catch (e: Exception) {
                val cached = cacheDao.get(cacheKey)?.let {
                    runCatching { json.decodeFromString<List<LessonItem>>(it.jsonData) }.getOrNull()
                }
                DataResult(cached.orEmpty(), fromCache = cached != null, errorMessage = e.message)
            }
        }

    private fun enrichLessonsWithEvents(
        lessons: List<LessonItem>,
        events: List<DiaryEvent>,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<LessonItem> {
        val startStr = startDate.toString()
        val endStr = endDate.toString()
        val rangeEvents = events.filter { it.date.length >= 10 && it.date.take(10) in startStr..endStr }
        if (rangeEvents.isEmpty()) return lessons

        val eventsByCm = rangeEvents.filter { (it.classmeetingId ?: 0) > 0 }.groupBy { it.classmeetingId!! }
        val resultMap = linkedMapOf<Int, LessonItem>()

        lessons.forEach { lesson ->
            val evs = eventsByCm[lesson.classmeetingId].orEmpty()
            if (evs.isEmpty()) {
                resultMap[lesson.classmeetingId] = lesson
            } else {
                val extraHws = evs.filter { it.type == DiaryEventType.HOMEWORK && it.text.isNotBlank() }.map { ev ->
                    ru.dotmark.app.data.api.HomeworkInfo(
                        id = ev.assignmentId ?: ev.key.hashCode(),
                        text = ev.text,
                        type = ev.title,
                        dueDate = ev.date,
                        attachments = ev.attachments
                    )
                }.filter { hw -> lesson.homeworks.none { it.id == hw.id || it.text == hw.text } }

                val extraMarks = evs.filter { it.type == DiaryEventType.GRADE && !it.markValue.isNullOrBlank() }.map { ev ->
                    MarkInfo(
                        value = ev.markValue!!,
                        numericValue = ev.markValue.toIntOrNull(),
                        weight = ev.markWeight,
                        comment = ev.comment,
                        assignmentName = ev.text,
                        assignmentType = ev.title
                    )
                }.filter { m -> lesson.marks.none { it.value == m.value && it.assignmentName == m.assignmentName } }

                resultMap[lesson.classmeetingId] = lesson.copy(
                    homeworks = lesson.homeworks + extraHws,
                    marks = lesson.marks + extraMarks
                )
            }
        }

        // Synthesize regular lessons that appeared in assignments/for-current-term if /classmeetings missed them
        eventsByCm.forEach { (cmId, evs) ->
            if (cmId in resultMap) return@forEach
            val first = evs.first()
            val hws = evs.filter { it.type == DiaryEventType.HOMEWORK && it.text.isNotBlank() }.map { ev ->
                ru.dotmark.app.data.api.HomeworkInfo(
                    id = ev.assignmentId ?: ev.key.hashCode(),
                    text = ev.text,
                    type = ev.title,
                    dueDate = ev.date,
                    attachments = ev.attachments
                )
            }
            val marks = evs.filter { it.type == DiaryEventType.GRADE && !it.markValue.isNullOrBlank() }.map { ev ->
                MarkInfo(
                    value = ev.markValue!!,
                    numericValue = ev.markValue.toIntOrNull(),
                    weight = ev.markWeight,
                    comment = ev.comment,
                    assignmentName = ev.text,
                    assignmentType = ev.title
                )
            }
            resultMap[cmId] = LessonItem(
                classmeetingId = cmId,
                number = 0,
                date = first.date.take(10),
                subjectName = first.subjectName,
                marks = marks,
                homeworks = hws
            )
        }

        return resultMap.values.sortedWith(
            compareBy({ it.date }, { if (it.number > 0) it.number else 99 }, { it.startTime }, { it.subjectName })
        )
    }

    suspend fun getLessonDetail(classmeetingId: Int, fallback: LessonItem): LessonItem =
        withContext(Dispatchers.IO) {
            if (isDemo || classmeetingId <= 0) return@withContext fallback
            val sid = tokenStorage.current.selectedStudentId
            if (sid <= 0) return@withContext fallback
            val fetched = api.getClassmeetingById(sid, classmeetingId) ?: return@withContext fallback
            fetched.copy(
                subjectName = fetched.subjectName.ifBlank { fallback.subjectName },
                date = fetched.date.ifBlank { fallback.date },
                number = if (fetched.number > 0) fetched.number else fallback.number,
                startTime = fetched.startTime.ifBlank { fallback.startTime },
                endTime = fetched.endTime.ifBlank { fallback.endTime },
                room = fetched.room.ifBlank { fallback.room },
                teacherName = fetched.teacherName.ifBlank { fallback.teacherName },
                topic = fetched.topic.ifBlank { fallback.topic },
                marks = fetched.marks.ifEmpty { fallback.marks },
                homeworks = fetched.homeworks.ifEmpty { fallback.homeworks },
                attachments = (fetched.attachments + fallback.attachments).distinctBy { it.id }
            )
        }

    suspend fun getTerms(): List<TermInfo> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.terms
        val cur = tokenStorage.current
        val cacheKey = "terms_${cur.selectedStudentId}"
        try {
            val items = api.getTerms(cur.selectedStudentId, cur.selectedSchoolYearId)
            cacheDao.put(CachedPayloadEntity(cacheKey, json.encodeToString(items)))
            items
        } catch (_: Exception) {
            cacheDao.get(cacheKey)?.let {
                runCatching { json.decodeFromString<List<TermInfo>>(it.jsonData) }.getOrNull()
            }.orEmpty()
        }
    }

    suspend fun getSubjects(): List<SubjectInfo> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.subjects
        val cur = tokenStorage.current
        val cacheKey = "subjects_${cur.selectedStudentId}"
        try {
            val items = api.getSubjects(cur.selectedStudentId, cur.selectedSchoolYearId)
            cacheDao.put(CachedPayloadEntity(cacheKey, json.encodeToString(items)))
            items
        } catch (_: Exception) {
            cacheDao.get(cacheKey)?.let {
                runCatching { json.decodeFromString<List<SubjectInfo>>(it.jsonData) }.getOrNull()
            }.orEmpty()
        }
    }

    suspend fun getTotals(
        terms: List<TermInfo> = emptyList(),
        prefetchedSubjects: List<SubjectInfo>? = null,
        prefetchedEvents: List<DiaryEvent>? = null
    ): DataResult<List<SubjectTotal>> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DataResult(DemoDataProvider.totals)
        val cur = tokenStorage.current
        val cacheKey = "totals_${cur.selectedStudentId}"
        try {
            val activeTerms = terms.ifEmpty { getTerms() }
            val subjects = prefetchedSubjects ?: getSubjects()
            val subjectsMap = subjects.associate { it.id to it.name }
            val items = api.getTotals(cur.selectedStudentId, cur.selectedSchoolYearId, subjectsMap)
            val eventsFallback = if (items.any { it.marks.isEmpty() }) {
                prefetchedEvents ?: getEvents(preferCacheMs = 120_000L).data
            } else emptyList()

            val merged = TermMarksHelper.mergeMarksStrictlyByTerm(items, activeTerms, eventsFallback)
            cacheDao.put(CachedPayloadEntity(cacheKey, json.encodeToString(merged)))
            DataResult(merged)
        } catch (e: Exception) {
            val cached = cacheDao.get(cacheKey)?.let {
                runCatching { json.decodeFromString<List<SubjectTotal>>(it.jsonData) }.getOrNull()
            }
            DataResult(cached.orEmpty(), fromCache = cached != null, errorMessage = e.message)
        }
    }

    /**
     * Fetches marks for a specific past non-current term via classmeetings date range
     * and caches them separately so quarters never mix!
     */
    suspend fun getMarksForPastTerm(term: TermInfo): Map<String, List<MarkInfo>> =
        withContext(Dispatchers.IO) {
            if (isDemo || term.isCurrent) return@withContext emptyMap()
            if (term.startDate.length < 10 || term.endDate.length < 10) return@withContext emptyMap()
            val start = runCatching { LocalDate.parse(term.startDate.take(10)) }.getOrNull() ?: return@withContext emptyMap()
            val end = runCatching { LocalDate.parse(term.endDate.take(10)) }.getOrNull() ?: return@withContext emptyMap()
            if (start.isAfter(LocalDate.now())) return@withContext emptyMap()

            val sid = tokenStorage.current.selectedStudentId
            val cacheKey = "term_marks_${sid}_${term.id}"
            cacheDao.get(cacheKey)?.let { row ->
                val cached = runCatching { json.decodeFromString<Map<String, List<MarkInfo>>>(row.jsonData) }.getOrNull()
                if (!cached.isNullOrEmpty()) return@withContext cached
            }

            return@withContext runCatching {
                val lessons = api.getClassmeetings(sid, start, end)
                val grouped = mutableMapOf<String, MutableList<MarkInfo>>()
                lessons.forEach { l ->
                    if (l.marks.isNotEmpty()) {
                        grouped.getOrPut(l.subjectName.trim().lowercase()) { mutableListOf() }.addAll(l.marks)
                    }
                }
                cacheDao.put(CachedPayloadEntity(cacheKey, json.encodeToString(grouped)))
                grouped
            }.getOrDefault(emptyMap())
        }

    suspend fun getClassAverage(subjectId: Int, termId: Int): Double? = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.totals.find { it.subjectId == subjectId }?.classAverage
        api.getSubjectPerformanceClassAvg(tokenStorage.current.selectedStudentId, subjectId, termId)
    }

    suspend fun getMessages(boxType: String): DataResult<List<MailMessage>> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DataResult(DemoDataProvider.mailMessages.filter { it.boxType.equals(boxType, true) })
        val uid = tokenStorage.current.selectedUserId
        val cacheKey = "mail_${uid}_$boxType"
        try {
            val items = api.getMessages(uid, boxType)
            cacheDao.put(CachedPayloadEntity(cacheKey, json.encodeToString(items)))
            DataResult(items)
        } catch (e: Exception) {
            val cached = cacheDao.get(cacheKey)?.let {
                runCatching { json.decodeFromString<List<MailMessage>>(it.jsonData) }.getOrNull()
            }
            DataResult(cached.orEmpty(), fromCache = cached != null, errorMessage = e.message)
        }
    }

    suspend fun getUnreadCount(): Int = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.mailMessages.count { it.boxType == "Inbox" && !it.isRead }
        val uid = tokenStorage.current.selectedUserId
        if (uid <= 0) return@withContext 0
        api.getUnreadMessagesCount(uid)
    }

    suspend fun openMessage(message: MailMessage): MailMessage = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext message.copy(isRead = true)
        val uid = tokenStorage.current.selectedUserId
        val detail = if (uid > 0) api.getMessageDetail(uid, message.id, message.boxType) else null
        if (detail == null) {
            runCatching { api.markMessageRead(uid, message.id) }
            return@withContext message.copy(isRead = true)
        }
        message.copy(
            subject = detail.subject.takeIf { it.isNotBlank() && it != "(Без темы)" } ?: message.subject,
            body = detail.body.ifBlank { message.body },
            authorName = detail.authorName.takeIf { it.isNotBlank() && it != "Отправитель" } ?: message.authorName,
            authorId = if (detail.authorId > 0) detail.authorId else message.authorId,
            date = detail.date.ifBlank { message.date },
            isRead = true,
            attachments = (detail.attachments + message.attachments).distinctBy { it.id }
        )
    }

    suspend fun markRead(messageId: Int) = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext
        runCatching { api.markMessageRead(tokenStorage.current.selectedUserId, messageId) }
    }

    suspend fun moveToDeleted(messageId: Int) = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext
        api.moveMessagesToDeleted(tokenStorage.current.selectedUserId, listOf(messageId))
    }

    suspend fun restoreMessage(messageId: Int) = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext
        api.restoreMessages(tokenStorage.current.selectedUserId, listOf(messageId))
    }

    suspend fun sendMessage(recipientId: Int, subject: String, body: String) = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext
        api.sendMessage(tokenStorage.current.selectedUserId, recipientId, subject, body)
    }

    suspend fun getRecipients(): List<MailRecipient> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DemoDataProvider.recipients
        api.getAddressBookRecipients(tokenStorage.current.selectedUserId)
    }

    suspend fun getAnnouncements(): DataResult<List<AnnouncementItem>> = withContext(Dispatchers.IO) {
        if (isDemo) return@withContext DataResult(DemoDataProvider.announcements)
        val sid = tokenStorage.current.selectedStudentId
        val cacheKey = "announcements_$sid"
        try {
            val items = api.getAnnouncements(sid)
            cacheDao.put(CachedPayloadEntity(cacheKey, json.encodeToString(items)))
            DataResult(items)
        } catch (e: Exception) {
            val cached = cacheDao.get(cacheKey)?.let {
                runCatching { json.decodeFromString<List<AnnouncementItem>>(it.jsonData) }.getOrNull()
            }
            DataResult(cached.orEmpty(), fromCache = cached != null, errorMessage = e.message)
        }
    }

    suspend fun downloadAttachment(attachment: AttachmentInfo, destDir: File): File =
        withContext(Dispatchers.IO) {
            if (isDemo) {
                if (!destDir.exists()) destDir.mkdirs()
                val file = File(destDir, "${attachment.id}_${attachment.name}")
                file.writeText("Демо-файл вложения: ${attachment.name}")
                return@withContext file
            }
            api.downloadAttachment(attachment, destDir)
        }

    suspend fun clearCaches() = withContext(Dispatchers.IO) {
        cacheDao.clearAll()
        seenEventDao.clearAll()
    }
}
