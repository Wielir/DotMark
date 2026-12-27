package ru.dotmark.app.ui.events

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dotmark.app.data.api.AttachmentInfo
import ru.dotmark.app.data.api.DiaryEvent
import ru.dotmark.app.data.api.DiaryEventType
import ru.dotmark.app.data.local.TextbookEntity
import ru.dotmark.app.ui.components.AttachmentRow
import ru.dotmark.app.ui.components.GradeBadge
import ru.dotmark.app.ui.components.HomeworkTarget
import ru.dotmark.app.ui.components.NothingCard
import ru.dotmark.app.ui.components.NothingChip
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.LocalNothingColors
import java.time.LocalDate

data class EventsFilterState(
    val showHomework: Boolean = true,
    val showGrades: Boolean = true,
    val showTermTotals: Boolean = true,
    val showYearTotals: Boolean = true,
    val periodDays: Int? = null,
    val sortDescending: Boolean = true,
    val selectedSubjects: Set<String> = emptySet(),
    val hideEmptyPlaceholders: Boolean = false
) {
    val hasAdvancedFilter: Boolean
        get() = !showHomework || !showGrades || !showTermTotals || !showYearTotals ||
            periodDays != null || !sortDescending || selectedSubjects.isNotEmpty() || hideEmptyPlaceholders
}

object EventsFilterEngine {
    fun apply(
        events: List<DiaryEvent>,
        filter: EventsFilterState,
        today: LocalDate = LocalDate.now()
    ): List<DiaryEvent> {
        val minDate = filter.periodDays?.let { today.minusDays(it.toLong()).toString() }
        val lowerSubjects = filter.selectedSubjects.map { it.trim().lowercase() }.toSet()

        val list = events.filter { ev ->
            val typeOk = when (ev.type) {
                DiaryEventType.HOMEWORK -> filter.showHomework
                DiaryEventType.GRADE -> filter.showGrades
                DiaryEventType.TERM_TOTAL -> filter.showTermTotals
                DiaryEventType.YEAR_TOTAL -> filter.showYearTotals
            }
            if (!typeOk) return@filter false

            if (minDate != null && ev.date.length >= 10 && ev.date.take(10) < minDate) {
                return@filter false
            }

            if (lowerSubjects.isNotEmpty() && ev.subjectName.trim().lowercase() !in lowerSubjects) {
                return@filter false
            }

            if (filter.hideEmptyPlaceholders && ev.type == DiaryEventType.HOMEWORK) {
                val t = ev.text.trim()
                if (t.isBlank() || t.equals("---Не указана---", ignoreCase = true) || t.equals("не задано", ignoreCase = true)) {
                    return@filter false
                }
            }
            true
        }

        return if (filter.sortDescending) {
            list.sortedByDescending { it.date }
        } else {
            list.sortedBy { it.date }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EventsScreen(
    events: List<DiaryEvent>,
    textbooksBySubject: Map<String, List<TextbookEntity>>,
    isRefreshing: Boolean,
    isFromCache: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onEventClick: (DiaryEvent) -> Unit,
    onHomeworkLongPress: (HomeworkTarget) -> Unit,
    onOpenAttachment: (AttachmentInfo) -> Unit,
    onSaveAttachment: (AttachmentInfo) -> Unit
) {
    val c = LocalNothingColors.current
    val haptic = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }
    var filter by remember { mutableStateOf(EventsFilterState()) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val availableSubjects = remember(events) {
        events.map { it.subjectName.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sorted()
    }

    val filtered = remember(events, filter, today) {
        EventsFilterEngine.apply(events, filter, today)
    }

    val isAllQuick = filter.showHomework && filter.showGrades && filter.showTermTotals && filter.showYearTotals
    val isHwQuick = filter.showHomework && !filter.showGrades && !filter.showTermTotals && !filter.showYearTotals
    val isGradesQuick = !filter.showHomework && filter.showGrades

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NothingChip(
                    text = "Все",
                    selected = isAllQuick,
                    onClick = {
                        filter = filter.copy(
                            showHomework = true,
                            showGrades = true,
                            showTermTotals = true,
                            showYearTotals = true
                        )
                    }
                )
                NothingChip(
                    text = "ДЗ",
                    selected = isHwQuick,
                    onClick = {
                        filter = filter.copy(
                            showHomework = true,
                            showGrades = false,
                            showTermTotals = false,
                            showYearTotals = false
                        )
                    }
                )
                NothingChip(
                    text = "Оценки",
                    selected = isGradesQuick,
                    onClick = {
                        filter = filter.copy(
                            showHomework = false,
                            showGrades = true,
                            showTermTotals = true,
                            showYearTotals = true
                        )
                    }
                )
            }

            // Advanced events filter button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (filter.hasAdvancedFilter) c.surface2 else c.surface1)
                    .border(
                        1.dp,
                        if (filter.hasAdvancedFilter) c.accentRed else c.border,
                        RoundedCornerShape(50)
                    )
                    .clickable { showFilterSheet = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Tune,
                        contentDescription = "Фильтр событий",
                        tint = if (filter.hasAdvancedFilter) c.accentRed else c.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    if (filter.hasAdvancedFilter) {
                        Spacer(Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(c.accentRed)
                        )
                    }
                }
            }
        }

        if (isFromCache || !errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage?.let { "Офлайн-кэш · $it" } ?: "Показаны сохранённые данные",
                style = MaterialTheme.typography.bodyMedium,
                color = c.accentRed,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing && events.isNotEmpty(),
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isRefreshing) {
                        CircularProgressIndicator(color = c.accentRed, strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = "НЕТ СОБЫТИЙ",
                            fontFamily = DotCyrillicFont,
                            fontSize = 18.sp,
                            letterSpacing = 2.sp,
                            color = c.textSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        filtered,
                        key = { it.key },
                        contentType = { it.type }
                    ) { event ->
                        val books = textbooksBySubject[event.subjectName.trim().lowercase()].orEmpty()
                        val isHw = event.type == DiaryEventType.HOMEWORK

                        val cardModifier = Modifier.combinedClickable(
                            onClick = { onEventClick(event) },
                            onLongClick = if (isHw) {
                                {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onHomeworkLongPress(
                                        HomeworkTarget(
                                            subject = event.subjectName,
                                            homeworkText = event.text,
                                            date = event.date
                                        )
                                    )
                                }
                            } else null
                        )

                        NothingCard(modifier = cardModifier) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = event.subjectName.uppercase(),
                                            fontFamily = DotCyrillicFont,
                                            fontWeight = FontWeight.Normal,
                                            fontSize = 14.sp,
                                            letterSpacing = 1.4.sp,
                                            color = c.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = event.date,
                                            fontFamily = DotCyrillicFont,
                                            fontSize = 11.sp,
                                            letterSpacing = 1.2.sp,
                                            color = c.textSecondary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isHw) c.accentRed else c.textSecondary
                                    )
                                    if (event.text.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = event.text,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                    }
                                    if (event.comment.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Комментарий: ${event.comment}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    if (event.attachments.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        event.attachments.forEachIndexed { idx, att ->
                                            if (idx > 0) Spacer(Modifier.height(6.dp))
                                            AttachmentRow(
                                                attachment = att,
                                                onOpen = { onOpenAttachment(att) },
                                                onSave = { onSaveAttachment(att) }
                                            )
                                        }
                                    }
                                    if (isHw) {
                                        Spacer(Modifier.height(10.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(c.surface2)
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Book,
                                                    contentDescription = null,
                                                    tint = if (books.isNotEmpty()) c.textPrimary else c.textSecondary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = if (books.isEmpty()) "Учебник не задан" else books.first().title.take(22) + if (books.size > 1) " +${books.size - 1}" else "",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontSize = 11.sp,
                                                    color = if (books.isNotEmpty()) c.textPrimary else c.textSecondary
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Outlined.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = c.accentRed,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "Зажми ДЗ",
                                                    fontFamily = DotCyrillicFont,
                                                    fontSize = 11.sp,
                                                    color = c.accentRed
                                                )
                                            }
                                        }
                                    }
                                }
                                if (!event.markValue.isNullOrBlank()) {
                                    Spacer(Modifier.width(12.dp))
                                    GradeBadge(value = event.markValue, weight = event.markWeight)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }

