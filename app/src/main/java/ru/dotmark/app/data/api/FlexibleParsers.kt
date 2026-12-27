package ru.dotmark.app.data.api

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

data class ParsedClassmeetings(
    val lessons: List<LessonItem>,
    val assignmentIdsByLesson: Map<Int, List<Int>>
)

object FlexibleParsers {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun decodeSpecialMark(raw: String?): Pair<String, Boolean> {
        val clean = raw?.trim().orEmpty()
        val upper = clean.uppercase()
        if (upper.startsWith("POINT")) return "" to false
        return when (upper) {
            "EXEMPT" -> "Осв" to true
            "PASS" -> "Зач" to true
            "FAIL" -> "Незач" to true
            "NOTASSESSED" -> "н/а" to true
            "NOTEXAMINED" -> "н/о" to true
            "NOTACCEPTED" -> "н/п" to true
            else -> {
                val asDouble = clean.replace(',', '.').toDoubleOrNull()
                if (asDouble != null && asDouble % 1.0 == 0.0 && asDouble in 1.0..100.0) {
                    asDouble.toInt().toString() to false
                } else {
                    clean to false
                }
            }
        }
    }

    fun parseUsers(rawJson: String): UserContext {
        val root = parseSafe(rawJson) ?: return UserContext()
        val entries: List<JsonObject> = when (root) {
            is JsonArray -> root.mapNotNull { it as? JsonObject }
            is JsonObject -> {
                val nested = root.arr("items", "data", "users", "accounts", "students", "children")
                if (nested.isNotEmpty()) nested.mapNotNull { it as? JsonObject } else listOf(root)
            }
            else -> emptyList()
        }
        if (entries.isEmpty()) return UserContext()

        val first = entries.first()
        val rootUserId = (root as? JsonObject)?.int("userId", "id") ?: first.int("userId", "id") ?: 0
        val rootUserName = (root as? JsonObject)?.let {
            buildFullName(it).ifBlank { it.str("userName", "nickName", "name") }
        }.orEmpty().ifBlank { buildFullName(first).ifBlank { first.str("userName", "nickName", "name") } }

        val students = mutableListOf<StudentProfile>()
        entries.forEach { entry ->
            val entryUserId = entry.int("userId", "id") ?: rootUserId
            val children = entry.arr("children", "students")
            if (children.isNotEmpty()) {
                children.forEach { childEl ->
                    val s = childEl as? JsonObject ?: return@forEach
                    val sid = s.int("studentId", "id") ?: return@forEach
                    val name = buildFullName(s).ifBlank { s.str("name", "nickName", "fullName") }.ifBlank { "Ученик #$sid" }
                    val orgName = extractOrgName(s).ifBlank { extractOrgName(entry) }
                    students.add(
                        StudentProfile(
                            id = sid,
                            name = name,
                            userId = s.int("userId") ?: entryUserId,
                            schoolYearId = s.int("schoolYearId", "currentSchoolYearId") ?: 0,
                            schoolName = orgName.ifBlank { s.str("schoolName", "organizationName", "school") },
                            className = s.str("className", "grade", "groupName")
                        )
                    )
                }
            } else {
                val sid = entry.int("studentId", "id") ?: return@forEach
                val name = buildFullName(entry).ifBlank { entry.str("name", "nickName", "fullName") }.ifBlank { "Ученик #$sid" }
                val orgName = extractOrgName(entry)
                students.add(
                    StudentProfile(
                        id = sid,
                        name = name,
                        userId = entryUserId,
                        schoolYearId = entry.int("schoolYearId", "currentSchoolYearId") ?: 0,
                        schoolName = orgName.ifBlank { entry.str("schoolName", "organizationName", "school") },
                        className = entry.str("className", "grade", "groupName")
                    )
                )
            }
        }

        val uniqueStudents = students.distinctBy { it.id }
        return UserContext(
            userId = if (rootUserId > 0) rootUserId else (uniqueStudents.firstOrNull()?.userId ?: 0),
            userName = rootUserName.ifBlank { uniqueStudents.firstOrNull()?.name.orEmpty() },
            students = uniqueStudents
        )
    }

