package ru.dotmark.app.ui.textbooks

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dotmark.app.data.api.SubjectInfo
import ru.dotmark.app.data.local.TextbookEntity
import ru.dotmark.app.ui.components.NothingCard
import ru.dotmark.app.ui.components.TextbookEditorDialog
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.LocalNothingColors

@Composable
fun TextbooksScreen(
    subjects: List<SubjectInfo>,
    textbooks: List<TextbookEntity>,
    onSave: (TextbookEntity) -> Unit,
    onDelete: (TextbookEntity) -> Unit
) {
    val c = LocalNothingColors.current
    var editingSubject by remember { mutableStateOf<String?>(null) }
    var editingBook by remember { mutableStateOf<TextbookEntity?>(null) }

    val allSubjects = remember(subjects, textbooks) {
        val fromApi = subjects.map { it.name }
        val fromBooks = textbooks.map { it.subjectName }
        (fromApi + fromBooks).distinctBy { it.trim().lowercase() }.sorted()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Привяжи один или несколько учебников к каждому предмету.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { editingBook = null; editingSubject = "" }) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = c.accentRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("СВОЙ", fontFamily = DotCyrillicFont, fontWeight = FontWeight.Bold, color = c.accentRed)
                }
            }
        }

        items(allSubjects, key = { it.lowercase() }) { subjectName ->
            val books = textbooks.filter { it.subjectName.equals(subjectName, ignoreCase = true) }
            NothingCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = subjectName.uppercase(),
                        fontFamily = DotCyrillicFont,
                        fontWeight = FontWeight.Normal,
                        fontSize = 15.sp,
                        letterSpacing = 1.4.sp,
                        color = c.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { editingBook = null; editingSubject = subjectName }) {
                        Icon(Icons.Outlined.Add, contentDescription = "Добавить учебник", tint = c.accentRed)
                    }
                }
                if (books.isEmpty()) {
                    Text("Учебники не добавлены", style = MaterialTheme.typography.bodyMedium)
                } else {
                    books.forEach { book ->
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(book.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                val details = listOf(book.author, book.gradeOrEdition, book.notes)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (details.isNotBlank()) {
                                    Text(details, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (book.enabledByDefault) {
                                    Text("по умолчанию в ИИ-промпте", fontSize = 11.sp, color = c.accentRed)
                                }
                            }
                            IconButton(onClick = { editingBook = book; editingSubject = book.subjectName }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Изменить", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDelete(book) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Удалить", tint = c.accentRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    editingSubject?.let { subj ->
        TextbookEditorDialog(
            initialSubject = subj,
            existing = editingBook,
            onDismiss = { editingSubject = null; editingBook = null },
            onSave = {
                onSave(it)
                editingSubject = null
                editingBook = null
            }
        )
    }
}
