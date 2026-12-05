package ru.bereza.megakart.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.bereza.megakart.BuildConfig
import ru.bereza.megakart.backup.CloudVersion
import ru.bereza.megakart.backup.RestoreMode
import ru.bereza.megakart.backup.YandexOAuth
import ru.bereza.megakart.ui.theme.SuccessGreen
import ru.bereza.megakart.ui.components.AppBackground
import ru.bereza.megakart.ui.components.GlassSurface
import ru.bereza.megakart.ui.vm.BackupState
import ru.bereza.megakart.util.Format

/**
 * Резервное копирование в личный Яндекс.Диск: подключение, ручное и
 * автоматическое копирование, список версий и восстановление.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    state: BackupState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onConnectToken: (String) -> Unit,
    onConnectCode: (String, String) -> Unit,
    onDisconnect: () -> Unit,
    onBackupNow: () -> Unit,
    onRestore: (CloudVersion, String, RestoreMode) -> Unit,
    onDeleteVersion: (CloudVersion) -> Unit,
    onDeleteAll: () -> Unit,
    onAutoBackup: (Boolean) -> Unit,
    onExportFile: (Uri) -> Unit,
    onExportOpenZip: (Uri) -> Unit = {},
    onImportFile: (Uri, String, RestoreMode) -> Unit,
    onClearMessages: () -> Unit,
    bottomBar: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    var showConnect by remember { mutableStateOf(false) }
    var showWebAuth by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var restoreTarget by remember { mutableStateOf<CloudVersion?>(null) }
    var restoreMode by remember { mutableStateOf(RestoreMode.MERGE) }
    var restoreCode by remember { mutableStateOf("") }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var showReport by remember(state.report) { mutableStateOf(state.report != null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> uri?.let(onExportFile) }

    val openZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(onExportOpenZip) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
        }
    }

    val clientId = BuildConfig.YANDEX_CLIENT_ID

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
        bottomBar = bottomBar,
        topBar = {
            TopAppBar(
                title = { Text("Резервное копирование", fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Обновить")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            // Сообщения всегда на виду, независимо от прокрутки списка.
            state.message?.let { message ->
                StatusBanner(
                    text = message,
                    container = SuccessGreen.copy(alpha = 0.14f),
                    content = MaterialTheme.colorScheme.onSurface,
                    onClose = onClearMessages
                )
            }
            state.error?.let { error ->
                StatusBanner(
                    text = error,
                    container = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    content = MaterialTheme.colorScheme.error,
                    onClose = onClearMessages
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            item {
                GlassSurface(shape = RoundedCornerShape(20.dp), elevation = 6) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        if (state.connected) SuccessGreen.copy(alpha = 0.15f)
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (state.connected) Icons.Rounded.Cloud else Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = if (state.connected) SuccessGreen
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (state.connected) "Яндекс.Диск подключён" else "Яндекс.Диск не подключён",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    state.login?.let { "Аккаунт: $it" }
                                        ?: "Копии хранятся в вашем личном облаке",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        if (state.connected) {
                            Text(
                                "Последняя копия: " +
                                    (if (state.lastBackupAt > 0) Format.dateTime(state.lastBackupAt) else "ещё не создавалась"),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (state.totalSpace > 0) {
                                Text(
                                    "Занято в облаке: ${Format.bytes(state.usedSpace)} из ${Format.bytes(state.totalSpace)}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Кнопки одной ширины и высоты: 48 dp, вес 1 у каждой.
                                Button(
                                    onClick = onBackupNow,
                                    enabled = !state.busy,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Save,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Создать копию", fontSize = 13.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onDisconnect,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Отключить", fontSize = 13.sp, maxLines = 1)
                                }
                            }
                        } else {
                            Text(
                                "Подключите свой Яндекс.Диск, чтобы сохранить карты и восстановить " +
                                    "их после переустановки или смены телефона.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { showConnect = true },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Cloud, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Подключить Яндекс.Диск", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            item {
                GlassSurface(shape = RoundedCornerShape(20.dp), elevation = 6) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Автоматическое копирование", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "После изменений коллекции, в фоне",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = state.autoBackup, onCheckedChange = onAutoBackup)
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Локальная копия в файл", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Зашифрованный файл .mkbak — можно хранить где угодно",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    exportLauncher.launch("MegaKart-backup.mkbak")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Сохранить", fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = { openZipLauncher.launch("MegaKart-backup.zip") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ZIP", fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("*/*")) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Восстановить", fontSize = 13.sp)
                        }
                    }
                }
            }

            item {
                GlassSurface(shape = RoundedCornerShape(20.dp), elevation = 6) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Код восстановления", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Ключ шифрования хранится отдельно от архива. Сохраните код: без него " +
                                "копию невозможно расшифровать на новом устройстве.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    state.recoveryCode,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("Код восстановления", state.recoveryCode)
                                    )
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Скопировать")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Копии в облаке", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.weight(1f))
                    if (state.busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                    if (state.versions.isNotEmpty()) {
                        TextButton(onClick = { confirmDeleteAll = true }) {
                            Text("Удалить все", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (state.versions.isEmpty()) {
                item {
                    Text(
                        if (state.connected) "Копий пока нет. Создайте первую копию."
                        else "Подключите Яндекс.Диск, чтобы увидеть копии.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.versions, key = { it.fileName }) { version ->
                    GlassSurface(shape = RoundedCornerShape(18.dp), elevation = 4) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    Format.dateTime(if (version.createdAt > 0) version.createdAt else System.currentTimeMillis()),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    buildString {
                                        if (version.cards > 0) append("${version.cards} карт · ")
                                        append(Format.bytes(version.sizeBytes))
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    version.fileName,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { restoreTarget = version; restoreCode = "" }) {
                                Icon(Icons.Rounded.Restore, contentDescription = "Восстановить")
                            }
                            IconButton(onClick = { onDeleteVersion(version) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Удалить копию",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showWebAuth) {
        ru.bereza.megakart.ui.components.YandexAuthDialog(
            clientId = clientId,
            redirectUri = BuildConfig.YANDEX_REDIRECT_URI,
            onCode = { value ->
                showWebAuth = false
                onConnectCode(value, clientId)
            },
            onError = {
                showWebAuth = false
                showConnect = true
            },
            onDismiss = { showWebAuth = false }
        )
    }

    if (showConnect) {
        AlertDialog(
            onDismissRequest = { showConnect = false },
            title = { Text("Подключение Яндекс.Диска") },
            text = {
                Column {
                    Text(
                        "Приложение не запрашивает пароль Яндекс ID. Используется официальная " +
                            "авторизация OAuth и токен доступа.",
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    if (YandexOAuth.isConfigured(clientId)) {
                        Button(
                            onClick = {
                                showConnect = false
                                showWebAuth = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Войти через Яндекс") }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Откроется страница Яндекса прямо в приложении. Нажмите «Разрешить» — " +
                                "подключение произойдёт автоматически.",
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Если вход не открылся, введите код вручную:",
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it },
                            label = { Text("Код подтверждения") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { onConnectCode(code, clientId); showConnect = false },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Подключить по коду") }
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        "Либо вставьте токен доступа, полученный на oauth.yandex.ru.",
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("Токен Яндекс.Диска") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onConnectToken(token)
                        showConnect = false
                        token = ""
                    },
                    enabled = token.isNotBlank()
                ) { Text("Подключить") }
            },
            dismissButton = {
                TextButton(onClick = { showConnect = false }) { Text("Отмена") }
            }
        )
    }

    restoreTarget?.let { version ->
        AlertDialog(
            onDismissRequest = { restoreTarget = null },
            title = { Text("Восстановить копию") },
            text = {
                Column {
                    Text(
                        "Копия от ${Format.dateTime(version.createdAt)}. " +
                            "Карт: ${version.cards}.",
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = restoreMode == RestoreMode.MERGE,
                            onClick = { restoreMode = RestoreMode.MERGE }
                        )
                        Text("Объединить с текущими", fontSize = 13.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = restoreMode == RestoreMode.REPLACE,
                            onClick = { restoreMode = RestoreMode.REPLACE }
                        )
                        Text("Заменить коллекцию", fontSize = 13.sp)
                    }
                    if (restoreMode == RestoreMode.REPLACE) {
                        Text(
                            "Перед заменой будет создана локальная страховочная копия.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = restoreCode,
                        onValueChange = { restoreCode = it },
                        label = { Text("Код восстановления (если нужен)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onRestore(version, restoreCode, restoreMode)
                    restoreTarget = null
                }) { Text("Восстановить") }
            },
            dismissButton = { TextButton(onClick = { restoreTarget = null }) { Text("Отмена") } }
        )
    }

    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text("Восстановить из файла") },
            text = {
                Column {
                    Text("Введите код восстановления, если он не хранится на этом устройстве.", fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = restoreCode,
                        onValueChange = { restoreCode = it },
                        label = { Text("Код восстановления") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = restoreMode == RestoreMode.MERGE,
                            onClick = { restoreMode = RestoreMode.MERGE }
                        )
                        Text("Объединить", fontSize = 13.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = restoreMode == RestoreMode.REPLACE,
                            onClick = { restoreMode = RestoreMode.REPLACE }
                        )
                        Text("Заменить", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onImportFile(uri, restoreCode, restoreMode)
                    pendingImportUri = null
                }) { Text("Восстановить") }
            },
            dismissButton = { TextButton(onClick = { pendingImportUri = null }) { Text("Отмена") } }
        )
    }

    if (showReport) {
        state.report?.let { report ->
            AlertDialog(
                onDismissRequest = { showReport = false },
                title = { Text("Восстановление завершено") },
                text = {
                    Column {
                        Text("Восстановлено карт: ${report.cards}")
                        Text("Изображений: ${report.images}")
                        Text("Пропущено дубликатов: ${report.skipped}")
                        Text("Настройки: ${if (report.settingsRestored) "восстановлены" else "не изменялись"}")
                        if (report.warnings.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Замечания: ${report.warnings.size}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showReport = false }) { Text("Готово") } }
            )
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Удалить все копии из облака?") },
            text = { Text("Файлы будут удалены с вашего Яндекс.Диска безвозвратно. Локальные карты останутся.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    onDeleteAll()
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Отмена") } }
        )
    }
}
}

/** Компактная плашка статуса: текст и крестик в одну строку. */
@Composable
private fun StatusBanner(
    text: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(container, RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, fontSize = 12.sp, color = content, modifier = Modifier.weight(1f))
        IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Закрыть",
                tint = content,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}