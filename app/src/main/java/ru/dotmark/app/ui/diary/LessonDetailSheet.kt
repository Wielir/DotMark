package ru.dotmark.app.ui.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dotmark.app.data.api.AttachmentInfo
import ru.dotmark.app.data.api.LessonItem
import ru.dotmark.app.data.local.TextbookEntity
import ru.dotmark.app.ui.components.AttachmentRow
import ru.dotmark.app.ui.components.GradeBadge
import ru.dotmark.app.ui.components.NothingChip
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.LocalNothingColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LessonDetailSheet(
    lesson: LessonItem,
    isLoadingDetail: Boolean,
    textbooks: List<TextbookEntity>,
    onDismiss: () -> Unit,
    onEditTextbook: () -> Unit,
    onCopyPrompt: (homeworkText: String, selectedBooks: List<TextbookEntity>) -> Unit,
    onSharePrompt: (homeworkText: String, selectedBooks: List<TextbookEntity>) -> Unit,
    onOpenAttachment: (AttachmentInfo) -> Unit,
    onSaveAttachment: (AttachmentInfo) -> Unit
) {
    val c = LocalNothingColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedIds = remember(textbooks) {
        mutableStateListOf<Long>().apply {
            val defaults = textbooks.filter { it.enabledByDefault }.map { it.id }
            addAll(defaults.ifEmpty { textbooks.map { it.id } })
        }
    }
    val chosenBooks = textbooks.filter { it.id in selectedIds }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surface1,
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(c.accentRed)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = lesson.subjectName.uppercase(),
                    fontFamily = DotCyrillicFont,
                    fontSize = 22.sp,
                    letterSpacing = 1.6.sp,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(6.dp))
            val timeRange = listOf(lesson.startTime, lesson.endTime).filter { it.isNotBlank() }.joinToString(" – ")
            val meta = listOf(
                lesson.date.takeIf { it.isNotBlank() },
                lesson.number.takeIf { it > 0 }?.let { "Урок $it" },
                timeRange.takeIf { it.isNotBlank() },
                lesson.room.takeIf { it.isNotBlank() }?.let { "каб. $it" }
            ).filterNotNull().joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta.uppercase(),
                    fontFamily = DotCyrillicFont,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    color = c.textSecondary
                )
            }
            if (lesson.teacherName.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text("Учитель: ${lesson.teacherName}", style = MaterialTheme.typography.bodyMedium)
            }

            if (isLoadingDetail) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = c.accentRed,
                    trackColor = c.surface2
                )
            }

            if (lesson.topic.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text("ТЕМА УРОКА", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(4.dp))
                Text(lesson.topic, style = MaterialTheme.typography.bodyLarge)
            }

            if (!lesson.attendance.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text("Посещаемость: ${lesson.attendance}", style = MaterialTheme.typography.bodyMedium, color = c.accentRed)
            }

            // Marks
            if (lesson.marks.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = c.border)
                Spacer(Modifier.height(12.dp))
                Text("ОЦЕНКИ ЗА УРОК", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(8.dp))
                lesson.marks.forEach { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GradeBadge(value = m.value, weight = m.weight, size = 42.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = m.assignmentType.ifBlank { "Оценка" },
                                style = MaterialTheme.typography.titleMedium
                            )
                            val desc = listOf(m.assignmentName, m.comment).filter { it.isNotBlank() }.joinToString(" · ")
                            if (desc.isNotBlank()) {
                                Text(desc, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            // Textbooks
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = c.border)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("УЧЕБНИКИ ПРЕДМЕТА", style = MaterialTheme.typography.labelSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surface2)
                        .clickable { onEditTextbook() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Outlined.Book, contentDescription = null, tint = c.accentRed, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (textbooks.isEmpty()) "+ Добавить" else "Изменить",
                        fontFamily = DotCyrillicFont,
                        fontSize = 11.sp,
                        color = c.textPrimary
                    )
                }
            }
            if (textbooks.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    textbooks.forEach { book ->
                        val active = book.id in selectedIds
                        NothingChip(
                            text = book.title.take(26),
                            selected = active,
                            onClick = { if (active) selectedIds.remove(book.id) else selectedIds.add(book.id) }
                        )
                    }
                }
            }

            // Homeworks / assignments
            val hws = lesson.homeworks.filter { it.text.isNotBlank() }
            if (hws.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = c.border)
                Spacer(Modifier.height(12.dp))
                Text("ЗАДАНИЯ", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(8.dp))
                hws.forEach { hw ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surface2)
                            .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = hw.type.ifBlank { "Домашнее задание" },
                            fontFamily = DotCyrillicFont,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp,
                            color = c.accentRed
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(hw.text, style = MaterialTheme.typography.bodyLarge)
                        hw.attachments.forEach { att ->
                            Spacer(Modifier.height(6.dp))
                            AttachmentRow(
                                attachment = att,
                                onOpen = { onOpenAttachment(att) },
                                onSave = { onSaveAttachment(att) }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onCopyPrompt(hw.text, chosenBooks) },
                                colors = ButtonDefaults.buttonColors(containerColor = c.accentRed, contentColor = Color.White),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ИИ-ПРОМПТ", fontFamily = DotCyrillicFont, fontWeight = FontWeight.Normal, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { onSharePrompt(hw.text, chosenBooks) }
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            } else if (!isLoadingDetail && lesson.marks.isEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("Домашнего задания и оценок к этому уроку пока нет.", style = MaterialTheme.typography.bodyMedium)
            }

            if (lesson.attachments.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("ВЛОЖЕНИЯ К УРОКУ", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(6.dp))
                lesson.attachments.forEach { att ->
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
}