    if (showFilterSheet) {
        EventsFilterSheet(
            initial = filter,
            availableSubjects = availableSubjects,
            onDismiss = { showFilterSheet = false },
            onApply = { next ->
                filter = next
                showFilterSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EventsFilterSheet(
    initial: EventsFilterState,
    availableSubjects: List<String>,
    onDismiss: () -> Unit,
    onApply: (EventsFilterState) -> Unit
) {
    val c = LocalNothingColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(initial) { mutableStateOf(initial) }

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
            Text(
                text = "ФИЛЬТР СОБЫТИЙ",
                fontFamily = DotCyrillicFont,
                fontSize = 22.sp,
                letterSpacing = 1.6.sp,
                color = c.textPrimary
            )
            Spacer(Modifier.height(16.dp))

            Text("ТИПЫ СОБЫТИЙ", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NothingChip("ДЗ", draft.showHomework, { draft = draft.copy(showHomework = !draft.showHomework) })
                NothingChip("Оценки", draft.showGrades, { draft = draft.copy(showGrades = !draft.showGrades) })
                NothingChip("Итоги", draft.showTermTotals, { draft = draft.copy(showTermTotals = !draft.showTermTotals) })
                NothingChip("Годовые", draft.showYearTotals, { draft = draft.copy(showYearTotals = !draft.showYearTotals) })
            }

            Spacer(Modifier.height(16.dp))
            Text("ПЕРИОД", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(7 to "7 дней", 14 to "14 дней", 30 to "30 дней", null to "Вся четверть").forEach { (days, label) ->
                    NothingChip(label, draft.periodDays == days, { draft = draft.copy(periodDays = days) })
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("СОРТИРОВКА", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NothingChip("Новые", draft.sortDescending, { draft = draft.copy(sortDescending = true) })
                NothingChip("Старые", !draft.sortDescending, { draft = draft.copy(sortDescending = false) })
            }

            if (availableSubjects.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("ПРЕДМЕТЫ", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NothingChip(
                        "Все предметы",
                        draft.selectedSubjects.isEmpty(),
                        { draft = draft.copy(selectedSubjects = emptySet()) }
                    )
                    availableSubjects.forEach { subj ->
                        val active = subj in draft.selectedSubjects
                        NothingChip(
                            subj.take(22),
                            active,
                            {
                                val next = if (active) draft.selectedSubjects - subj else draft.selectedSubjects + subj
                                draft = draft.copy(selectedSubjects = next)
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = c.border)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Скрыть пустые ДЗ", style = MaterialTheme.typography.bodyLarge)
                    Text("Убрать «---Не указана---»", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = draft.hideEmptyPlaceholders,
                    onCheckedChange = { draft = draft.copy(hideEmptyPlaceholders = it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = c.accentRed)
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { draft = EventsFilterState() }) {
                    Text("СБРОСИТЬ", fontFamily = DotCyrillicFont, color = c.textSecondary)
                }
                Button(
                    onClick = { onApply(draft) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accentRed, contentColor = Color.White)
                ) {
                    Text("ПРИМЕНИТЬ", fontFamily = DotCyrillicFont, fontWeight = FontWeight.Normal)
                }
            }
        }
    }
}
