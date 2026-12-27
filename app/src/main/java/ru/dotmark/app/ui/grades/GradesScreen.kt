package ru.dotmark.app.ui.grades

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dotmark.app.data.api.SubjectTotal
import ru.dotmark.app.data.api.TermInfo
import ru.dotmark.app.domain.GradeCalculator
import ru.dotmark.app.ui.components.GradeBadge
import ru.dotmark.app.ui.components.NothingCard
import ru.dotmark.app.ui.components.NothingChip
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.DotNumericFont
import ru.dotmark.app.ui.theme.LocalNothingColors
import ru.dotmark.app.ui.theme.colorForMark
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GradesScreen(
    terms: List<TermInfo>,
    totals: List<SubjectTotal>,
    isRefreshing: Boolean,
    onSelectTerm: (TermInfo) -> Unit,
    onRefresh: () -> Unit
) {
    val c = LocalNothingColors.current
    var selectedTermId by remember(terms) {
        mutableIntStateOf(terms.firstOrNull { it.isCurrent }?.id ?: terms.firstOrNull()?.id ?: 0)
    }
    var expandedSubjectId by remember { mutableStateOf<Int?>(null) }

    // Strict per-term filtering: NEVER glue grades from different quarters together!
    val filtered = remember(totals, selectedTermId) {
        if (selectedTermId > 0) totals.filter { it.termId == selectedTermId } else totals
    }

    val overallAvg = remember(filtered) {
        val avgs = filtered.mapNotNull { it.averageMark ?: GradeCalculator.weightedAverage(it.marks) }
        if (avgs.isEmpty()) null else avgs.average()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (terms.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(terms, key = { it.id }) { term ->
                    NothingChip(
                        text = term.name,
                        selected = term.id == selectedTermId,
                        onClick = {
                            selectedTermId = term.id
                            onSelectTerm(term)
                        }
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "hero") {
                    NothingCard(borderColor = c.border) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "СРЕДНИЙ БАЛЛ",
                                    fontFamily = DotCyrillicFont,
                                    fontSize = 13.sp,
                                    letterSpacing = 1.2.sp,
                                    color = c.textSecondary
                                )
                                Text(
                                    text = "Предметов: ${filtered.size}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Text(
                                text = overallAvg?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                fontFamily = DotNumericFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 42.sp,
                                color = overallAvg?.let { c.colorForMark(Math.round(it).toString()) } ?: c.textPrimary
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "empty_term") {
                        NothingCard {
                            Text(
                                text = "В этой четверти оценок пока нет",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        filtered,
                        key = { idx, it -> "${it.subjectId}_${it.termId}_$idx" },
                        contentType = { _, _ -> "subject_total" }
                    ) { _, item ->
                    val avg = item.averageMark ?: GradeCalculator.weightedAverage(item.marks)
                    val expanded = expandedSubjectId == item.subjectId
                    val targets = remember(item.marks) { GradeCalculator.recommendedTargets(item.marks) }

                    NothingCard(
                        modifier = Modifier.clickable {
                            expandedSubjectId = if (expanded) null else item.subjectId
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.subjectName, style = MaterialTheme.typography.titleMedium)
                                if (item.classAverage != null) {
                                    Text(
                                        text = "Средний по классу: ${String.format(Locale.US, "%.2f", item.classAverage)}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            Text(
                                text = avg?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                fontFamily = DotNumericFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = avg?.let { c.colorForMark(Math.round(it).toString()) } ?: c.textSecondary
                            )
                            val showFinal = item.finalMark?.takeIf { fm ->
                                fm.toIntOrNull() in 1..5 || fm in setOf("Осв", "Зач", "Незач", "н/а", "н/о", "н/п")
                            }
                            if (!showFinal.isNullOrBlank()) {
                                Spacer(Modifier.width(10.dp))
                                GradeBadge(value = showFinal, size = 36.dp)
                            }
                        }

                        if (item.marks.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item.marks.forEach { m ->
                                    GradeBadge(value = m.value, weight = m.weight, size = 32.dp)
                                }
                            }
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                if (targets.isNotEmpty()) {
                                    Text(
                                        text = "КАК ПОДНЯТЬ СРЕДНИЙ",
                                        fontFamily = DotCyrillicFont,
                                        fontSize = 11.sp,
                                        letterSpacing = 1.sp,
                                        color = c.accentRed
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    targets.forEach { (target, count) ->
                                        Text(
                                            text = "До ${String.format(Locale.US, "%.2f", target)} нужно подряд пятёрок: $count",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = c.textPrimary
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Отличный результат! Оценки уже на максимуме.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}
