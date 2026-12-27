package ru.dotmark.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import ru.dotmark.app.data.api.AttachmentInfo
import ru.dotmark.app.data.local.TextbookEntity
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.DotNumericFont
import ru.dotmark.app.ui.theme.LocalNothingColors
import ru.dotmark.app.ui.theme.colorForMark

@Composable
fun AttachmentRow(
    attachment: AttachmentInfo,
    onOpen: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalNothingColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.surface2.copy(alpha = 0.65f))
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
    ) {
        Icon(
            Icons.Outlined.AttachFile,
            contentDescription = null,
            tint = c.accentRed,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = attachment.name,
            style = MaterialTheme.typography.bodyMedium,
            color = c.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
        )
        IconButton(
            onClick = onSave,
            modifier = Modifier.size(38.dp)
        ) {
            Icon(
                Icons.Outlined.Download,
                contentDescription = "Сохранить в Загрузки",
                tint = c.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun NothingCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalNothingColors.current.surface1,
    borderColor: Color = LocalNothingColors.current.border,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun DotHeader(
    title: String,
    subtitle: String? = null,
    showRedDot: Boolean = true,
    trailing: @Composable (() -> Unit)? = null
) {
    val c = LocalNothingColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title.uppercase(),
                    fontFamily = DotCyrillicFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 26.sp,
                    letterSpacing = 2.2.sp,
                    color = c.textPrimary
                )
                if (showRedDot) {
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(c.accentRed)
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle.uppercase(),
                    fontFamily = DotCyrillicFont,
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp,
                    color = c.textSecondary
                )
            }
        }
        if (trailing != null) {
            Row(verticalAlignment = Alignment.CenterVertically) { trailing() }
        }
    }
}

@Composable
fun NothingChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalNothingColors.current
    val bg = if (selected) c.textPrimary else c.surface1
    val fg = if (selected) c.background else c.textPrimary
    val border = if (selected) c.textPrimary else c.border
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(c.accentRed)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text.uppercase(),
            fontFamily = DotCyrillicFont,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            letterSpacing = 1.5.sp,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun GradeBadge(
    value: String,
    weight: Double = 1.0,
    size: Dp = 44.dp
) {
    val c = LocalNothingColors.current
    val gradeColor = c.colorForMark(value)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(gradeColor.copy(alpha = 0.14f))
            .border(1.dp, gradeColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        val isNumeric = value.all { it.isDigit() || it == '.' }
        val textSize = when {
            value.length > 2 -> 11.sp
            value.length == 2 -> 13.sp
            size <= 34.dp -> 16.sp
            size <= 40.dp -> 20.sp
            else -> 24.sp
        }
        Text(
            text = value,
            fontFamily = if (isNumeric) DotNumericFont else DotCyrillicFont,
            fontWeight = FontWeight.Normal,
            fontSize = textSize,
            color = gradeColor,
            maxLines = 1
        )
        if (weight > 1.01) {
            val wLabel = if (weight % 1.0 == 0.0) "×${weight.toInt()}" else "×$weight"
            Text(
                text = wLabel,
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                color = gradeColor,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.dp, bottom = 0.dp)
            )
        }
    }
}

