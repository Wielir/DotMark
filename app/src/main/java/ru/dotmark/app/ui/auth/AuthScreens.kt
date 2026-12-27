package ru.dotmark.app.ui.auth

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import ru.dotmark.app.data.auth.AuthSession
import ru.dotmark.app.data.auth.IrTechAuthApi
import ru.dotmark.app.data.auth.RegionEndpoint
import ru.dotmark.app.ui.components.DotHeader
import ru.dotmark.app.ui.components.NothingCard
import ru.dotmark.app.ui.theme.DotCyrillicFont
import ru.dotmark.app.ui.theme.LocalNothingColors

@Composable
fun RegionSelectScreen(
    authApi: IrTechAuthApi,
    onRegionSelected: (RegionEndpoint) -> Unit,
    onManualTokenAuth: (RegionEndpoint, String) -> Unit,
    onDemoMode: () -> Unit
) {
    val c = LocalNothingColors.current
    val scope = rememberCoroutineScope()
    var endpoints by remember { mutableStateOf<List<RegionEndpoint>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var showTokenDialog by remember { mutableStateOf(false) }

    fun load() {
        loading = true
        error = null
        scope.launch {
            runCatching { authApi.getEndPoints() }
                .onSuccess { list ->
                    endpoints = list.filter { !it.unavailable }.sortedBy { it.name }
                    loading = false
                }
                .onFailure { e ->
                    error = e.message ?: "Ошибка сети"
                    loading = false
                }
        }
    }

    LaunchedEffect(Unit) { load() }

    val filtered = remember(endpoints, query) {
        if (query.isBlank()) endpoints
        else endpoints.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.url.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 6.dp)
    ) {
        DotHeader(
            title = "DOTMARK",
            subtitle = "Выберите регион электронного дневника",
            trailing = {
                IconButton(onClick = { load() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Обновить", tint = c.textPrimary)
                }
            }
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Поиск региона...", color = c.textSecondary) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = c.textSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.textPrimary,
                unfocusedBorderColor = c.border,
                focusedContainerColor = c.surface1,
                unfocusedContainerColor = c.surface1,
                focusedTextColor = c.textPrimary,
                unfocusedTextColor = c.textPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(12.dp))

        Box(modifier = Modifier.weight(1f)) {
            when {
                loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = c.accentRed, strokeWidth = 2.dp)
                        Spacer(Modifier.height(12.dp))
                        Text("ЗАГРУЗКА СЕРВЕРОВ IR-TECH...", style = MaterialTheme.typography.labelSmall)
                    }
                }
                error != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("НЕТ СВЯЗИ", style = MaterialTheme.typography.titleLarge, color = c.accentRed)
                        Spacer(Modifier.height(8.dp))
                        Text(error.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { load() },
                            colors = ButtonDefaults.buttonColors(containerColor = c.textPrimary, contentColor = c.background)
                        ) {
                            Text("ПОВТОРИТЬ", fontFamily = DotCyrillicFont, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 16.dp,
                            vertical = 4.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.serverId.ifBlank { it.url } }) { ep ->
                            NothingCard(
                                modifier = Modifier.clickable { onRegionSelected(ep) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(ep.name, style = MaterialTheme.typography.titleMedium)
                                            if (ep.demo) {
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    "DEMO",
                                                    fontFamily = DotCyrillicFont,
                                                    fontSize = 11.sp,
                                                    color = c.accentRed
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            IrTechAuthApi.stripMobileApiSuffix(ep.url),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Icon(
                                        Icons.Outlined.ChevronRight,
                                        contentDescription = null,
                                        tint = c.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface1)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showTokenDialog = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = endpoints.isNotEmpty(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp), tint = c.textPrimary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "ВОЙТИ ПО ТОКЕНУ (ЗАПАСНОЙ)",
                    fontFamily = DotCyrillicFont,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary
                )
            }
            Button(
                onClick = onDemoMode,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.accentRed, contentColor = Color.White)
            ) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "ОТКРЫТЬ ДЕМО-РЕЖИМ",
                    fontFamily = DotCyrillicFont,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showTokenDialog) {
        ManualTokenDialog(
            endpoints = endpoints,
            onDismiss = { showTokenDialog = false },
            onSubmit = { ep, token ->
                showTokenDialog = false
                onManualTokenAuth(ep, token)
            }
        )
    }
}

@Composable
private fun ManualTokenDialog(
    endpoints: List<RegionEndpoint>,
    onDismiss: () -> Unit,
    onSubmit: (RegionEndpoint, String) -> Unit
) {
    val c = LocalNothingColors.current
    var selected by remember { mutableStateOf(endpoints.firstOrNull()) }
    var token by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        NothingCard {
            Text("ВХОД ПО BEARER-ТОКЕНУ", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                "Регион: ${selected?.name ?: "не выбран"}",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("Access token") },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(modifier = Modifier.height(120.dp)) {
                items(endpoints.take(15)) { ep ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = ep }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (selected?.serverId == ep.serverId) c.accentRed else c.border)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(ep.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("ОТМЕНА", fontFamily = DotCyrillicFont, color = c.textSecondary)
                }
                TextButton(
                    enabled = selected != null && token.isNotBlank(),
                    onClick = { onSubmit(selected!!, token.trim()) }
                ) {
                    Text("ВОЙТИ", fontFamily = DotCyrillicFont, fontWeight = FontWeight.Bold, color = c.accentRed)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AuthWebViewScreen(
    endpoint: RegionEndpoint,
    authApi: IrTechAuthApi,
    pendingDeeplinkPin: String?,
    onDeeplinkConsumed: () -> Unit,
    onBack: () -> Unit,
    onSuccess: (AuthSession) -> Unit
) {
    val c = LocalNothingColors.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableIntStateOf(0) }
    var exchanging by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun handlePin(pin: String) {
        if (exchanging) return
        exchanging = true
        errorMsg = null
        scope.launch {
            runCatching {
                val tokens = authApi.exchangePin(pin)
                val session = AuthSession(
                    accessToken = tokens.access_token,
                    refreshToken = tokens.refresh_token.orEmpty(),
                    expiresAtMillis = System.currentTimeMillis() + tokens.expires_in * 1000L,
                    selectedServerId = endpoint.serverId,
                    selectedServerName = endpoint.name,
                    selectedServerUrl = endpoint.url,
                    moduleEvents = endpoint.moduleEvents,
                    modulePeriodEvents = endpoint.modulePeriodEvents
                )
                session
            }.onSuccess { onSuccess(it) }
                .onFailure { e ->
                    exchanging = false
                    errorMsg = e.message ?: "Ошибка обмена токена"
                }
        }
    }

    LaunchedEffect(pendingDeeplinkPin) {
        if (!pendingDeeplinkPin.isNullOrBlank()) {
            onDeeplinkConsumed()
            handlePin(pendingDeeplinkPin)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface1)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад", tint = c.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("АВТОРИЗАЦИЯ", style = MaterialTheme.typography.titleLarge)
                Text(endpoint.name, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = c.accentRed,
                trackColor = c.surface2
            )
        }

        if (errorMsg != null) {
            Text(
                text = errorMsg.orEmpty(),
                color = c.accentRed,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.surface2)
                    .padding(12.dp)
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            if (exchanging) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = c.accentRed)
                    Spacer(Modifier.height(12.dp))
                    Text("ЗАВЕРШАЕМ ВХОД...", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                val loginUrl = remember(endpoint.url) { IrTechAuthApi.buildLoginUrl(endpoint.url) }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                private fun interceptAuthUrl(url: String): Boolean {
                                    val parsed = IrTechAuthApi.extractPinFromDeeplink(url)
                                    if (parsed != null) {
                                        handlePin(parsed.pin)
                                        return true
                                    }
                                    if (url.startsWith("irtech://", ignoreCase = true) ||
                                        url.startsWith("mobile-app://", ignoreCase = true)
                                    ) {
                                        return true
                                    }
                                    return false
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    return interceptAuthUrl(request?.url?.toString().orEmpty())
                                }

                                @Deprecated("Deprecated in Java")
                                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                    return interceptAuthUrl(url.orEmpty())
                                }

                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: android.graphics.Bitmap?
                                ) {
                                    if (interceptAuthUrl(url.orEmpty())) {
                                        view?.stopLoading()
                                        return
                                    }
                                    super.onPageStarted(view, url, favicon)
                                }
                            }
                            loadUrl(loginUrl)
                        }
                    }
                )
            }
        }
    }
}