    private fun extractOrgName(obj: JsonObject): String {
        val orgs = obj.arr("organizations")
        val firstOrg = orgs.firstOrNull() as? JsonObject ?: return ""
        return firstOrg.str("name", "organizationName")
            .ifBlank { (firstOrg["organization"] as? JsonObject)?.str("name", "shortName").orEmpty() }
    }

    fun parseEducationsSchoolYearId(rawJson: String): Int {
        val root = parseSafe(rawJson) ?: return 0
        val list = extractArray(root).mapNotNull { it as? JsonObject }
        if (list.isEmpty()) return 0

        val current = list.firstOrNull { o ->
            o.bool("isCurrent", "current", "isActive") == true ||
                (o["schoolyear"] as? JsonObject)?.bool("isCurrent", "current", "isActive") == true ||
                (o["schoolYear"] as? JsonObject)?.bool("isCurrent", "current", "isActive") == true
        } ?: list.maxByOrNull { o ->
            extractYearId(o)
        } ?: list.first()

        return extractYearId(current)
    }

    private fun extractYearId(obj: JsonObject): Int {
        return (obj["schoolyear"] as? JsonObject)?.int("id")
            ?: (obj["schoolYear"] as? JsonObject)?.int("id")
            ?: obj.int("schoolYearId", "schoolyearId", "yearId")
            ?: obj.int("id")
            ?: 0
    }

