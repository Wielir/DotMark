package ru.dotmark.app.ui.lock

import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import ru.dotmark.app.domain.PinHasher
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.DotNumericFont
import ru.dotmark.app.ui.theme.LocalNothingColors

@Composable
fun LockScreen(
    pinHash: String,
    pinSalt: String,
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit
) {
    val c = LocalNothingColors.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    fun triggerBiometric() {
        val activity = context as? FragmentActivity ?: return
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Вход в DotMark")
            .setSubtitle("Подтвердите личность")
            .setNegativeButtonText("Ввести PIN")
            .build()
        runCatching { prompt.authenticate(info) }
    }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled) triggerBiometric()
    }

    fun onDigit(d: String) {
        if (entered.length >= 4) return
        error = false
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        entered += d
        if (entered.length == 4) {
            if (PinHasher.verify(entered, pinSalt, pinHash)) {
                onUnlocked()
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                error = true
                entered = ""
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "DOTMARK",
            fontFamily = DotNumericFont,
            fontWeight = FontWeight.Bold,
            fontSize = 36.sp,
            color = c.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (error) "НЕВЕРНЫЙ PIN" else "ВВЕДИТЕ PIN-КОД",
            fontFamily = DotCyrillicFont,
            fontSize = 14.sp,
            letterSpacing = 1.5.sp,
            color = if (error) c.accentRed else c.textSecondary
        )
        Spacer(Modifier.height(28.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(4) { idx ->
                val filled = idx < entered.length
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                error -> c.accentRed
                                filled -> c.textPrimary
                                else -> c.background
                            }
                        )
                        .border(1.5.dp, if (error) c.accentRed else c.border, CircleShape)
                )
            }
        }

        Spacer(Modifier.height(44.dp))

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf(if (biometricEnabled) "BIO" else "", "0", "DEL")
        )

        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    row.forEach { key ->
                        when (key) {
                            "" -> Spacer(Modifier.size(72.dp))
                            "BIO" -> Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, c.border, CircleShape)
                                    .clickable { triggerBiometric() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Fingerprint,
                                    contentDescription = "Биометрия",
                                    tint = c.accentRed,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            "DEL" -> Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, c.border, CircleShape)
                                    .clickable {
                                        if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = "Удалить",
                                    tint = c.textPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            else -> Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(c.surface1)
                                    .border(1.dp, c.border, CircleShape)
                                    .clickable { onDigit(key) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key,
                                    fontFamily = DotNumericFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp,
                                    color = c.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SetPinDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val c = LocalNothingColors.current
    var pin by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        ru.dotmark.app.ui.components.NothingCard {
            Text("НОВЫЙ PIN (4 ЦИФРЫ)", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                singleLine = true,
                label = { Text("4 цифры") },
                modifier = Modifier
                    .height(64.dp)
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.End) {
                androidx.compose.material3.TextButton(onClick = onDismiss) {
                    Text("ОТМЕНА", fontFamily = DotCyrillicFont, color = c.textSecondary)
                }
                androidx.compose.material3.TextButton(
                    enabled = pin.length == 4,
                    onClick = { onConfirm(pin) }
                ) {
                    Text(
                        "УСТАНОВИТЬ",
                        fontFamily = DotCyrillicFont,
                        fontWeight = FontWeight.Bold,
                        color = if (pin.length == 4) c.accentRed else c.textSecondary
                    )
                }
            }
        }
    }
}