data class HomeworkTarget(
    val subject: String,
    val homeworkText: String,
    val date: String = "",
    val lessonTopic: String = ""
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeworkActionSheet(
    target: HomeworkTarget,
    textbooks: List<TextbookEntity>,
    onDismiss: () -> Unit,
    onCopyPrompt: (List<TextbookEntity>) -> Unit,
    onSharePrompt: (List<TextbookEntity>) -> Unit,
    onCopyHomework: () -> Unit,
    onEditTextbook: () -> Unit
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(c.accentRed)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = target.subject.uppercase(),
                    fontFamily = DotCyrillicFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    letterSpacing = 1.sp,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = target.homeworkText,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (textbooks.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (textbooks.size > 1) "УЧЕБНИКИ ДЛЯ ПРОМПТА" else "ПРИВЯЗАННЫЙ УЧЕБНИК",
                    style = MaterialTheme.typography.labelSmall
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    textbooks.forEach { book ->
                        val active = book.id in selectedIds
                        NothingChip(
                            text = book.title.take(24),
                            selected = active,
                            onClick = {
                                if (active) selectedIds.remove(book.id) else selectedIds.add(book.id)
                            }
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Учебник ещё не указан — добавь его, чтобы ИИ точнее разбирал номера.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.accentRed.copy(alpha = 0.85f)
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = c.border)
            Spacer(Modifier.height(6.dp))

            SheetActionRow(
                icon = Icons.Outlined.AutoAwesome,
                title = "Скопировать ИИ-промпт",
                accent = true,
                onClick = { onCopyPrompt(chosenBooks); onDismiss() }
            )
            SheetActionRow(
                icon = Icons.Outlined.Share,
                title = "Отправить в приложение ИИ (Share)",
                onClick = { onSharePrompt(chosenBooks); onDismiss() }
            )
            SheetActionRow(
                icon = Icons.Outlined.ContentCopy,
                title = "Скопировать текст ДЗ",
                onClick = { onCopyHomework(); onDismiss() }
            )
            SheetActionRow(
                icon = Icons.Outlined.Book,
                title = "Редактировать учебник",
                onClick = { onDismiss(); onEditTextbook() }
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val c = LocalNothingColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (accent) c.accentRed else c.textPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = if (accent) c.accentRed else c.textPrimary
        )
    }
}

@Composable
fun TextbookEditorDialog(
    initialSubject: String,
    existing: TextbookEntity? = null,
    onDismiss: () -> Unit,
    onSave: (TextbookEntity) -> Unit
) {
    val c = LocalNothingColors.current
    var subject by remember { mutableStateOf(existing?.subjectName ?: initialSubject) }
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var author by remember { mutableStateOf(existing?.author.orEmpty()) }
    var edition by remember { mutableStateOf(existing?.gradeOrEdition.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var enabledDefault by remember { mutableStateOf(existing?.enabledByDefault ?: true) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.textPrimary,
        unfocusedBorderColor = c.border,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = c.textPrimary,
        unfocusedLabelColor = c.textSecondary,
        cursorColor = c.accentRed
    )

    Dialog(onDismissRequest = onDismiss) {
        NothingCard(containerColor = c.surface1, borderColor = c.border) {
            Text(
                text = if (existing == null) "НОВЫЙ УЧЕБНИК" else "РЕДАКТИРОВАТЬ УЧЕБНИК",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("Предмет") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Название учебника *") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = author,
                onValueChange = { author = it },
                label = { Text("Автор(ы)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = edition,
                onValueChange = { edition = it },
                label = { Text("Класс / издательство / год") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Заметка (например: 1 часть)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { enabledDefault = !enabledDefault }
            ) {
                Checkbox(
                    checked = enabledDefault,
                    onCheckedChange = { enabledDefault = it },
                    colors = CheckboxDefaults.colors(checkedColor = c.accentRed, checkmarkColor = Color.White)
                )
                Text("Включать в ИИ-промпт по умолчанию", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("ОТМЕНА", fontFamily = DotCyrillicFont, color = c.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    enabled = subject.isNotBlank() && title.isNotBlank(),
                    onClick = {
                        onSave(
                            TextbookEntity(
                                id = existing?.id ?: 0,
                                subjectName = subject.trim(),
                                title = title.trim(),
                                author = author.trim(),
                                gradeOrEdition = edition.trim(),
                                notes = notes.trim(),
                                enabledByDefault = enabledDefault,
                                createdAt = existing?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    }
                ) {
                    Text(
                        "СОХРАНИТЬ",
                        fontFamily = DotCyrillicFont,
                        fontWeight = FontWeight.Bold,
                        color = if (subject.isNotBlank() && title.isNotBlank()) c.accentRed else c.textSecondary
                    )
                }
            }
        }
    }
}
