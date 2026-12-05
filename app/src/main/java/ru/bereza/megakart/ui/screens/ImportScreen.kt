package ru.bereza.megakart.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.bereza.megakart.barcode.BarcodeFormats
import ru.bereza.megakart.importer.ImportCandidate
import ru.bereza.megakart.ui.theme.BrandViolet
import ru.bereza.megakart.ui.vm.ImportStage
import ru.bereza.megakart.ui.vm.ImportState

/**
 * Перенос коллекции из Stocard: выбор ZIP-архива, пароль при необходимости,
 * предварительный просмотр и отчёт о результате.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
    state: ImportState,
    onBack: () -> Unit,
    onPickFile: (android.net.Uri) -> Unit,
    onPassword: (String) -> Unit,
    onToggle: (String) -> Unit,
    onToggleAll: () -> Unit,
    onImport: () -> Unit,
    onReset: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var showReport by remember { mutableStateOf(false) }
    var expandedWarnings by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onPickFile) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Импорт карт", fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (state.stage) {
                ImportStage.IDLE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(BrandViolet.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = BrandViolet)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        "Экспорт Stocard, Catima, MyStoCard",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "Приложение само найдёт карты, штрихкоды, заметки и фотографии в ZIP-архиве " +
                                        "или в таблице CSV. Распаковывать файл вручную не нужно.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Архив обрабатывается только на этом устройстве и никуда не отправляется.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = {
                                picker.launch(
                                    arrayOf(
                                        "application/zip",
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "text/plain",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Выбрать архив или CSV")
                        }

                        Text(
                            "Если архива нет, карты можно добавить сканированием, фотографией, " +
                                "выбором магазина или вручную.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ImportStage.ANALYZING -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text("Разбираем архив…")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Проверяем структуру, JSON и встроенные базы",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ImportStage.PASSWORD_REQUIRED -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Архив защищён паролем", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Введите пароль, который был установлен при экспорте. " +
                                "Пароль используется только на устройстве.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Пароль архива") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        state.passwordError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                        Button(
                            onClick = { onPassword(password) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Открыть архив") }
                    }
                }

                ImportStage.PREVIEW -> {
                    val analysis = state.analysis
                    if (analysis == null) {
                        Text("Архив не разобран")
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                Text(
                                    "Найдено карт: ${analysis.candidates.size}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "Изображений: ${analysis.imagesFound} · файлов в архиве: ${analysis.totalEntries}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = state.selected.size == analysis.candidates.size &&
                                            analysis.candidates.isNotEmpty(),
                                        onCheckedChange = { onToggleAll() }
                                    )
                                    Text(
                                        "Выбрать все (${state.selected.size} из ${analysis.candidates.size})",
                                        fontSize = 13.sp
                                    )
                                }
                                if (analysis.warnings.isNotEmpty()) {
                                    TextButton(onClick = { expandedWarnings = !expandedWarnings }) {
                                        Text(
                                            if (expandedWarnings) "Скрыть замечания"
                                            else "Замечания (${analysis.warnings.size})",
                                            fontSize = 12.sp
                                        )
                                    }
                                    if (expandedWarnings) {
                                        Column {
                                            analysis.warnings.take(20).forEach { warning ->
                                                Text(
                                                    "• $warning",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(bottom = 12.dp)
                            ) {
                                items(analysis.candidates, key = { it.tempId }) { candidate ->
                                    CandidateRow(
                                        candidate = candidate,
                                        checked = candidate.tempId in state.selected,
                                        onToggle = { onToggle(candidate.tempId) }
                                    )
                                }
                            }

                            Surface(shadowElevation = 8.dp) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Button(
                                        onClick = onImport,
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        enabled = state.selected.isNotEmpty()
                                    ) {
                                        Text(
                                            "Импортировать ${state.selected.size} " +
                                                ru.bereza.megakart.util.Format.plural(
                                                    state.selected.size,
                                                    "карту",
                                                    "карты",
                                                    "карт"
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ImportStage.IMPORTING -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text("Переносим карты…")
                    }
                }

                ImportStage.DONE -> {
                    val outcome = state.outcome
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(40.dp))
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ru.bereza.megakart.ui.theme.SuccessGreen,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text("Импорт завершён", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Добавлено карт: ${outcome?.imported ?: 0}. " +
                                "Пропущено дубликатов: ${outcome?.skipped ?: 0}. " +
                                "Изображений: ${outcome?.images ?: 0}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if ((outcome?.warnings?.size ?: 0) > 0) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Замечаний: ${outcome?.warnings?.size}. Откройте несколько карточек и " +
                                    "проверьте коды.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = onBack,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("К коллекции") }
                        TextButton(onClick = { onReset(); showReport = false }) {
                            Text("Импортировать другой файл")
                        }
                    }
                }

                ImportStage.ERROR -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(40.dp))
                        Text("Не удалось прочитать архив", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            state.error ?: "Неизвестная ошибка",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Можно добавить карты по одной: сканированием, фотографией или вручную.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(Modifier.height(20.dp))
                        OutlinedButton(onClick = onReset, shape = RoundedCornerShape(14.dp)) {
                            Text("Попробовать снова")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CandidateRow(
    candidate: ImportCandidate,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Column(modifier = Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(
                candidate.storeName.ifBlank { "Без названия" },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            candidate.codes.take(2).forEach { code ->
                Text(
                    "${BarcodeFormats.title(code.format)} · ${code.rawValue}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val details = buildList {
                if (candidate.codes.size > 1) add("кодов: ${candidate.codes.size}")
                if (candidate.images.isNotEmpty()) add("фото: ${candidate.images.size}")
                if (candidate.notes.isNotBlank()) add("есть заметка")
                if (candidate.warnings.isNotEmpty()) add(candidate.warnings.first())
            }
            if (details.isNotEmpty()) {
                Text(
                    details.joinToString(" · "),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