    fun parseTerms(rawJson: String): List<TermInfo> {
        val root = parseSafe(rawJson) ?: return emptyList()
        return extractArray(root).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = o.int("id", "termId") ?: return@mapNotNull null
            val name = o.str("name", "title", "termName", "periodName").ifBlank { "Период $id" }
            TermInfo(
                id = id,
                name = name,
                isCurrent = o.bool("isCurrent", "current", "isActive") == true,
                startDate = o.str("startDate", "beginDate", "dateFrom").take(10),
                endDate = o.str("endDate", "finishDate", "dateTo").take(10)
            )
        }
    }

    fun parseSubjects(rawJson: String): List<SubjectInfo> {
        val root = parseSafe(rawJson) ?: return emptyList()
        return extractArray(root).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val name = o.str("name", "subjectName", "title")
            if (name.isBlank()) return@mapNotNull null
            val id = o.int("id", "subjectId", "subjectGroupId") ?: name.hashCode()
            SubjectInfo(
                id = id,
                name = name,
                shortName = o.str("shortName", "abbr")
            )
        }.distinctBy { it.name.lowercase() }.sortedBy { it.name }
    }

    fun parseClassmeetings(rawJson: String): List<LessonItem> =
        parseClassmeetingsDetailed(rawJson).lessons

    fun parseClassmeetingsDetailed(rawJson: String): ParsedClassmeetings {
        val root = parseSafe(rawJson) ?: return ParsedClassmeetings(emptyList(), emptyMap())
        val rawItems = extractArray(root).mapNotNull { it as? JsonObject }

        // Support BOTH day-grouped format [{ day, classmeetings: [...] }] and flat list
        val lessonEntries = mutableListOf<Pair<String, JsonObject>>()
        for (item in rawItems) {
            val nested = item.arr("classmeetings")
            if (nested.isNotEmpty()) {
                val dayStr = item.str("day", "date").take(10)
                nested.mapNotNull { it as? JsonObject }.forEach { cm ->
                    lessonEntries.add(dayStr to cm)
                }
            } else {
                lessonEntries.add(item.str("date", "classMeetingDate", "day").take(10) to item)
            }
        }

        val assignmentIdsByLesson = mutableMapOf<Int, List<Int>>()
        val lessons = lessonEntries.mapNotNull { (fallbackDay, o) ->
            val cmId = o.int("id", "classmeetingId", "classMeetingId") ?: return@mapNotNull null
            val subjObj = o["subject"] as? JsonObject
            val subjectName = o.str("subjectName", "lessonName")
                .ifBlank { subjObj?.str("name", "title").orEmpty() }
                .ifBlank { o.str("name", "title") }
                .ifBlank { "Урок" }
            val subjectId = o.int("subjectId", "subjectGroupId") ?: subjObj?.int("id") ?: 0
            val teacherObj = o["teacher"] as? JsonObject
            val teacherName = o.str("teacherName", "teacherFio")
                .ifBlank { teacherObj?.let { buildFullName(it) }.orEmpty() }
            val room = o.str("room", "cabinet", "roomName")
                .ifBlank { (o["room"] as? JsonObject)?.str("name", "number").orEmpty() }
            val date = o.str("date", "classMeetingDate", "day").take(10).ifBlank { fallbackDay }
            val startTime = o.str("startTime", "beginTime", "start").let { extractTime(it) }
            val endTime = o.str("endTime", "finishTime", "end").let { extractTime(it) }
            val number = o.int("number", "order", "orderInDay", "lessonNumber") ?: 0

            val marks = parseMarksArray(o.arr("marks", "grades", "results"))
            val assignments = o.arr("assignments", "homeworks").mapNotNull { parseHomework(it) }
            val attachments = parseAttachments(o.arr("attachments", "files"))

            val refIds = buildList {
                o.int("assignmentId")?.let { add(it) }
                o.arr("assignmentIds").forEach { el ->
                    when (el) {
                        is JsonPrimitive -> (el.intOrNull ?: el.contentOrNull?.toIntOrNull())?.let { add(it) }
                        else -> Unit
                    }
                }
                o.arr("assignments").forEach { el ->
                    when (el) {
                        is JsonPrimitive -> el.intOrNull?.let { add(it) }
                        is JsonObject -> el.int("id", "assignmentId")?.let { add(it) }
                        else -> Unit
                    }
                }
            }.distinct()
            if (refIds.isNotEmpty()) {
                assignmentIdsByLesson[cmId] = refIds
            }

            LessonItem(
                classmeetingId = cmId,
                number = number,
                date = date,
                startTime = startTime,
                endTime = endTime,
                subjectId = subjectId,
                subjectName = subjectName,
                teacherName = teacherName,
                room = room,
                topic = o.str("topic", "theme", "comment"),
                attendance = o.str("attendance", "attendanceMark").takeIf { it.isNotBlank() },
                marks = marks,
                homeworks = assignments,
                attachments = attachments
            )
        }.sortedWith(compareBy({ it.date }, { it.number }, { it.startTime }))

        return ParsedClassmeetings(lessons = lessons, assignmentIdsByLesson = assignmentIdsByLesson)
    }

    fun parseAssignments(rawJson: String): Map<Int, HomeworkInfo> {
        val root = parseSafe(rawJson) ?: return emptyMap()
        val map = mutableMapOf<Int, HomeworkInfo>()
        extractArray(root).forEach { el ->
            val hw = parseHomework(el) ?: return@forEach
            map[hw.id] = hw
        }
        return map
    }

    fun parseAttachmentsByAssignment(rawJson: String): Map<Int, List<AttachmentInfo>> {
        val root = parseSafe(rawJson) ?: return emptyMap()
        val map = mutableMapOf<Int, MutableList<AttachmentInfo>>()
        extractArray(root).forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val aid = o.int("assignmentId") ?: 0
            val id = o.int("id", "attachmentId", "fileId") ?: return@forEach
            val name = o.str("name", "originalFileName", "fileName", "title").ifBlank { "file_$id" }
            val att = AttachmentInfo(
                id = id,
                name = name,
                sizeBytes = o.long("size", "fileSize", "length") ?: 0L,
                url = o.str("url", "downloadUrl")
            )
            map.getOrPut(aid) { mutableListOf() }.add(att)
        }
        return map
    }

    fun parseAssignmentsAsEvents(rawJson: String): List<DiaryEvent> {
        val root = parseSafe(rawJson) ?: return emptyList()
        return extractArray(root).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = o.int("id", "assignmentId") ?: return@mapNotNull null
            val subjectName = o.str("subjectName", "subject")
                .ifBlank { (o["subject"] as? JsonObject)?.str("name").orEmpty() }
                .ifBlank { "Предмет" }
            val text = o.str("assignmentName", "description", "text", "name").trim()
            val date = o.str("dueDate", "date", "classMeetingDate", "assignmentDate").take(10)
            val markVal = o.str("mark", "value", "result").takeIf { it.isNotBlank() }
                ?: (o["mark"] as? JsonObject)?.str("value", "mark", "result")?.takeIf { it.isNotBlank() }
            val weight = o.double("weight") ?: (o["mark"] as? JsonObject)?.double("weight") ?: 1.0
            val attachments = parseAttachments(o.arr("attachments", "files"))

            if (markVal != null) {
                val (label, _) = decodeSpecialMark(markVal)
                DiaryEvent(
                    key = "grade_a_$id",
                    type = DiaryEventType.GRADE,
                    subjectName = subjectName,
                    title = o.str("assignmentTypeName", "typeName").ifBlank { "Оценка" },
                    text = text,
                    date = date,
                    markValue = label,
                    markWeight = weight,
                    comment = o.str("comment"),
                    assignmentId = id,
                    classmeetingId = o.int("classmeetingId", "classMeetingId"),
                    attachments = attachments
                )
            } else if (text.isNotBlank()) {
                DiaryEvent(
                    key = "hw_a_$id",
                    type = DiaryEventType.HOMEWORK,
                    subjectName = subjectName,
                    title = o.str("assignmentTypeName", "typeName").ifBlank { "Домашнее задание" },
                    text = text,
                    date = date,
                    assignmentId = id,
                    classmeetingId = o.int("classmeetingId", "classMeetingId"),
                    attachments = attachments
                )
            } else null
        }
    }

    fun parsePeriodEvents(rawJson: String): List<DiaryEvent> {
        val root = parseSafe(rawJson) ?: return emptyList()
        val arr = when (root) {
            is JsonArray -> root
            is JsonObject -> root.arr("events", "items", "data", "results")
            else -> emptyList()
        }
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val hwObj = o["homework"] as? JsonObject
            val resObj = o["result"] as? JsonObject
            val termTotalObj = o["termTotal"] as? JsonObject
            val yearTotalObj = o["yearTotal"] as? JsonObject
            val dataObj = hwObj ?: resObj ?: termTotalObj ?: yearTotalObj ?: (o["data"] as? JsonObject) ?: o

            val rawType = o.str("type", "eventType", "kind")
            val eventType = when {
                hwObj != null || rawType.contains("Homework", ignoreCase = true) || rawType.equals("HW", true) -> DiaryEventType.HOMEWORK
                termTotalObj != null || rawType.contains("TermTotal", ignoreCase = true) -> DiaryEventType.TERM_TOTAL
                yearTotalObj != null || rawType.contains("YearTotal", ignoreCase = true) -> DiaryEventType.YEAR_TOTAL
                resObj != null || rawType.contains("Result", ignoreCase = true) || rawType.contains("Mark", ignoreCase = true) -> DiaryEventType.GRADE
                dataObj.str("mark", "value", "result").isNotBlank() -> DiaryEventType.GRADE
                else -> DiaryEventType.HOMEWORK
            }

            val subjectName = o.str("subjectName", "subject")
                .ifBlank { dataObj.str("subjectName", "subject") }
                .ifBlank { (o["subject"] as? JsonObject)?.str("name").orEmpty() }
                .ifBlank { (dataObj["subject"] as? JsonObject)?.str("name").orEmpty() }
                .ifBlank { "Предмет" }

            val date = listOf(
                o.str("eventDate", "markDate", "resultDate", "assignmentDate", "date", "dueDate", "createdAt", "classMeetingDate"),
                dataObj.str("eventDate", "markDate", "resultDate", "assignmentDate", "date", "dueDate", "classMeetingDate")
            ).firstOrNull { it.isNotBlank() }.orEmpty().take(10)

            val assignmentId = dataObj.int("assignmentId", "id") ?: o.int("assignmentId")
            val cmId = dataObj.int("classmeetingId", "classMeetingId") ?: o.int("classmeetingId")
            val id = o.str("id", "eventId").ifBlank {
                "${eventType.name}_${subjectName}_${date}_${assignmentId ?: dataObj.str("mark", "value").hashCode()}"
            }

            val text = dataObj.str("assignmentName", "description", "text", "homework", "title", "comment")
                .ifBlank { o.str("assignmentName", "text", "description", "title") }
            val comment = dataObj.str("comment", "teacherComment").ifBlank { o.str("comment") }
            val attachments = parseAttachments(
                dataObj.arr("attachments", "files").ifEmpty { o.arr("attachments", "files") }
            )

            val rawMark = dataObj.str("mark", "value", "grade", "result")
                .ifBlank { (dataObj["mark"] as? JsonObject)?.str("value", "mark", "result").orEmpty() }
                .ifBlank { o.str("mark", "value", "result") }
            val markVal = rawMark.takeIf { it.isNotBlank() }?.let { decodeSpecialMark(it).first }
            val weight = dataObj.double("weight") ?: o.double("weight") ?: 1.0
            val periodLabel = dataObj.str("periodName", "termName").ifBlank { o.str("periodName", "termName") }

            DiaryEvent(
                key = "pe_$id",
                type = eventType,
                subjectName = subjectName,
                title = when (eventType) {
                    DiaryEventType.HOMEWORK -> dataObj.str("assignmentTypeName").ifBlank { "Домашнее задание" }
                    DiaryEventType.GRADE -> dataObj.str("assignmentTypeName").ifBlank { "Оценка" }
                    DiaryEventType.TERM_TOTAL -> periodLabel.ifBlank { "Итог за период" }
                    DiaryEventType.YEAR_TOTAL -> periodLabel.ifBlank { "Годовая оценка" }
                },
                text = text,
                date = date,
                markValue = markVal,
                markWeight = weight,
                comment = comment,
                assignmentId = assignmentId,
                classmeetingId = cmId,
                attachments = attachments
            )
        }
    }

    fun parseTotals(rawJson: String, subjectNamesById: Map<Int, String> = emptyMap()): List<SubjectTotal> {
        val root = parseSafe(rawJson) ?: return emptyList()
        val result = mutableListOf<SubjectTotal>()
        extractArray(root).forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val subjObj = o["subject"] as? JsonObject
            val subjectId = o.int("subjectId", "subjectGroupId") ?: subjObj?.int("id") ?: 0
            val subjectName = o.str("subjectName", "name")
                .ifBlank { subjObj?.str("name", "title").orEmpty() }
                .ifBlank { subjectNamesById[subjectId].orEmpty() }
                .ifBlank { if (subjectId > 0) "Предмет #$subjectId" else "" }
            if (subjectName.isBlank()) return@forEach

            val termTotalsArr = o.arr("termTotals")
            if (termTotalsArr.isNotEmpty()) {
                termTotalsArr.mapNotNull { it as? JsonObject }.forEach { tt ->
                    val termObj = tt["term"] as? JsonObject
                    val termId = termObj?.int("id") ?: tt.int("termId", "periodId", "id") ?: 0
                    val termName = termObj?.str("name", "title").orEmpty()
                        .ifBlank { tt.str("termName", "periodName", "name") }
                    val marks = parseMarksArray(tt.arr("marks", "grades", "values", "results"))
                    val avg = tt.double("avgMark", "averageMark", "average", "avg")
                    val finalMark = tt.str("markCode", "mark", "finalMark", "total", "result", "value")
                        .takeIf { it.isNotBlank() }
                        ?.let { decodeSpecialMark(it).first }
                        ?.takeIf { it.isNotBlank() }
                    result.add(
                        SubjectTotal(
                            subjectId = if (subjectId > 0) subjectId else subjectName.hashCode(),
                            subjectName = subjectName,
                            termId = termId,
                            termName = termName,
                            marks = marks,
                            averageMark = avg,
                            finalMark = finalMark,
                            classAverage = tt.double("classAverageMark", "classAvg", "classAverage")
                        )
                    )
                }
            } else {
                val marks = parseMarksArray(o.arr("marks", "grades", "values", "results"))
                val avg = o.double("averageMark", "average", "avgMark", "avg")
                val finalMark = o.str("finalMark", "total", "result", "termTotal")
                    .takeIf { it.isNotBlank() }
                    ?.let { decodeSpecialMark(it).first }
                result.add(
                    SubjectTotal(
                        subjectId = if (subjectId > 0) subjectId else subjectName.hashCode(),
                        subjectName = subjectName,
                        termId = o.int("termId", "periodId") ?: 0,
                        termName = o.str("termName", "periodName"),
                        marks = marks,
                        averageMark = avg,
                        finalMark = finalMark,
                        classAverage = o.double("classAverageMark", "classAvg", "classAverage")
                    )
                )
            }
        }
        return result.sortedBy { it.subjectName }
    }

    fun parseSubjectPerformanceClassAvg(rawJson: String): Double? {
        val root = parseSafe(rawJson) ?: return null
        val o = root as? JsonObject ?: return null
        return o.double("classAverageMark", "classAvg", "classAverage", "groupAverage")
    }

    fun parseSingleMessage(rawJson: String, boxType: String = "Inbox"): MailMessage? {
        val root = parseSafe(rawJson) ?: return null
        val o = root as? JsonObject ?: return null
        val msgObj = (o["message"] as? JsonObject) ?: (o["data"] as? JsonObject) ?: o
        return parseMessageObject(msgObj, boxType)
    }

    fun parseMessages(rawJson: String, boxType: String): List<MailMessage> {
        val root = parseSafe(rawJson) ?: return emptyList()
        val arr = when (root) {
            is JsonArray -> root
            is JsonObject -> root.arr("messages", "items", "data", "results")
            else -> emptyList()
        }
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            parseMessageObject(o, boxType)
        }
    }

    private fun parseMessageObject(o: JsonObject, boxType: String): MailMessage? {
        val id = o.int("id", "messageId") ?: return null
        val authorObj = o["author"] as? JsonObject
        val authorName = o.str("authorName", "fromName", "senderName", "author")
            .ifBlank { authorObj?.str("name", "nickName", "fullName").orEmpty() }
            .ifBlank { authorObj?.let { buildFullName(it) }.orEmpty() }
            .ifBlank { "Отправитель" }
        return MailMessage(
            id = id,
            subject = o.str("subject", "title").ifBlank { "(Без темы)" },
            body = stripHtml(o.str("text", "body", "message", "content")),
            authorName = authorName,
            authorId = o.int("authorId", "senderId") ?: authorObj?.int("id", "userId") ?: 0,
            date = o.str("sent", "date", "sentDate", "createdAt", "sendDate").take(16).replace('T', ' '),
            isRead = o.bool("read", "isRead") ?: true,
            boxType = o.str("boxType").ifBlank { boxType },
            attachments = parseAttachments(o.arr("fileAttachments", "attachments", "files"))
        )
    }

    fun parseUnreadCount(rawJson: String): Int {
        val root = parseSafe(rawJson) ?: return 0
        return when (root) {
            is JsonPrimitive -> root.intOrNull ?: 0
            is JsonObject -> root.int("unreadCount", "count", "value", "total") ?: 0
            else -> 0
        }
    }

    fun parseAnnouncements(rawJson: String): List<AnnouncementItem> {
        val root = parseSafe(rawJson) ?: return emptyList()
        val arr = when (root) {
            is JsonArray -> root
            is JsonObject -> root.arr("items", "events", "announcements", "data")
            else -> emptyList()
        }
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = o.int("announcementId", "id", "eventId") ?: return@mapNotNull null
            val title = o.str("title", "name", "subject", "header").ifBlank { "Объявление" }
            val text = stripHtml(o.str("description", "text", "body", "content", "message"))
            val date = o.str("postDate", "date", "publishDate", "startDate", "createdAt").take(10)
            val author = o.str("authorName", "author", "organizationName")
                .ifBlank { (o["author"] as? JsonObject)?.let { it.str("name", "nickName").ifBlank { buildFullName(it) } }.orEmpty() }
            val attachments = parseAttachments(o.arr("files", "attachments"), eventId = id)
            AnnouncementItem(
                id = id,
                title = title,
                text = text,
                date = date,
                author = author,
                attachments = attachments
            )
        }
    }

    fun parseRecipients(rawJson: String, orgName: String = ""): List<MailRecipient> {
        val root = parseSafe(rawJson) ?: return emptyList()
        return extractArray(root).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val uid = o.int("userId", "id") ?: return@mapNotNull null
            val name = buildFullName(o).ifBlank { o.str("name", "fio", "fullName") }
            if (name.isBlank()) return@mapNotNull null
            MailRecipient(
                userId = uid,
                name = name,
                role = o.str("role", "position", "post", "type"),
                orgName = orgName.ifBlank { o.str("organizationName", "orgName") }
            )
        }
    }

    fun parseOrgIds(rawJson: String): List<Pair<Int, String>> {
        val root = parseSafe(rawJson) ?: return emptyList()
        return extractArray(root).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = o.int("id", "orgId", "organizationId") ?: return@mapNotNull null
            val name = o.str("name", "shortName", "title").ifBlank { "Организация #$id" }
            id to name
        }
    }

    private fun parseHomework(el: JsonElement): HomeworkInfo? {
        val o = el as? JsonObject ?: return null
        val id = o.int("id", "assignmentId") ?: return null
        val text = o.str("assignmentName", "description", "text", "name").trim()
        val marks = parseMarksArray(o.arr("marks", "grades", "results")).ifEmpty {
            val m = o.str("mark", "value", "result").takeIf { it.isNotBlank() }
                ?: (o["mark"] as? JsonObject)?.str("value", "mark", "result")?.takeIf { it.isNotBlank() }
            if (m != null) {
                val (label, isSpec) = decodeSpecialMark(m)
                listOf(
                    MarkInfo(
                        value = label,
                        numericValue = label.toIntOrNull(),
                        weight = o.double("weight") ?: 1.0,
                        comment = o.str("comment"),
                        assignmentName = text,
                        isSpecial = isSpec
                    )
                )
            } else emptyList()
        }
        return HomeworkInfo(
            id = id,
            text = text,
            type = o.str("assignmentTypeName", "typeName", "type").ifBlank { "HomeWork" },
            dueDate = o.str("dueDate", "date").take(10),
            attachments = parseAttachments(o.arr("attachments", "files")),
            marks = marks,
            isOverdue = o.bool("isOverdue", "overdue") == true
        )
    }

    private fun parseMarksArray(arr: List<JsonElement>): List<MarkInfo> {
        return arr.mapNotNull { el ->
            when (el) {
                is JsonPrimitive -> {
                    val v = el.contentOrNull?.trim().orEmpty()
                    if (v.isBlank()) return@mapNotNull null
                    val (label, isSpec) = decodeSpecialMark(v)
                    MarkInfo(value = label, numericValue = label.toIntOrNull(), isSpecial = isSpec)
                }
                is JsonObject -> {
                    val raw = el.str("value", "mark", "grade", "result")
                    if (raw.isBlank()) return@mapNotNull null
                    val (label, isSpec) = decodeSpecialMark(raw)
                    MarkInfo(
                        value = label,
                        numericValue = label.toIntOrNull(),
                        weight = el.double("weight") ?: 1.0,
                        comment = el.str("comment"),
                        assignmentName = el.str("assignmentName", "name"),
                        assignmentType = el.str("assignmentTypeName", "type"),
                        isSpecial = isSpec
                    )
                }
                else -> null
            }
        }
    }

    private fun parseAttachments(arr: List<JsonElement>, eventId: Int? = null): List<AttachmentInfo> {
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = o.int("id", "attachmentId", "fileId") ?: return@mapNotNull null
            val name = o.str("name", "originalFileName", "fileName", "title").ifBlank { "file_$id" }
            AttachmentInfo(
                id = id,
                name = name,
                sizeBytes = o.long("size", "fileSize", "length") ?: 0L,
                url = o.str("url", "downloadUrl"),
                eventId = eventId
            )
        }
    }

    private fun buildFullName(obj: JsonObject): String {
        val full = obj.str("fullName", "fio")
        if (full.isNotBlank()) return full
        return listOf(
            obj.str("lastName", "surname"),
            obj.str("firstName"),
            obj.str("middleName", "patronymic")
        ).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun extractTime(raw: String): String {
        if (raw.isBlank()) return ""
        val afterT = if (raw.contains('T')) raw.substringAfter('T') else raw
        return afterT.take(5)
    }

    fun describeShape(rawJson: String): String = runCatching {
        val root = parseSafe(rawJson) ?: return@runCatching "unparseable"
        when (root) {
            is JsonArray -> {
                val firstKeys = (root.firstOrNull() as? JsonObject)?.keys?.take(12)?.joinToString(",") ?: "-"
                "array[${root.size}] firstKeys={$firstKeys}"
            }
            is JsonObject -> {
                val keys = root.keys.take(12).joinToString(",")
                "obj{$keys}"
            }
            else -> "primitive"
        }
    }.getOrDefault("err")

    fun stripHtml(input: String): String {
        if (!input.contains('<') && !input.contains('&')) return input.trim()
        return input
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun parseSafe(raw: String): JsonElement? = runCatching {
        if (raw.isBlank()) null else json.parseToJsonElement(raw)
    }.getOrNull()

    private fun extractArray(root: JsonElement): List<JsonElement> = when (root) {
        is JsonArray -> root
        is JsonObject -> root.arr(
            "items", "data", "results", "list", "rows",
            "classmeetings", "assignments", "subjects", "terms", "totals", "termTotals"
        )
        else -> emptyList()
    }

    private fun JsonObject.str(vararg keys: String): String {
        for (k in keys) {
            val el = this[k] ?: continue
            if (el is JsonNull) continue
            val p = el as? JsonPrimitive ?: continue
            val c = p.contentOrNull?.trim()
            if (!c.isNullOrEmpty() && c != "null") return c
        }
        return ""
    }

    private fun JsonObject.int(vararg keys: String): Int? {
        for (k in keys) {
            val p = this[k] as? JsonPrimitive ?: continue
            p.intOrNull?.let { return it }
            p.contentOrNull?.toIntOrNull()?.let { return it }
        }
        return null
    }

    private fun JsonObject.long(vararg keys: String): Long? {
        for (k in keys) {
            val p = this[k] as? JsonPrimitive ?: continue
            p.longOrNull?.let { return it }
        }
        return null
    }

    private fun JsonObject.double(vararg keys: String): Double? {
        for (k in keys) {
            val p = this[k] as? JsonPrimitive ?: continue
            p.doubleOrNull?.let { return it }
            p.contentOrNull?.replace(',', '.')?.toDoubleOrNull()?.let { return it }
        }
        return null
    }

    private fun JsonObject.bool(vararg keys: String): Boolean? {
        for (k in keys) {
            val p = this[k] as? JsonPrimitive ?: continue
            p.booleanOrNull?.let { return it }
        }
        return null
    }

    private fun JsonObject.arr(vararg keys: String): List<JsonElement> {
        for (k in keys) {
            val a = this[k] as? JsonArray
            if (a != null) return a
        }
        return emptyList()
    }
}
