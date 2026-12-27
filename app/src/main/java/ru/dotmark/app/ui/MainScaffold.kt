package ru.dotmark.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import ru.dotmark.app.DotMarkApp
import ru.dotmark.app.data.AttachmentSaver
import ru.dotmark.app.data.api.AnnouncementItem
import ru.dotmark.app.data.api.AttachmentInfo
import ru.dotmark.app.data.api.DiaryEvent
import ru.dotmark.app.data.api.LessonItem
import ru.dotmark.app.data.api.MailMessage
import ru.dotmark.app.data.api.MailRecipient
import ru.dotmark.app.data.api.SubjectInfo
import ru.dotmark.app.data.api.SubjectTotal
import ru.dotmark.app.data.api.TermInfo
import ru.dotmark.app.data.auth.AuthSession
import ru.dotmark.app.data.local.AppSettings
import ru.dotmark.app.data.local.ThemeMode
import ru.dotmark.app.domain.AiPromptBuilder
import ru.dotmark.app.ui.components.DotHeader
import ru.dotmark.app.ui.components.HomeworkActionSheet
import ru.dotmark.app.ui.components.HomeworkTarget
import ru.dotmark.app.ui.components.TextbookEditorDialog
import ru.dotmark.app.ui.diary.DiaryScreen
import ru.dotmark.app.ui.diary.LessonDetailSheet
import ru.dotmark.app.ui.events.EventsScreen
import ru.dotmark.app.ui.grades.GradesScreen
import ru.dotmark.app.ui.mail.MailScreen
import ru.dotmark.app.ui.settings.SettingsScreen
import ru.dotmark.app.ui.textbooks.TextbooksScreen
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.LocalNothingColors
import ru.dotmark.app.worker.GradeCheckWorker
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private enum class MainTab(val title: String, val navLabel: String, val icon: ImageVector) {
    EVENTS("СОБЫТИЯ", "События", Icons.Outlined.AutoAwesome),
    DIARY("ДНЕВНИК", "Дневник", Icons.Outlined.CalendarMonth),
    GRADES("ИТОГИ", "Итоги", Icons.Outlined.Insights),
    MAIL("ПОЧТА", "Почта", Icons.Outlined.Mail),
    TEXTBOOKS("УЧЕБНИКИ", "Книги", Icons.Outlined.Book),
    SETTINGS("НАСТРОЙКИ", "Настройки", Icons.Outlined.Settings)
}

