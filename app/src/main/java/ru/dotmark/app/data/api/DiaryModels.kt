package ru.dotmark.app.data.api

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class StudentProfile(
    val id: Int,
    val name: String,
    val userId: Int = 0,
    val schoolYearId: Int = 0,
    val schoolName: String = "",
    val className: String = ""
)

@Immutable
@Serializable
data class UserContext(
    val userId: Int = 0,
    val userName: String = "",
    val students: List<StudentProfile> = emptyList()
)

@Immutable
@Serializable
data class SubjectInfo(
    val id: Int,
    val name: String,
    val shortName: String = ""
)

@Immutable
@Serializable
data class TermInfo(
    val id: Int,
    val name: String,
    val isCurrent: Boolean = false,
    val startDate: String = "",
    val endDate: String = ""
)

@Immutable
@Serializable
data class AttachmentInfo(
    val id: Int,
    val name: String,
    val sizeBytes: Long = 0,
    val url: String = "",
    val eventId: Int? = null
)

@Immutable
@Serializable
data class MarkInfo(
    val value: String,
    val numericValue: Int? = null,
    val weight: Double = 1.0,
    val comment: String = "",
    val assignmentName: String = "",
    val assignmentType: String = "",
    val isSpecial: Boolean = false
)

@Immutable
@Serializable
data class HomeworkInfo(
    val id: Int,
    val text: String,
    val type: String = "HomeWork",
    val dueDate: String = "",
    val attachments: List<AttachmentInfo> = emptyList(),
    val marks: List<MarkInfo> = emptyList(),
    val isOverdue: Boolean = false
)

@Immutable
@Serializable
data class LessonItem(
    val classmeetingId: Int,
    val number: Int,
    val date: String,
    val startTime: String = "",
    val endTime: String = "",
    val subjectId: Int = 0,
    val subjectName: String,
    val teacherName: String = "",
    val room: String = "",
    val topic: String = "",
    val attendance: String? = null,
    val marks: List<MarkInfo> = emptyList(),
    val homeworks: List<HomeworkInfo> = emptyList(),
    val attachments: List<AttachmentInfo> = emptyList()
)

enum class DiaryEventType {
    GRADE, HOMEWORK, TERM_TOTAL, YEAR_TOTAL
}

@Immutable
@Serializable
data class DiaryEvent(
    val key: String,
    val type: DiaryEventType,
    val subjectName: String,
    val title: String,
    val text: String,
    val date: String,
    val markValue: String? = null,
    val markWeight: Double = 1.0,
    val comment: String = "",
    val assignmentId: Int? = null,
    val classmeetingId: Int? = null,
    val attachments: List<AttachmentInfo> = emptyList()
)

@Immutable
@Serializable
data class SubjectTotal(
    val subjectId: Int,
    val subjectName: String,
    val termId: Int = 0,
    val termName: String = "",
    val marks: List<MarkInfo> = emptyList(),
    val averageMark: Double? = null,
    val finalMark: String? = null,
    val classAverage: Double? = null
)

@Immutable
@Serializable
data class MailRecipient(
    val userId: Int,
    val name: String,
    val role: String = "",
    val orgName: String = ""
)

@Immutable
@Serializable
data class MailMessage(
    val id: Int,
    val subject: String,
    val body: String,
    val authorName: String,
    val authorId: Int = 0,
    val date: String,
    val isRead: Boolean = true,
    val boxType: String = "Inbox",
    val attachments: List<AttachmentInfo> = emptyList()
)

@Immutable
@Serializable
data class AnnouncementItem(
    val id: Int,
    val title: String,
    val text: String,
    val date: String,
    val author: String = "",
    val attachments: List<AttachmentInfo> = emptyList()
)
