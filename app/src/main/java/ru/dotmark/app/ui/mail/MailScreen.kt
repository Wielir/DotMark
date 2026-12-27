package ru.dotmark.app.ui.mail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import ru.dotmark.app.data.api.AnnouncementItem
import ru.dotmark.app.data.api.AttachmentInfo
import ru.dotmark.app.data.api.MailMessage
import ru.dotmark.app.data.api.MailRecipient
import ru.dotmark.app.ui.components.AttachmentRow
import ru.dotmark.app.ui.components.NothingCard
import ru.dotmark.app.ui.components.NothingChip
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.LocalNothingColors

private val mailFolders = listOf(
    "Inbox" to "Входящие",
    "Sent" to "Отправленные",
    "Draft" to "Черновики",
    "Deleted" to "Удалённые"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MailScreen(
    currentBox: String,
    messages: List<MailMessage>,
    announcements: List<AnnouncementItem>,
    recipients: List<MailRecipient>,
    isRefreshing: Boolean,
    onSelectBox: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenMessage: suspend (MailMessage) -> MailMessage,
    onMarkRead: (Int) -> Unit,
    onDeleteMessage: (Int) -> Unit,
    onRestoreMessage: (Int) -> Unit,
    onSendMessage: (recipientId: Int, subject: String, body: String) -> Unit,
    onOpenAttachment: (AttachmentInfo) -> Unit,
    onSaveAttachment: (AttachmentInfo) -> Unit
) {
    val c = LocalNothingColors.current
    val scope = rememberCoroutineScope()
    var showAnnouncements by remember { mutableStateOf(false) }
    var openMessage by remember { mutableStateOf<MailMessage?>(null) }
    var openMessageLoading by remember { mutableStateOf(false) }
    var showCompose by remember { mutableStateOf(false) }
    var replySubject by remember { mutableStateOf("") }
    var replyRecipientId by remember { mutableStateOf<Int?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NothingChip(text = "Почта", selected = !showAnnouncements, onClick = { showAnnouncements = false })
                NothingChip(text = "Объявления", selected = showAnnouncements, onClick = { showAnnouncements = true })
            }

            if (!showAnnouncements) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(mailFolders) { (id, label) ->
                        NothingChip(
                            text = label,
                            selected = currentBox == id,
                            onClick = { onSelectBox(id) }
                        )
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                if (showAnnouncements) {
                    if (announcements.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("НЕТ ОБЪЯВЛЕНИЙ", fontFamily = DotCyrillicFont, color = c.textSecondary)
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(announcements, key = { it.id }, contentType = { "announcement" }) { ann ->
                                NothingCard {
                                    Text(ann.title, style = MaterialTheme.typography.titleMedium)
                                    val meta = listOf(ann.date, ann.author).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (meta.isNotBlank()) {
                                        Text(meta, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (ann.text.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(ann.text, style = MaterialTheme.typography.bodyLarge)
                                    }
                                    ann.attachments.forEach { att ->
                                        Spacer(Modifier.height(6.dp))
                                        AttachmentRow(
                                            attachment = att,
                                            onOpen = { onOpenAttachment(att) },
                                            onSave = { onSaveAttachment(att) }
                                        )
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(72.dp)) }
                        }
                    }
                } else {
                    if (messages.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("ПАПКА ПУСТА", fontFamily = DotCyrillicFont, color = c.textSecondary)
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(messages, key = { it.id }, contentType = { "mail_message" }) { msg ->
                                NothingCard(
                                    modifier = Modifier.clickable {
                                        openMessage = msg
                                        openMessageLoading = true
                                        if (!msg.isRead) onMarkRead(msg.id)
                                        scope.launch {
                                            val detailed = onOpenMessage(msg)
                                            if (openMessage?.id == msg.id) {
                                                openMessage = detailed
                                            }
                                            openMessageLoading = false
                                        }
                                    }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (!msg.isRead) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(c.accentRed)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = msg.authorName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (!msg.isRead) c.textPrimary else c.textSecondary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(msg.date, style = MaterialTheme.typography.bodyMedium, fontSize = 11.sp)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = msg.subject,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (!msg.isRead) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (msg.body.isNotBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = msg.body,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (msg.attachments.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = c.accentRed, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Вложений: ${msg.attachments.size}", fontSize = 11.sp, color = c.textSecondary)
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(72.dp)) }
                        }
                    }
                }
            }
        }

        if (!showAnnouncements) {
            FloatingActionButton(
                onClick = {
                    replySubject = ""
                    replyRecipientId = null
                    showCompose = true
                },
                containerColor = c.accentRed,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = "Написать")
            }
        }
    }

    openMessage?.let { msg ->
        MailDetailSheet(
            message = msg,
            isLoading = openMessageLoading,
            isDeletedBox = currentBox == "Deleted",
            onDismiss = { openMessage = null; openMessageLoading = false },
            onReply = {
                openMessage = null
                replySubject = if (msg.subject.startsWith("Re:", ignoreCase = true)) msg.subject else "Re: ${msg.subject}"
                replyRecipientId = msg.authorId.takeIf { it > 0 }
                showCompose = true
            },
            onDelete = { onDeleteMessage(msg.id); openMessage = null },
            onRestore = { onRestoreMessage(msg.id); openMessage = null },
            onOpenAttachment = onOpenAttachment,
            onSaveAttachment = onSaveAttachment
        )
    }

    if (showCompose) {
        ComposeMailDialog(
            recipients = recipients,
            initialSubject = replySubject,
            initialRecipientId = replyRecipientId,
            onDismiss = { showCompose = false },
            onSend = { rid, subj, body ->
                onSendMessage(rid, subj, body)
                showCompose = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MailDetailSheet(
    message: MailMessage,
    isLoading: Boolean,
    isDeletedBox: Boolean,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
    onOpenAttachment: (AttachmentInfo) -> Unit,
    onSaveAttachment: (AttachmentInfo) -> Unit
) {
    val c = LocalNothingColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                    text = message.subject,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (isDeletedBox) {
                    IconButton(onClick = onRestore) {
                        Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Восстановить", tint = c.textPrimary)
                    }
                } else {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Удалить", tint = c.accentRed)
                    }
                }
            }
            Text(
                text = "${message.authorName} · ${message.date}",
                style = MaterialTheme.typography.bodyMedium
            )

            if (isLoading) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = c.accentRed,
                    trackColor = c.surface2
                )
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = c.border)
            Spacer(Modifier.height(14.dp))

            Text(
                text = message.body.ifBlank { "Текст сообщения отсутствует (или сервер не вернул тело письма)." },
                style = MaterialTheme.typography.bodyLarge
            )

            if (message.attachments.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = c.border)
                Spacer(Modifier.height(10.dp))
                Text("ВЛОЖЕНИЯ", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(6.dp))
                message.attachments.forEach { att ->
                    Spacer(Modifier.height(6.dp))
                    AttachmentRow(
                        attachment = att,
                        onOpen = { onOpenAttachment(att) },
                        onSave = { onSaveAttachment(att) }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isDeletedBox) {
                    Button(
                        onClick = onReply,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accentRed, contentColor = Color.White),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Reply, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ОТВЕТИТЬ", fontFamily = DotCyrillicFont, fontWeight = FontWeight.Normal)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("ЗАКРЫТЬ", fontFamily = DotCyrillicFont, color = c.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun ComposeMailDialog(
    recipients: List<MailRecipient>,
    initialSubject: String = "",
    initialRecipientId: Int? = null,
    onDismiss: () -> Unit,
    onSend: (Int, String, String) -> Unit
) {
    val c = LocalNothingColors.current
    var selected by remember(recipients, initialRecipientId) {
        mutableStateOf(
            recipients.find { it.userId == initialRecipientId } ?: recipients.firstOrNull()
        )
    }
    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var body by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        NothingCard {
            Text("НОВОЕ ПИСЬМО", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Кому: ${selected?.name ?: "выберите получателя"}",
                style = MaterialTheme.typography.bodyMedium
            )
            if (recipients.isNotEmpty()) {
                LazyColumn(modifier = Modifier.height(90.dp)) {
                    items(recipients) { rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = rec }
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (selected?.userId == rec.userId) c.accentRed else c.border)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(rec.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("Тема") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Сообщение") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("ОТМЕНА", fontFamily = DotCyrillicFont, color = c.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    enabled = selected != null && body.isNotBlank(),
                    onClick = { onSend(selected!!.userId, subject.ifBlank { "Без темы" }, body) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accentRed, contentColor = Color.White)
                ) {
                    Text("ОТПРАВИТЬ", fontFamily = DotCyrillicFont, fontWeight = FontWeight.Normal)
                }
            }
        }
    }
}
