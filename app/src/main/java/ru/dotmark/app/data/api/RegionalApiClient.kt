package ru.dotmark.app.data.api

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import ru.dotmark.app.data.auth.TokenStorage
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class RegionalApiClient(
    private val httpClient: OkHttpClient,
    private val tokenStorage: TokenStorage
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val dateFmt = DateTimeFormatter.ISO_LOCAL_DATE

    private fun baseUrl(): String {
        val url = tokenStorage.current.selectedServerUrl.trimEnd('/')
        if (url.isBlank()) throw IOException("Сервер региона не выбран")
        return url
    }

    private suspend fun getString(path: String, params: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val urlBuilder = "${baseUrl()}/${path.trimStart('/')}".toHttpUrl().newBuilder()
            params.forEach { (k, v) ->
                if (v.isNotBlank()) urlBuilder.addQueryParameter(k, v)
            }
            val request = Request.Builder().url(urlBuilder.build()).get().build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Log.e("DotMarkApi", "GET $path -> HTTP ${response.code} len=${body.length} err=${body.take(120)}")
                    throw HttpException(response.code, body.ifBlank { "HTTP ${response.code}" })
                }
                val shape = FlexibleParsers.describeShape(body)
                Log.d("DotMarkApi", "GET $path -> ${response.code} len=${body.length} shape=$shape")
                body
            }
        }

    private suspend fun postJson(path: String, bodyJson: String, params: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val urlBuilder = "${baseUrl()}/${path.trimStart('/')}".toHttpUrl().newBuilder()
            params.forEach { (k, v) ->
                if (v.isNotBlank()) urlBuilder.addQueryParameter(k, v)
            }
            val request = Request.Builder()
                .url(urlBuilder.build())
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Log.e("DotMarkApi", "GET $path -> HTTP ${response.code} len=${body.length} err=${body.take(120)}")
                    throw HttpException(response.code, body.ifBlank { "HTTP ${response.code}" })
                }
                val shape = FlexibleParsers.describeShape(body)
                Log.d("DotMarkApi", "GET $path -> ${response.code} len=${body.length} shape=$shape")
                body
            }
        }

    suspend fun getUsers(): UserContext {
        val raw = getString("users", mapOf("v" to "2"))
        return FlexibleParsers.parseUsers(raw)
    }

    suspend fun getSchoolYearId(studentId: Int): Int {
        return runCatching {
            val raw = getString("education", mapOf("studentId" to studentId.toString()))
            FlexibleParsers.parseEducationsSchoolYearId(raw)
        }.getOrDefault(0)
    }

    suspend fun getTerms(studentId: Int, schoolYearId: Int): List<TermInfo> {
        val params = buildMap {
            put("studentId", studentId.toString())
            if (schoolYearId > 0) put("schoolYearId", schoolYearId.toString())
        }
        return FlexibleParsers.parseTerms(getString("terms", params))
    }

    suspend fun getSubjects(studentId: Int, schoolYearId: Int): List<SubjectInfo> {
        val params = buildMap {
            put("studentId", studentId.toString())
            if (schoolYearId > 0) put("schoolYearId", schoolYearId.toString())
        }
        return FlexibleParsers.parseSubjects(getString("subjects", params))
    }

    suspend fun getClassmeetings(
        studentId: Int,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<LessonItem> = coroutineScope {
        val baseParams = mapOf(
            "studentIds" to studentId.toString(),
            "startDate" to startDate.format(dateFmt),
            "endDate" to endDate.format(dateFmt)
        )
        // On IR-Tech regional servers (e.g. Mordovia), extraActivity=true returns ONLY extra activities (РОВ),
        // while extraActivity=false returns regular lessons. Fetch both in parallel and merge!
        val regularDef = async {
            runCatching { getString("classmeetings", baseParams + ("extraActivity" to "false")) }
                .getOrNull()
                ?.let { FlexibleParsers.parseClassmeetingsDetailed(it) }
        }
        val extraDef = async {
            runCatching { getString("classmeetings", baseParams + ("extraActivity" to "true")) }
                .getOrNull()
                ?.let { FlexibleParsers.parseClassmeetingsDetailed(it) }
        }
        val regularParsed = regularDef.await()
        val extraParsed = extraDef.await()

        val plainParsed = if (regularParsed == null || regularParsed.lessons.isEmpty()) {
            runCatching { getString("classmeetings", baseParams) }
                .getOrNull()
                ?.let { FlexibleParsers.parseClassmeetingsDetailed(it) }
        } else null

        val mergedMap = linkedMapOf<Int, LessonItem>()
        val mergedRefs = mutableMapOf<Int, List<Int>>()
        listOfNotNull(regularParsed, plainParsed, extraParsed).forEach { p ->
            p.lessons.forEach { l -> mergedMap.putIfAbsent(l.classmeetingId, l) }
            p.assignmentIdsByLesson.forEach { (cmId, ids) ->
                mergedRefs[cmId] = (mergedRefs[cmId].orEmpty() + ids).distinct()
            }
        }
        val lessons = mergedMap.values.sortedWith(compareBy({ it.date }, { it.number }, { it.startTime }))
        val missingIds = lessons.flatMap { lesson ->
            val refs = mergedRefs[lesson.classmeetingId].orEmpty()
            val existing = lesson.homeworks.map { it.id }.toSet()
            refs.filter { it !in existing }
        }.distinct()

        if (missingIds.isEmpty()) return@coroutineScope lessons

        val fetched = mutableMapOf<Int, HomeworkInfo>()
        missingIds.chunked(40).forEach { chunk ->
            fetched.putAll(getAssignments(studentId, chunk))
        }
        lessons.map { lesson ->
            val refs = mergedRefs[lesson.classmeetingId].orEmpty()
            if (refs.isEmpty()) return@map lesson
            val extraHw = refs.mapNotNull { fetched[it] }.filter { hw ->
                lesson.homeworks.none { it.id == hw.id }
            }
            val mergedHw = lesson.homeworks + extraHw
            val mergedMarks = lesson.marks.ifEmpty { mergedHw.flatMap { it.marks } }
            lesson.copy(homeworks = mergedHw, marks = mergedMarks)
        }
    }

    suspend fun getClassmeetingById(studentId: Int, classmeetingId: Int): LessonItem? {
        return runCatching {
            val raw = getString("classmeetings/$classmeetingId", mapOf("studentId" to studentId.toString()))
            val wrapped = if (raw.trimStart().startsWith("{")) "[$raw]" else raw
            val parsed = FlexibleParsers.parseClassmeetingsDetailed(wrapped)
            val lesson = parsed.lessons.firstOrNull() ?: return@runCatching null
            val refIds = parsed.assignmentIdsByLesson[lesson.classmeetingId].orEmpty()
            val missingIds = refIds.filter { id -> lesson.homeworks.none { it.id == id } }
            val extraHws = if (missingIds.isNotEmpty()) {
                getAssignments(studentId, missingIds).values.toList()
            } else emptyList()
            val allHws = (lesson.homeworks + extraHws).distinctBy { it.id }
            val attMap = if (allHws.isNotEmpty()) getAttachments(allHws.map { it.id }) else emptyMap()
            val enrichedHws = allHws.map { hw ->
                val extraAtts = attMap[hw.id].orEmpty()
                if (extraAtts.isNotEmpty()) hw.copy(attachments = (hw.attachments + extraAtts).distinctBy { it.id }) else hw
            }
            val mergedMarks = lesson.marks.ifEmpty { enrichedHws.flatMap { it.marks } }
            lesson.copy(homeworks = enrichedHws, marks = mergedMarks)
        }.getOrNull()
    }

    suspend fun getAttachments(assignmentIds: List<Int>): Map<Int, List<AttachmentInfo>> =
        withContext(Dispatchers.IO) {
            if (assignmentIds.isEmpty()) return@withContext emptyMap()
            runCatching {
                val urlBuilder = "${baseUrl()}/attachments".toHttpUrl().newBuilder()
                assignmentIds.forEach { urlBuilder.addQueryParameter("assignmentId", it.toString()) }
                val request = Request.Builder().url(urlBuilder.build()).get().build()
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) return@withContext emptyMap()
                    FlexibleParsers.parseAttachmentsByAssignment(body)
                }
            }.getOrDefault(emptyMap())
        }

    suspend fun getAssignments(studentId: Int, assignmentIds: List<Int>): Map<Int, HomeworkInfo> =
        withContext(Dispatchers.IO) {
            if (assignmentIds.isEmpty()) return@withContext emptyMap()
            val urlBuilder = "${baseUrl()}/assignments".toHttpUrl().newBuilder()
                .addQueryParameter("studentId", studentId.toString())
            assignmentIds.forEach { urlBuilder.addQueryParameter("assignmentId", it.toString()) }
            val request = Request.Builder().url(urlBuilder.build()).get().build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) return@withContext emptyMap()
                FlexibleParsers.parseAssignments(body)
            }
        }

    suspend fun getPeriodEventsOrFallback(
        studentId: Int,
        limit: Int = 50,
        offset: Int = 0
    ): List<DiaryEvent> {
        // /period-events on IR-Tech regional servers requires SubjectGroupId per-subject,
        // whereas /assignments/for-current-term returns all homework + grades in one fast call.
        val hwEvents = runCatching {
            val raw = getString(
                "assignments/for-current-term",
                mapOf(
                    "studentId" to studentId.toString(),
                    "onlyHomeWorks" to "false",
                    "withoutMarks" to "false",
                    "withExpiredClassAssign" to "true"
                )
            )
            FlexibleParsers.parseAssignmentsAsEvents(raw)
        }.getOrDefault(emptyList())

        if (hwEvents.isNotEmpty()) {
            return hwEvents.sortedByDescending { it.date }
        }

        val usePeriodEvents = tokenStorage.current.modulePeriodEvents
        if (usePeriodEvents) {
            try {
                val raw = getString(
                    "period-events",
                    mapOf(
                        "studentId" to studentId.toString(),
                        "limit" to limit.toString(),
                        "offset" to offset.toString(),
                        "descending" to "true"
                    )
                )
                val events = FlexibleParsers.parsePeriodEvents(raw)
                if (events.isNotEmpty()) return events
            } catch (e: HttpException) {
                if (e.code != 404 && e.code != 501 && e.code != 400) throw e
            }
        }

        val recentEvents = if (hwEvents.isEmpty()) {
            val today = LocalDate.now()
            val lessons = runCatching {
                getClassmeetings(studentId, today.minusDays(14), today.plusDays(7))
            }.getOrDefault(emptyList())
            lessons.flatMap { lesson ->
                val markEvents = lesson.marks.mapIndexed { idx, m ->
                    DiaryEvent(
                        key = "grade_cm_${lesson.classmeetingId}_$idx",
                        type = DiaryEventType.GRADE,
                        subjectName = lesson.subjectName,
                        title = m.assignmentType.ifBlank { "Оценка" },
                        text = m.assignmentName.ifBlank { lesson.topic },
                        date = lesson.date,
                        markValue = m.value,
                        markWeight = m.weight,
                        comment = m.comment,
                        classmeetingId = lesson.classmeetingId
                    )
                }
                val hws = lesson.homeworks.filter { it.text.isNotBlank() }.map { hw ->
                    DiaryEvent(
                        key = "hw_cm_${hw.id}",
                        type = DiaryEventType.HOMEWORK,
                        subjectName = lesson.subjectName,
                        title = hw.type.ifBlank { "Домашнее задание" },
                        text = hw.text,
                        date = hw.dueDate.ifBlank { lesson.date },
                        assignmentId = hw.id,
                        classmeetingId = lesson.classmeetingId,
                        attachments = hw.attachments
                    )
                }
                markEvents + hws
            }
        } else emptyList()

        return (hwEvents + recentEvents).sortedByDescending { it.date }
    }

    suspend fun getTotals(
        studentId: Int,
        schoolYearId: Int,
        subjectNamesById: Map<Int, String> = emptyMap()
    ): List<SubjectTotal> {
        val params = buildMap {
            put("studentId", studentId.toString())
            if (schoolYearId > 0) put("schoolYearId", schoolYearId.toString())
        }
        val raw = getString("totals", params)
        return FlexibleParsers.parseTotals(raw, subjectNamesById)
    }

    suspend fun getSubjectPerformanceClassAvg(
        studentId: Int,
        subjectId: Int,
        termId: Int
    ): Double? {
        return runCatching {
            val params = buildMap {
                put("studentId", studentId.toString())
                put("subjectId", subjectId.toString())
                if (termId > 0) put("termId", termId.toString())
            }
            FlexibleParsers.parseSubjectPerformanceClassAvg(getString("analytics/subject-performance", params))
        }.getOrNull()
    }

    suspend fun getAnnouncements(studentId: Int): List<AnnouncementItem> {
        val useV2 = tokenStorage.current.moduleEvents
        if (useV2) {
            runCatching {
                val raw = getString(
                    "v2/events",
                    mapOf("studentId" to studentId.toString(), "page" to "1", "pageSize" to "30")
                )
                return FlexibleParsers.parseAnnouncements(raw)
            }
        }
        val raw = getString("announcements", mapOf("studentId" to studentId.toString()))
        return FlexibleParsers.parseAnnouncements(raw)
    }

    suspend fun getMessages(userId: Int, boxType: String, page: Int = 1, pageSize: Int = 30): List<MailMessage> {
        val raw = getString(
            "mail/messages",
            mapOf(
                "userId" to userId.toString(),
                "boxType" to boxType,
                "page" to page.toString(),
                "pageSize" to pageSize.toString(),
                "expand" to "true",
                "orderField" to "Sent",
                "orderAscending" to "false"
            )
        )
        return FlexibleParsers.parseMessages(raw, boxType)
    }

    suspend fun getMessageDetail(userId: Int, messageId: Int, boxType: String = "Inbox"): MailMessage? {
        val readRaw = runCatching {
            postJson("mail/messages/$messageId/read", "{}", mapOf("userId" to userId.toString()))
        }.getOrNull()
        if (!readRaw.isNullOrBlank()) {
            FlexibleParsers.parseSingleMessage(readRaw, boxType)?.let { return it }
        }
        val editRaw = runCatching {
            getString("mail/messages/$messageId/edit", mapOf("userId" to userId.toString(), "action" to "view"))
        }.getOrNull()
        if (!editRaw.isNullOrBlank()) {
            FlexibleParsers.parseSingleMessage(editRaw, boxType)?.let { return it }
        }
        val directRaw = runCatching {
            getString("mail/messages/$messageId", mapOf("userId" to userId.toString()))
        }.getOrNull()
        return directRaw?.let { FlexibleParsers.parseSingleMessage(it, boxType) }
    }

    suspend fun getUnreadMessagesCount(userId: Int): Int {
        return runCatching {
            val raw = getString("mail/messages/unread-count", mapOf("userId" to userId.toString()))
            FlexibleParsers.parseUnreadCount(raw)
        }.getOrDefault(0)
    }

    suspend fun markMessageRead(userId: Int, messageId: Int) {
        postJson("mail/messages/$messageId/read", "{}", mapOf("userId" to userId.toString()))
    }

    suspend fun moveMessagesToDeleted(userId: Int, messageIds: List<Int>) {
        val body = buildJsonObject {
            put("messageIds", JsonArray(messageIds.map { JsonPrimitive(it) }))
        }
        postJson("mail/messages/moving", FlexibleParsers.json.encodeToString(body), mapOf("userId" to userId.toString()))
    }

    suspend fun deleteMessages(userId: Int, messageIds: List<Int>) {
        val body = buildJsonObject {
            put("messageIds", JsonArray(messageIds.map { JsonPrimitive(it) }))
        }
        postJson("mail/messages/delete", FlexibleParsers.json.encodeToString(body), mapOf("userId" to userId.toString()))
    }

    suspend fun restoreMessages(userId: Int, messageIds: List<Int>) {
        val body = buildJsonObject {
            put("messageIds", JsonArray(messageIds.map { JsonPrimitive(it) }))
        }
        postJson("mail/messages/restore", FlexibleParsers.json.encodeToString(body), mapOf("userId" to userId.toString()))
    }

    suspend fun sendMessage(authorId: Int, recipientId: Int, subject: String, bodyText: String) {
        val body = buildJsonObject {
            put("authorId", authorId)
            put("subject", subject)
            put("body", bodyText)
            put("draft", false)
            put("to", JsonArray(listOf(JsonPrimitive(recipientId))))
        }
        postJson("mail/messages", FlexibleParsers.json.encodeToString(body))
    }

    suspend fun getAddressBookRecipients(userId: Int): List<MailRecipient> {
        val orgs = runCatching {
            FlexibleParsers.parseOrgIds(getString("address-book-organizations", mapOf("userId" to userId.toString())))
        }.getOrDefault(emptyList())
        if (orgs.isEmpty()) {
            return runCatching {
                FlexibleParsers.parseRecipients(getString("address-book", mapOf("userId" to userId.toString())))
            }.getOrDefault(emptyList())
        }
        return orgs.take(5).flatMap { (orgId, orgName) ->
            runCatching {
                val raw = getString(
                    "address-book",
                    mapOf("userId" to userId.toString(), "orgId" to orgId.toString())
                )
                FlexibleParsers.parseRecipients(raw, orgName)
            }.getOrDefault(emptyList())
        }
    }

    suspend fun downloadAttachment(attachment: AttachmentInfo, destDir: File): File =
        withContext(Dispatchers.IO) {
            if (!destDir.exists()) destDir.mkdirs()
            val safeName = attachment.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val destFile = File(destDir, "${attachment.id}_$safeName")
            val url = when {
                attachment.url.startsWith("http", ignoreCase = true) -> attachment.url
                attachment.eventId != null -> "${baseUrl()}/v2/events/${attachment.eventId}/files/${attachment.id}"
                else -> "${baseUrl()}/attachments/${attachment.id}"
            }
            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Не удалось скачать файл: HTTP ${response.code}")
                }
                val bytes = response.body?.bytes() ?: throw IOException("Пустой ответ сервера")
                destFile.writeBytes(bytes)
            }
            destFile
        }
}

class HttpException(val code: Int, override val message: String) : IOException(message)