@Composable
fun MainScaffold(
    app: DotMarkApp,
    session: AuthSession,
    settings: AppSettings,
    onLogout: () -> Unit
) {
    val c = LocalNothingColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(MainTab.EVENTS) }
    val textbooks by app.repository.observeTextbooks().collectAsState(initial = emptyList())
    val textbooksBySubject = remember(textbooks) {
        textbooks.groupBy { it.subjectName.trim().lowercase() }
    }

    // Domain states
    var events by remember { mutableStateOf<List<DiaryEvent>>(emptyList()) }
    var eventsFromCache by remember { mutableStateOf(false) }
    var eventsError by remember { mutableStateOf<String?>(null) }
    var eventsLoading by remember { mutableStateOf(false) }

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var loadedWeekStart by remember { mutableStateOf<LocalDate?>(null) }
    var lessons by remember { mutableStateOf<List<LessonItem>>(emptyList()) }
    var lessonsLoading by remember { mutableStateOf(false) }

    var terms by remember { mutableStateOf<List<TermInfo>>(emptyList()) }
    var totals by remember { mutableStateOf<List<SubjectTotal>>(emptyList()) }
    var subjects by remember { mutableStateOf<List<SubjectInfo>>(emptyList()) }
    var gradesLoading by remember { mutableStateOf(false) }
    val loadedPastTerms = remember { mutableSetOf<Int>() }

    var mailBox by remember { mutableStateOf("Inbox") }
    var messages by remember { mutableStateOf<List<MailMessage>>(emptyList()) }
    var announcements by remember { mutableStateOf<List<AnnouncementItem>>(emptyList()) }
    var recipients by remember { mutableStateOf<List<MailRecipient>>(emptyList()) }
    var unreadCount by remember { mutableIntStateOf(0) }
    var mailLoading by remember { mutableStateOf(false) }

    // Long-press homework menu, lesson detail sheet & inline textbook editor
    var homeworkTarget by remember { mutableStateOf<HomeworkTarget?>(null) }
    var openLesson by remember { mutableStateOf<LessonItem?>(null) }
    var openLessonLoading by remember { mutableStateOf(false) }
    var quickTextbookSubject by remember { mutableStateOf<String?>(null) }

    fun showToast(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun openLessonDetail(base: LessonItem) {
        openLesson = base
        if (base.classmeetingId > 0) {
            openLessonLoading = true
            scope.launch {
                val detailed = app.repository.getLessonDetail(base.classmeetingId, base)
                if (openLesson?.classmeetingId == base.classmeetingId) {
                    openLesson = detailed
                }
                openLessonLoading = false
            }
        }
    }

    fun refreshEvents() {
        eventsLoading = true
        scope.launch {
            val res = app.repository.getEvents()
            events = res.data
            eventsFromCache = res.fromCache
            eventsError = res.errorMessage
            eventsLoading = false
        }
    }

    fun refreshLessons(date: LocalDate = selectedDate, force: Boolean = false) {
        val start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        if (!force && start == loadedWeekStart && lessons.isNotEmpty()) return
        lessonsLoading = true
        scope.launch {
            val end = start.plusDays(6)
            val cached = app.repository.getCachedLessons(start, end)
            if (cached.isNotEmpty() && start != loadedWeekStart) {
                lessons = cached
            }
            val res = app.repository.getLessons(start, end, eventsHint = events)
            lessons = res.data
            loadedWeekStart = start
            lessonsLoading = false
        }
    }

    fun refreshGrades(prefetchedEvents: List<DiaryEvent>? = null) {
        gradesLoading = true
        scope.launch {
            val fetchedTerms = app.repository.getTerms()
            val fetchedSubjects = app.repository.getSubjects()
            terms = fetchedTerms
            subjects = fetchedSubjects
            totals = app.repository.getTotals(
                terms = fetchedTerms,
                prefetchedSubjects = fetchedSubjects,
                prefetchedEvents = prefetchedEvents ?: events.takeIf { it.isNotEmpty() }
            ).data
            gradesLoading = false
        }
    }

    fun loadPastTermMarksIfNeeded(term: TermInfo) {
        if (term.isCurrent || term.id in loadedPastTerms) return
        val hasMarks = totals.any { it.termId == term.id && it.marks.isNotEmpty() }
        if (hasMarks) {
            loadedPastTerms.add(term.id)
            return
        }
        loadedPastTerms.add(term.id)
        scope.launch {
            val marksBySubj = app.repository.getMarksForPastTerm(term)
            if (marksBySubj.isNotEmpty()) {
                totals = totals.map { t ->
                    if (t.termId == term.id && t.marks.isEmpty()) {
                        val ms = marksBySubj[t.subjectName.trim().lowercase()].orEmpty()
                        if (ms.isNotEmpty()) {
                            t.copy(marks = ms, averageMark = t.averageMark ?: ru.dotmark.app.domain.GradeCalculator.weightedAverage(ms))
                        } else t
                    } else t
                }
            }
        }
    }

    fun refreshMail(box: String = mailBox) {
        mailLoading = true
        scope.launch {
            messages = app.repository.getMessages(box).data
            announcements = app.repository.getAnnouncements().data
            unreadCount = app.repository.getUnreadCount()
            if (recipients.isEmpty()) {
                recipients = app.repository.getRecipients()
            }
            mailLoading = false
        }
    }

    fun openAttachment(att: AttachmentInfo) {
        scope.launch {
            runCatching {
                val file = app.repository.downloadAttachment(att, File(context.cacheDir, "attachments"))
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val ext = file.extension.lowercase()
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, att.name))
            }.onFailure { e ->
                showToast(e.message ?: "Не удалось открыть вложение")
            }
        }
    }

    fun saveAttachment(att: AttachmentInfo) {
        scope.launch {
            runCatching {
                val file = app.repository.downloadAttachment(att, File(context.cacheDir, "attachments"))
                AttachmentSaver.saveToDownloads(context, file, att.name)
            }.onSuccess { savedPath ->
                showToast("Сохранено: $savedPath")
            }.onFailure { e ->
                showToast(e.message ?: "Не удалось сохранить файл")
            }
        }
    }

    LaunchedEffect(session.isDemoMode, session.accessToken) {
        eventsLoading = true
        if (session.isDemoMode) {
            app.repository.ensureDemoTextbooksSeeded()
        } else if (session.selectedStudentId <= 0) {
            runCatching { app.repository.loadUserContext() }
                .onFailure { e ->
                    eventsError = "Ошибка профиля: ${e.message ?: "проверьте соединение"}"
                    eventsLoading = false
                }
        }
        // Show cached data immediately (all off main thread on Dispatchers.IO!)
        if (app.tokenStorage.current.selectedStudentId > 0 || session.isDemoMode) {
            val start = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val cachedEv = app.repository.getCachedEvents()
            val cachedLe = app.repository.getCachedLessons(start, start.plusDays(6))
            val cachedTe = app.repository.getCachedTerms()
            val cachedSu = app.repository.getCachedSubjects()
            val cachedTo = app.repository.getCachedTotals()
            val cachedMe = app.repository.getCachedMessages(mailBox)
            val cachedAn = app.repository.getCachedAnnouncements()
            if (cachedEv.isNotEmpty()) events = cachedEv
            if (cachedLe.isNotEmpty()) { lessons = cachedLe; loadedWeekStart = start }
            if (cachedTe.isNotEmpty()) terms = cachedTe
            if (cachedSu.isNotEmpty()) subjects = cachedSu
            if (cachedTo.isNotEmpty()) totals = cachedTo
            if (cachedMe.isNotEmpty()) messages = cachedMe
            if (cachedAn.isNotEmpty()) announcements = cachedAn

            refreshEvents()
            refreshLessons(selectedDate, force = true)
            refreshGrades(prefetchedEvents = cachedEv.takeIf { it.isNotEmpty() })
            refreshMail(mailBox)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        containerColor = c.background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = c.surface2,
                    contentColor = c.textPrimary
                )
            }
        },
        topBar = {
            DotHeader(
                title = activeTab.title,
                subtitle = if (session.isDemoMode) "ДЕМО-РЕЖИМ · DOTMARK" else session.selectedServerName.ifBlank { "DOTMARK" },
                trailing = {
                    IconButton(onClick = { activeTab = MainTab.TEXTBOOKS }) {
                        Icon(
                            Icons.Outlined.Book,
                            contentDescription = "Учебники",
                            tint = if (activeTab == MainTab.TEXTBOOKS) c.accentRed else c.textPrimary
                        )
                    }
                    IconButton(onClick = { activeTab = MainTab.SETTINGS }) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = "Настройки",
                            tint = if (activeTab == MainTab.SETTINGS) c.accentRed else c.textPrimary
                        )
                    }
                }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.background(c.background)) {
                HorizontalDivider(color = c.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(MainTab.EVENTS, MainTab.DIARY, MainTab.GRADES, MainTab.MAIL).forEach { tab ->
                        val selected = activeTab == tab
                        Column(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { activeTab = tab }
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.navLabel,
                                    tint = if (selected) c.textPrimary else c.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (tab == MainTab.MAIL && unreadCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .align(Alignment.TopEnd)
                                            .clip(CircleShape)
                                            .background(c.accentRed)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tab.navLabel.uppercase(),
                                fontFamily = DotCyrillicFont,
                                fontWeight = FontWeight.Normal,
                                fontSize = 10.sp,
                                letterSpacing = 1.4.sp,
                                color = if (selected) c.accentRed else c.textSecondary
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (activeTab) {
                MainTab.EVENTS -> EventsScreen(
                    events = events,
                    textbooksBySubject = textbooksBySubject,
                    isRefreshing = eventsLoading,
                    isFromCache = eventsFromCache,
                    errorMessage = eventsError,
                    onRefresh = { refreshEvents() },
                    onEventClick = { ev ->
                        val synthetic = LessonItem(
                            classmeetingId = ev.classmeetingId ?: 0,
                            number = 0,
                            date = ev.date,
                            subjectName = ev.subjectName,
                            marks = if (!ev.markValue.isNullOrBlank()) {
                                listOf(
                                    ru.dotmark.app.data.api.MarkInfo(
                                        value = ev.markValue,
                                        numericValue = ev.markValue.toIntOrNull(),
                                        weight = ev.markWeight,
                                        comment = ev.comment,
                                        assignmentName = ev.text,
                                        assignmentType = ev.title
                                    )
                                )
                            } else emptyList(),
                            homeworks = if (ev.type == ru.dotmark.app.data.api.DiaryEventType.HOMEWORK && ev.text.isNotBlank()) {
                                listOf(
                                    ru.dotmark.app.data.api.HomeworkInfo(
                                        id = ev.assignmentId ?: 0,
                                        text = ev.text,
                                        type = ev.title,
                                        dueDate = ev.date,
                                        attachments = ev.attachments
                                    )
                                )
                            } else emptyList(),
                            attachments = ev.attachments
                        )
                        openLessonDetail(synthetic)
                    },
                    onHomeworkLongPress = { homeworkTarget = it },
                    onOpenAttachment = { openAttachment(it) },
                    onSaveAttachment = { saveAttachment(it) }
                )
                MainTab.DIARY -> DiaryScreen(
                    selectedDate = selectedDate,
                    lessons = lessons,
                    textbooksBySubject = textbooksBySubject,
                    isRefreshing = lessonsLoading,
                    onSelectDate = { d ->
                        selectedDate = d
                        refreshLessons(d, force = false)
                    },
                    onRefresh = { refreshLessons(selectedDate, force = true) },
                    onLessonClick = { openLessonDetail(it) },
                    onHomeworkLongPress = { homeworkTarget = it },
                    onEditTextbook = { quickTextbookSubject = it },
                    onOpenAttachment = { openAttachment(it) },
                    onSaveAttachment = { saveAttachment(it) }
                )
                MainTab.GRADES -> GradesScreen(
                    terms = terms,
                    totals = totals,
                    isRefreshing = gradesLoading,
                    onSelectTerm = { loadPastTermMarksIfNeeded(it) },
                    onRefresh = { refreshGrades() }
                )
                MainTab.MAIL -> MailScreen(
                    currentBox = mailBox,
                    messages = messages,
                    announcements = announcements,
                    recipients = recipients,
                    isRefreshing = mailLoading,
                    onSelectBox = { box ->
                        mailBox = box
                        refreshMail(box)
                    },
                    onRefresh = { refreshMail(mailBox) },
                    onOpenMessage = { msg ->
                        val updated = app.repository.openMessage(msg)
                        messages = messages.map { if (it.id == updated.id) updated else it }
                        updated
                    },
                    onMarkRead = { id ->
                        scope.launch {
                            app.repository.markRead(id)
                            unreadCount = (unreadCount - 1).coerceAtLeast(0)
                            messages = messages.map { if (it.id == id) it.copy(isRead = true) else it }
                        }
                    },
                    onDeleteMessage = { id ->
                        scope.launch {
                            runCatching { app.repository.moveToDeleted(id) }
                                .onSuccess { showToast("Письмо перемещено в Удалённые"); refreshMail(mailBox) }
                                .onFailure { showToast(it.message ?: "Ошибка") }
                        }
                    },
                    onRestoreMessage = { id ->
                        scope.launch {
                            runCatching { app.repository.restoreMessage(id) }
                                .onSuccess { showToast("Письмо восстановлено"); refreshMail(mailBox) }
                                .onFailure { showToast(it.message ?: "Ошибка") }
                        }
                    },
                    onSendMessage = { rid, subj, body ->
                        scope.launch {
                            runCatching { app.repository.sendMessage(rid, subj, body) }
                                .onSuccess { showToast("Письмо отправлено"); refreshMail(mailBox) }
                                .onFailure { showToast(it.message ?: "Ошибка отправки") }
                        }
                    },
                    onOpenAttachment = { openAttachment(it) },
                    onSaveAttachment = { saveAttachment(it) }
                )
                MainTab.TEXTBOOKS -> TextbooksScreen(
                    subjects = subjects,
                    textbooks = textbooks,
                    onSave = { entity ->
                        scope.launch {
                            if (entity.id == 0L) app.repository.textbookDao.insert(entity)
                            else app.repository.textbookDao.update(entity)
                            showToast("Учебник сохранён")
                        }
                    },
                    onDelete = { entity ->
                        scope.launch {
                            app.repository.textbookDao.delete(entity)
                            showToast("Учебник удалён")
                        }
                    }
                )
                MainTab.SETTINGS -> SettingsScreen(
                    session = session,
                    settings = settings,
                    onSaveTemplate = { tpl ->
                        scope.launch {
                            app.settingsStore.setPromptTemplate(tpl)
                            showToast("Шаблон промпта сохранён")
                        }
                    },
                    onSetTheme = { mode: ThemeMode ->
                        scope.launch { app.settingsStore.setThemeMode(mode) }
                    },
                    onSetPin = { pin ->
                        scope.launch {
                            app.settingsStore.setPin(pin)
                            showToast("PIN-код установлен")
                        }
                    },
                    onDisablePin = {
                        scope.launch {
                            app.settingsStore.disablePin()
                            showToast("PIN-код отключён")
                        }
                    },
                    onSetBiometric = { enabled ->
                        scope.launch { app.settingsStore.setBiometricEnabled(enabled) }
                    },
                    onSetNotifications = { enabled, minutes ->
                        scope.launch {
                            app.settingsStore.setNotificationsEnabled(enabled)
                            app.settingsStore.setNotificationInterval(minutes)
                            GradeCheckWorker.schedule(context, enabled, minutes)
                            showToast(if (enabled) "Уведомления включены (каждые $minutes мин)" else "Уведомления выключены")
                        }
                    },
                    onLogout = onLogout
                )
            }
        }
    }

    homeworkTarget?.let { target ->
        val books = textbooksBySubject[target.subject.trim().lowercase()].orEmpty()
        HomeworkActionSheet(
            target = target,
            textbooks = books,
            onDismiss = { homeworkTarget = null },
            onCopyPrompt = { chosen ->
                val prompt = AiPromptBuilder.build(
                    template = settings.promptTemplate,
                    subject = target.subject,
                    homework = target.homeworkText,
                    textbooks = chosen,
                    date = target.date,
                    lessonTopic = target.lessonTopic
                )
                copyToClipboard("ИИ-промпт", prompt)
                showToast("ИИ-промпт скопирован в буфер")
            },
            onSharePrompt = { chosen ->
                val prompt = AiPromptBuilder.build(
                    template = settings.promptTemplate,
                    subject = target.subject,
                    homework = target.homeworkText,
                    textbooks = chosen,
                    date = target.date,
                    lessonTopic = target.lessonTopic
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, prompt)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Отправить в ИИ"))
            },
            onCopyHomework = {
                copyToClipboard("Домашнее задание", target.homeworkText)
                showToast("Текст ДЗ скопирован")
            },
            onEditTextbook = {
                quickTextbookSubject = target.subject
            }
        )
    }

    openLesson?.let { lesson ->
        val books = textbooksBySubject[lesson.subjectName.trim().lowercase()].orEmpty()
        LessonDetailSheet(
            lesson = lesson,
            isLoadingDetail = openLessonLoading,
            textbooks = books,
            onDismiss = { openLesson = null; openLessonLoading = false },
            onEditTextbook = {
                quickTextbookSubject = lesson.subjectName
            },
            onCopyPrompt = { hwText, chosen ->
                val prompt = AiPromptBuilder.build(
                    template = settings.promptTemplate,
                    subject = lesson.subjectName,
                    homework = hwText,
                    textbooks = chosen,
                    date = lesson.date,
                    lessonTopic = lesson.topic
                )
                copyToClipboard("ИИ-промпт", prompt)
                showToast("ИИ-промпт скопирован в буфер")
            },
            onSharePrompt = { hwText, chosen ->
                val prompt = AiPromptBuilder.build(
                    template = settings.promptTemplate,
                    subject = lesson.subjectName,
                    homework = hwText,
                    textbooks = chosen,
                    date = lesson.date,
                    lessonTopic = lesson.topic
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, prompt)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Отправить в ИИ"))
            },
            onOpenAttachment = { openAttachment(it) },
            onSaveAttachment = { saveAttachment(it) }
        )
    }

    quickTextbookSubject?.let { subj ->
        val firstExisting = textbooksBySubject[subj.trim().lowercase()]?.firstOrNull()
        TextbookEditorDialog(
            initialSubject = subj,
            existing = firstExisting,
            onDismiss = { quickTextbookSubject = null },
            onSave = { entity ->
                scope.launch {
                    if (entity.id == 0L) app.repository.textbookDao.insert(entity)
                    else app.repository.textbookDao.update(entity)
                    showToast("Учебник сохранён")
                    quickTextbookSubject = null
                }
            }
        )
    }
}
