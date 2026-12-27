package ru.dotmark.app.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dotmark.app.data.auth.AuthSession
import ru.dotmark.app.data.local.AppSettings
import ru.dotmark.app.data.local.ThemeMode
import ru.dotmark.app.domain.AiPromptBuilder
import ru.dotmark.app.ui.components.NothingCard
import ru.dotmark.app.ui.components.NothingChip
import ru.dotmark.app.ui.lock.SetPinDialog
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.LocalNothingColors
import ru.dotmark.app.worker.GradeCheckWorker

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    session: AuthSession,
    settings: AppSettings,
    onSaveTemplate: (String) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetNotifications: (Boolean, Int) -> Unit,
    onLogout: () -> Unit
) {
    val c = LocalNothingColors.current
    val context = LocalContext.current
    var draftTemplate by remember(settings.promptTemplate) { mutableStateOf(settings.promptTemplate) }
    var showPinDialog by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSetNotifications(true, settings.notificationIntervalMinutes)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // AI Prompt template
        item {
            NothingCard {
                Text("ШАБЛОН ИИ-ПРОМПТА", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("{subject}", "{textbooks}", "{homework}", "{date}").forEach { tag ->
                        NothingChip(
                            text = tag,
                            selected = false,
                            onClick = { draftTemplate += " $tag" }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draftTemplate,
                    onValueChange = { draftTemplate = it },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = {
                        draftTemplate = AiPromptBuilder.DEFAULT_TEMPLATE
                        onSaveTemplate(AiPromptBuilder.DEFAULT_TEMPLATE)
                    }) {
                        Text("СБРОСИТЬ", fontFamily = DotCyrillicFont, color = c.textSecondary)
                    }
                    Button(
                        onClick = { onSaveTemplate(draftTemplate) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accentRed, contentColor = Color.White)
                    ) {
                        Text("СОХРАНИТЬ", fontFamily = DotCyrillicFont, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Security
        item {
            NothingCard {
                Text("БЕЗОПАСНОСТЬ", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PIN-код при входе", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (settings.pinEnabled) "Включён (4 цифры)" else "Выключен",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Switch(
                        checked = settings.pinEnabled,
                        onCheckedChange = { want ->
                            if (want) showPinDialog = true else onDisablePin()
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accentRed)
                    )
                }
                if (settings.pinEnabled) {
                    TextButton(onClick = { showPinDialog = true }) {
                        Text("ИЗМЕНИТЬ PIN", fontFamily = DotCyrillicFont, color = c.accentRed)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Вход по биометрии", style = MaterialTheme.typography.bodyLarge)
                            Text("Отпечаток пальца / лицо", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = settings.biometricEnabled,
                            onCheckedChange = onSetBiometric,
                            colors = SwitchDefaults.colors(checkedTrackColor = c.accentRed)
                        )
                    }
                }
            }
        }

        // Notifications
        item {
            NothingCard {
                Text("УВЕДОМЛЕНИЯ", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Фоновая проверка оценок и ДЗ", style = MaterialTheme.typography.bodyLarge)
                        Text("Через WorkManager", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSetNotifications(enable, settings.notificationIntervalMinutes)
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accentRed)
                    )
                }
                if (settings.notificationsEnabled) {
                    Spacer(Modifier.height(8.dp))
                    Text("ИНТЕРВАЛ ПРОВЕРКИ", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 60).forEach { min ->
                            NothingChip(
                                text = "$min мин",
                                selected = settings.notificationIntervalMinutes == min,
                                onClick = { onSetNotifications(true, min) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { GradeCheckWorker.runNow(context) }) {
                        Text("ПРОВЕРИТЬ СЕЙЧАС", fontFamily = DotCyrillicFont, color = c.textPrimary)
                    }
                }
            }
        }

        // Theme
        item {
            NothingCard {
                Text("ТЕМА ОФОРМЛЕНИЯ", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NothingChip("OLED", settings.themeMode == ThemeMode.DARK, { onSetTheme(ThemeMode.DARK) })
                    NothingChip("Светлая", settings.themeMode == ThemeMode.LIGHT, { onSetTheme(ThemeMode.LIGHT) })
                    NothingChip("Система", settings.themeMode == ThemeMode.SYSTEM, { onSetTheme(ThemeMode.SYSTEM) })
                }
            }
        }

        // Account
        item {
            NothingCard {
                Text("АККАУНТ", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (session.isDemoMode) "Режим: ДЕМО-ДАННЫЕ" else "Регион: ${session.selectedServerName}",
                    style = MaterialTheme.typography.bodyLarge
                )
                if (session.selectedStudentName.isNotBlank()) {
                    Text("Ученик: ${session.selectedStudentName}", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onLogout,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (session.isDemoMode) "ВЫЙТИ ИЗ ДЕМО И ВОЙТИ В ШКОЛУ" else "ВЫЙТИ ИЗ АККАУНТА",
                        fontFamily = DotCyrillicFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = c.accentRed
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showPinDialog) {
        SetPinDialog(
            onDismiss = { showPinDialog = false },
            onConfirm = {
                onSetPin(it)
                showPinDialog = false
            }
        )
    }
}
