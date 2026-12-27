package ru.dotmark.app.ui.diary

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dotmark.app.data.api.AttachmentInfo
import ru.dotmark.app.data.api.LessonItem
import ru.dotmark.app.data.local.TextbookEntity
import ru.dotmark.app.ui.components.AttachmentRow
import ru.dotmark.app.ui.components.GradeBadge
import ru.dotmark.app.ui.components.HomeworkTarget
import ru.dotmark.app.ui.components.NothingCard
import ru.dotmark.app.ui.components.NothingChip
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.DotNumericFont
import ru.dotmark.app.ui.theme.LocalNothingColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private val IsoDateFmt: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
private val RuDayNames = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScreen(
    selectedDate: LocalDate,
    lessons: List<LessonItem>,
    textbooksBySubject: Map<String, List<TextbookEntity>>,
    isRefreshing: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onRefresh: () -> Unit,
    onLessonClick: (LessonItem) -> Unit,
    onHomeworkLongPress: (HomeworkTarget) -> Unit,
    onEditTextbook: (String) -> Unit,
    onOpenAttachment: (AttachmentInfo) -> Unit,
    onSaveAttachment: (AttachmentInfo) -> Unit
) {
    val c = LocalNothingColors.current
    val today = remember { LocalDate.now() }
    var weekMode by remember { mutableStateOf(false) }
    val weekStart = remember(selectedDate) {
        selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val weekDays = remember(weekStart) { (0..5).map { weekStart.plusDays(it.toLong()) } }
    val isoFmt = IsoDateFmt
    val dayNames = RuDayNames

    val grouped = remember(lessons) { lessons.groupBy { it.date } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NothingChip(text = "День", selected = !weekMode, onClick = { weekMode = false })
                NothingChip(text = "Неделя", selected = weekMode, onClick = { weekMode = true })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onSelectDate(selectedDate.minusWeeks(1)) }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Пред. неделя", tint = c.textPrimary)
                }
                IconButton(onClick = { onSelectDate(selectedDate.plusWeeks(1)) }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "След. неделя", tint = c.textPrimary)
                }
            }
        }

        // Day strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            weekDays.forEachIndexed { idx, day ->
                val isSelected = !weekMode && day == selectedDate
                val isToday = day == today
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) c.textPrimary else c.surface1)
                        .border(
                            1.dp,
                            when {
                                isSelected -> c.textPrimary
                                isToday -> c.accentRed
                                else -> c.border
                            },
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            weekMode = false
                            onSelectDate(day)
                        }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = dayNames[idx],
                        fontFamily = DotCyrillicFont,
                        fontSize = 11.sp,
                        color = if (isSelected) c.background else c.textSecondary
                    )
                    Text(
                        text = day.dayOfMonth.toString(),
                        fontFamily = DotNumericFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = if (isSelected) c.background else c.textPrimary
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            val daysToShow = if (weekMode) weekDays else listOf(selectedDate)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                daysToShow.forEach { day ->
                    val ds = day.format(isoFmt)
                    val dayLessons = grouped[ds].orEmpty()
                    if (weekMode) {
                        item(key = "hdr_$ds") {
                            val dowIdx = (day.dayOfWeek.value - 1).coerceIn(0, 5)
                            Text(
                                text = "${dayNames[dowIdx]} · ${day.dayOfMonth}.${day.monthValue.toString().padStart(2, '0')}",
                                fontFamily = DotCyrillicFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                letterSpacing = 1.sp,
                                color = if (day == today) c.accentRed else c.textSecondary,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                    }
                    if (dayLessons.isEmpty()) {
                        item(key = "empty_$ds") {
                            NothingCard {
                                Text(
                                    text = "Уроков нет",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        items(
                            dayLessons,
                            key = { "${ds}_${it.classmeetingId}" },
                            contentType = { "lesson" }
                        ) { lesson ->
                            LessonCard(
                                lesson = lesson,
                                textbooks = textbooksBySubject[lesson.subjectName.trim().lowercase()].orEmpty(),
                                onLessonClick = { onLessonClick(lesson) },
                                onHomeworkLongPress = onHomeworkLongPress,
                                onEditTextbook = { onEditTextbook(lesson.subjectName) },
                                onOpenAttachment = onOpenAttachment,
                                onSaveAttachment = onSaveAttachment
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LessonCard(
    lesson: LessonItem,
    textbooks: List<TextbookEntity>,
    onLessonClick: () -> Unit,
    onHomeworkLongPress: (HomeworkTarget) -> Unit,
    onEditTextbook: () -> Unit,
    onOpenAttachment: (AttachmentInfo) -> Unit,
    onSaveAttachment: (AttachmentInfo) -> Unit
) {
    val c = LocalNothingColors.current
    val haptic = LocalHapticFeedback.current

    NothingCard(
        modifier = Modifier.clickable(onClick = onLessonClick)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.width(38.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (lesson.number > 0) lesson.number.toString() else "·",
                    fontFamily = DotNumericFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = c.textPrimary
                )
                if (lesson.startTime.isNotBlank()) {
                    Text(
                        text = lesson.startTime,
                        fontSize = 10.sp,
                        color = c.textSecondary
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lesson.subjectName,
                    style = MaterialTheme.typography.titleMedium
                )
                val meta = listOf(lesson.room.takeIf { it.isNotBlank() }?.let { "каб. $it" }, lesson.teacherName.takeIf { it.isNotBlank() })
                    .filterNotNull()
                    .joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(text = meta, style = MaterialTheme.typography.bodyMedium)
                }
                if (lesson.topic.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = lesson.topic,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textPrimary.copy(alpha = 0.8f)
                    )
                }

                // Bound textbook quick chip
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surface2)
                        .clickable { onEditTextbook() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        Icons.Outlined.Book,
                        contentDescription = null,
                        tint = if (textbooks.isNotEmpty()) c.accentRed else c.textSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (textbooks.isEmpty()) "+ Учебник" else textbooks.first().title.take(26),
                        fontSize = 11.sp,
                        color = if (textbooks.isNotEmpty()) c.textPrimary else c.textSecondary
                    )
                }

                // Homeworks (long-press triggers AI prompt menu)
                lesson.homeworks.filter { it.text.isNotBlank() }.forEach { hw ->
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surface2)
                            .border(1.dp, c.border, RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = { },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onHomeworkLongPress(
                                        HomeworkTarget(
                                            subject = lesson.subjectName,
                                            homeworkText = hw.text,
                                            date = lesson.date,
                                            lessonTopic = lesson.topic
                                        )
                                    )
                                }
                            )
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "ДОМАШНЕЕ ЗАДАНИЕ",
                                fontFamily = DotCyrillicFont,
                                fontSize = 11.sp,
                                letterSpacing = 1.sp,
                                color = c.accentRed
                            )
                            Text(
                                text = "ЗАЖМИ ДЛЯ ИИ",
                                fontFamily = DotCyrillicFont,
                                fontSize = 10.sp,
                                color = c.textSecondary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(text = hw.text, style = MaterialTheme.typography.bodyLarge)
                        hw.attachments.forEach { att ->
                            Spacer(Modifier.height(6.dp))
                            AttachmentRow(
                                attachment = att,
                                onOpen = { onOpenAttachment(att) },
                                onSave = { onSaveAttachment(att) }
                            )
                        }
                    }
                }
            }
            if (lesson.marks.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    lesson.marks.forEach { m ->
                        GradeBadge(value = m.value, weight = m.weight, size = 38.dp)
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = "Открыть урок",
                tint = c.textSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .align(Alignment.CenterVertically)
            )
        }
    }
}
