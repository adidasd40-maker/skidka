package ru.bereza.megakart.importer

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.FileHeader
import org.json.JSONArray
import org.json.JSONObject
import ru.bereza.megakart.data.ImportedCard
import ru.bereza.megakart.data.ImportedCode
import java.io.File
import java.util.UUID

/** Найденная в архиве карта до подтверждения пользователем. */
data class ImportCandidate(
    val tempId: String = UUID.randomUUID().toString(),
    val storeName: String,
    val title: String,
    val notes: String,
    val codes: List<ImportedCode>,
    val images: List<Pair<String, ByteArray>>,
    val source: String,
    val favorite: Boolean = false,
    val balance: String? = null,
    val currency: String? = null,
    val expiresAt: Long? = null,
    val warnings: List<String> = emptyList()
)

data class ImportAnalysis(
    val candidates: List<ImportCandidate>,
    val totalEntries: Int,
    val imagesFound: Int,
    val unknownFiles: List<String>,
    val warnings: List<String>,
    val structureSummary: String,
    val passwordProtected: Boolean,
    val archiveBytes: Long,
    val reportLines: List<String>
)

/** Итог переноса: сколько карт добавлено, что пропущено и о чём предупредить. */
data class ImportOutcome(
    val imported: Int,
    val skipped: Int,
    val images: Int,
    val warnings: List<String>
)

/**
 * Разбор архивов экспорта Stocard.
 *
 * Формат экспорта менялся между версиями, поэтому разбор не привязан к одному
 * жёсткому пути: архив просматривается по составу файлов, JSON-документы и
 * встроенные базы SQLite анализируются по смыслу полей, а неизвестные файлы
 * попадают в отчёт, а не отбрасываются молча.
 *
 * Всё выполняется локально: содержимое архива не покидает устройство.
 */
class StocardImporter(private val context: Context) {

    private data class Entry(
        val name: String,
        val size: Long,
        val header: FileHeader
    )

    class PasswordRequiredException : Exception("Архив защищён паролем")

    suspend fun analyze(uri: Uri, password: String? = null): ImportAnalysis =
        withContext(Dispatchers.IO) {
            val warnings = ArrayList<String>()
            val unknown = ArrayList<String>()
            val report = ArrayList<String>()
            val tempFile = copyToCache(uri)
            try {
                // Файл может быть обычным CSV-экспортом (Catima, MyStoCard).
                if (!isZipFile(tempFile)) {
                    val text = tempFile.readText(Charsets.UTF_8)

                    // VoucherVault — JSON-массив, Fidme — таблица с «;».
                    val extra = when {
                        looksLikeVoucherVault(text) -> parseVoucherVault(text, warnings)
                        looksLikeFidmeCsv(text) -> parseFidmeCsv(text, warnings)
                        else -> emptyList()
                    }
                    if (extra.isNotEmpty()) {
                        val deduped = dedupeCandidates(extra, warnings)
                        report.add("Импорт: записей — ${deduped.size}")
                        return@withContext ImportAnalysis(
                            candidates = deduped,
                            totalEntries = 1,
                            imagesFound = 0,
                            unknownFiles = emptyList(),
                            warnings = warnings,
                            structureSummary = "Найдено карт: ${deduped.size}.",
                            passwordProtected = false,
                            archiveBytes = tempFile.length(),
                            reportLines = report
                        )
                    }

                    if (!looksLikeCsv(text)) {
                        throw IllegalArgumentException(
                            "Файл не является ни ZIP-архивом, ни таблицей экспорта"
                        )
                    }
                    val found = parseCatimaCsv(text, tempFile.name, emptyMap(), warnings)
                    if (found.isEmpty()) {
                        throw IllegalArgumentException(
                            "В таблице не найдено ни одной карты. Проверьте, что это экспорт Catima или MyStoCard."
                        )
                    }
                    report.add("CSV: записей — ${found.size}")
                    val deduped = dedupeCandidates(found, warnings)
                    return@withContext ImportAnalysis(
                        candidates = deduped,
                        totalEntries = 1,
                        imagesFound = 0,
                        unknownFiles = emptyList(),
                        warnings = warnings,
                        structureSummary = "Таблица CSV содержит карты: ${deduped.size}.",
                        passwordProtected = false,
                        archiveBytes = tempFile.length(),
                        reportLines = report
                    )
                }
                val zip = try {
                    ZipFile(tempFile)
                } catch (e: net.lingala.zip4j.exception.ZipException) {
                    throw IllegalArgumentException(mapZipError(e), e)
                }
                val encrypted = zip.isEncrypted
                if (encrypted) {
                    if (password.isNullOrEmpty()) throw PasswordRequiredException()
                    zip.setPassword(password.toCharArray())
                }
                val headers = try {
                    zip.fileHeaders
                } catch (e: net.lingala.zip4j.exception.ZipException) {
                    throw IllegalArgumentException(mapZipError(e), e)
                }
                val entries = headers.filter { !it.isDirectory }
                    .map { Entry(it.fileName, it.uncompressedSize, it) }
                if (entries.size > MAX_ENTRIES) {
                    throw IllegalStateException("В архиве слишком много файлов (${entries.size})")
                }
                val totalSize = entries.sumOf { it.size }
                if (totalSize > MAX_UNCOMPRESSED) {
                    throw IllegalStateException("Архив распаковывается в слишком большой объём")
                }

                val images = LinkedHashMap<String, ByteArray>()
                var imagesBytes = 0L
                var openBackupText: String? = null
                val candidates = ArrayList<ImportCandidate>()
                // Открытый ZIP «СкидКа»: cards.json лежит в корне архива.
                entries.firstOrNull { it.name.substringAfterLast('/') == "cards.json" }?.let { entry ->
                    val text = runCatching {
                        zip.getInputStream(entry.header).use { it.readBytes().toString(Charsets.UTF_8) }
                    }.getOrNull()
                    if (text != null && looksLikeOpenBackup(text)) openBackupText = text
                }

                val jsonFiles = ArrayList<Entry>()
                val sqliteFiles = ArrayList<Entry>()
                val csvFiles = ArrayList<Entry>()

                report.add("Файлов в архиве: ${entries.size}")
                report.add("Размер после распаковки: ${formatSize(totalSize)}")

                entries.forEach { entry ->
                    val lower = entry.name.lowercase()
                    when {
                        lower.endsWith(".json") -> jsonFiles.add(entry)
                        lower.endsWith(".csv") -> csvFiles.add(entry)
                        lower.endsWith(".db") || lower.endsWith(".sqlite") || lower.endsWith(".sqlite3") ->
                            sqliteFiles.add(entry)
                        lower.matches(Regex(".*\\.(jpg|jpeg|png|webp)$")) -> {
                            if (images.size < MAX_IMAGES && imagesBytes < MAX_IMAGE_BYTES) {
                                runCatching { zip.getInputStream(entry.header).use { it.readBytes() } }
                                    .onSuccess { bytes ->
                                        images[entry.name] = bytes
                                        imagesBytes += bytes.size
                                    }
                                    .onFailure { warnings.add("Не удалось прочитать изображение ${entry.name}") }
                            }
                        }
                        else -> unknown.add(entry.name)
                    }
                }

                // 1. JSON-документы.
                jsonFiles.forEach { entry ->
                    val text = runCatching {
                        zip.getInputStream(entry.header).use { it.readBytes().toString(Charsets.UTF_8) }
                    }.getOrNull()
                    if (text.isNullOrBlank()) return@forEach
                    // Экспорт «Море карт» (SeaCard): cards.json + covers/*.webp.
                    if (entry.name.substringAfterLast('/').equals("cards.json", ignoreCase = true)) {
                        val found = runCatching { parseSeaCard(text, images, warnings) }
                            .onFailure { warnings.add("cards.json: ${it.message}") }
                            .getOrDefault(emptyList())
                        if (found.isNotEmpty()) {
                            candidates.addAll(found)
                            report.add("Море карт (SeaCard): карт — ${found.size}")
                            return@forEach
                        }
                    }
                    val found = runCatching { parseJsonDocument(text, entry.name) }
                        .onFailure { warnings.add("JSON ${entry.name}: ${it.message}") }
                        .getOrDefault(emptyList())
                    candidates.addAll(found)
                    report.add("JSON ${entry.name}: записей — ${found.size}")
                }

                // 2. Встроенные базы SQLite (одна из форм экспорта).
                sqliteFiles.forEach { entry ->
                    val found = runCatching { parseSqlite(zip, entry) }
                        .onFailure { warnings.add("База ${entry.name}: ${it.message}") }
                        .getOrDefault(emptyList())
                    candidates.addAll(found)
                    report.add("SQLite ${entry.name}: записей — ${found.size}")
                }

                // 3. CSV-экспорт Catima / MyStoCard (файл catima.csv внутри архива).
                csvFiles.forEach { entry ->
                    val text = runCatching {
                        zip.getInputStream(entry.header).use { it.readBytes().toString(Charsets.UTF_8) }
                    }.getOrNull()
                    if (text.isNullOrBlank()) return@forEach
                    val found = runCatching { parseCatimaCsv(text, entry.name, images, warnings) }
                        .onFailure { warnings.add("CSV ${entry.name}: ${it.message}") }
                        .getOrDefault(emptyList())
                    candidates.addAll(found)
                    report.add("CSV ${entry.name}: записей — ${found.size}")
                }

                // 4. Открытый ZIP «СкидКа» — читаем после того, как загрузились картинки.
                openBackupText?.let { text ->
                    val found = parseOpenBackup(text, images, warnings)
                    candidates.addAll(found)
                    report.add("Открытый ZIP: записей — ${found.size}")
                }

                if (jsonFiles.isEmpty() && sqliteFiles.isEmpty() && csvFiles.isEmpty() &&
                    openBackupText == null
                ) {
                    warnings.add(
                        "В архиве не найдено ни JSON, ни таблицы, ни базы данных. " +
                            "Возможно, это архив другой версии или другой файл."
                    )
                }

                // 3. Привязка изображений, если они лежат отдельно от описаний карт.
                val linked = candidates.map { candidate ->
                    if (candidate.images.isNotEmpty()) return@map candidate
                    val key = normalizeForMatch(candidate.storeName)
                    val matched = images.entries.filter { (path, _) ->
                        val file = path.substringAfterLast('/').substringBeforeLast('.').lowercase()
                        key.isNotBlank() && file.contains(key)
                    }
                    if (matched.isEmpty()) candidate
                    else candidate.copy(
                        images = matched.take(2).mapIndexed { index, e ->
                            (if (index == 0) "FRONT" else "BACK") to e.value
                        }
                    )
                }

                val deduped = dedupeCandidates(linked, warnings)

                val summary = buildString {
                    append("Архив содержит данные карт. Записей: ${deduped.size}, изображений: ${images.size}.")
                    if (encrypted) append(" Архив защищён паролем.")
                }

                ImportAnalysis(
                    candidates = deduped,
                    totalEntries = entries.size,
                    imagesFound = images.size,
                    unknownFiles = unknown,
                    warnings = warnings,
                    structureSummary = summary,
                    passwordProtected = encrypted,
                    archiveBytes = tempFile.length(),
                    reportLines = report
                )
            } finally {
                tempFile.delete()
            }
        }

    fun toImportedCards(analysis: ImportAnalysis, selected: Set<String>): List<ImportedCard> =
        analysis.candidates
            .filter { it.tempId in selected }
            .map { candidate ->
                ImportedCard(
                    storeId = null,
                    storeName = candidate.storeName.ifBlank { "Карта" },
                    title = candidate.title,
                    notes = candidate.notes,
                    favorite = candidate.favorite,
                    balance = candidate.balance,
                    currency = candidate.currency,
                    expiresAt = candidate.expiresAt,
                    codes = candidate.codes,
                    imageBytes = candidate.images
                )
            }

    /** Архив начинается с сигнатуры PK. */
    private fun isZipFile(file: File): Boolean {
        if (file.length() < 4) return false
        return runCatching {
            java.io.FileInputStream(file).use { input ->
                val head = ByteArray(4)
                input.read(head)
                head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
            }
        }.getOrDefault(false)
    }

    /** VoucherVault: JSON-массив карточек с полями code/description. */
    private fun looksLikeVoucherVault(text: String): Boolean {
        val trimmed = text.trimStart()
        return trimmed.startsWith("[") && trimmed.contains("\"code\"")
    }

    private fun parseVoucherVault(
        text: String,
        warnings: MutableList<String>
    ): List<ImportCandidate> {
        val array = runCatching { org.json.JSONArray(text) }.getOrNull() ?: return emptyList()
        val result = ArrayList<ImportCandidate>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val code = item.optString("code").trim()
            if (code.isBlank()) continue
            val store = item.optString("description").trim().ifBlank { "Карта" }
            val rawType = item.optString("codeType").trim()
            val format = normalizeFormat(rawType) ?: guessFormat(code)
            val balance = if (item.has("balanceMilliunits")) {
                item.optLong("balanceMilliunits").takeIf { it != 0L }?.let { millis ->
                    (millis / 1000.0).toString().trimEnd('0').trimEnd('.')
                }
            } else {
                null
            }
            result.add(
                ImportCandidate(
                    storeName = store,
                    title = "",
                    notes = item.optString("notes", ""),
                    codes = listOf(
                        ImportedCode(
                            format = format,
                            rawValue = code,
                            formatGuessed = rawType.isBlank() || normalizeFormat(rawType) == null
                        )
                    ),
                    images = emptyList(),
                    source = "vouchervault",
                    favorite = false,
                    balance = balance,
                    currency = null,
                    expiresAt = parseVoucherDate(item.optString("expires", ""))
                )
            )
        }
        if (result.isEmpty()) warnings.add("VoucherVault: карточек с кодом не найдено")
        return result
    }

    private fun parseVoucherDate(raw: String): Long? {
        if (raw.isBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        patterns.forEach { pattern ->
            runCatching {
                val format = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
                format.isLenient = false
                format.timeZone = java.util.TimeZone.getTimeZone("UTC")
                format.parse(raw)?.time
            }.getOrNull()?.let { return it }
        }
        return null
    }

    /** Fidme: ZIP с loyalty_programs.csv, разделитель «;», колонка Reference. */
    private fun looksLikeFidmeCsv(text: String): Boolean {
        val head = text.lineSequence().firstOrNull().orEmpty()
        return head.contains(";") && head.contains("Reference") &&
            (head.contains("Retailer") || head.contains("Program"))
    }

    private fun parseFidmeCsv(
        text: String,
        warnings: MutableList<String>
    ): List<ImportCandidate> {
        val rows = text.lineSequence().filter { it.isNotBlank() }.toList()
        if (rows.size < 2) return emptyList()
        val header = splitCsvLine(rows.first())
        fun index(name: String) = header.indexOfFirst { it.trim().equals(name, ignoreCase = true) }
        val retailerIdx = index("Retailer")
        val programIdx = index("Program")
        val referenceIdx = index("Reference")
        if (referenceIdx < 0) {
            warnings.add("Fidme: не найдена колонка Reference")
            return emptyList()
        }
        val result = ArrayList<ImportCandidate>()
        rows.drop(1).forEach { line ->
            val cells = splitCsvLine(line)
            val code = cells.getOrNull(referenceIdx)?.trim().orEmpty()
            if (code.isBlank()) return@forEach
            val store = cells.getOrNull(retailerIdx)?.trim().orEmpty()
                .ifBlank { cells.getOrNull(programIdx)?.trim().orEmpty() }
                .ifBlank { "Карта" }
            result.add(
                ImportCandidate(
                    storeName = store,
                    title = "",
                    notes = "",
                    codes = listOf(
                        ImportedCode(format = guessFormat(code), rawValue = code, formatGuessed = true)
                    ),
                    images = emptyList(),
                    source = "fidme",
                    favorite = false,
                    balance = null,
                    currency = null,
                    expiresAt = null
                )
            )
        }
        return result
    }

    /** Минимальный CSV-разбор с поддержкой кавычек. */
    private fun splitCsvLine(line: String): List<String> {
        val cells = ArrayList<String>()
        val current = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && quoted && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"'); i++
                }
                ch == '"' -> quoted = !quoted
                ch == ';' && !quoted -> {
                    cells.add(current.toString().trim()); current.setLength(0)
                }
                else -> current.append(ch)
            }
            i++
        }
        cells.add(current.toString().trim())
        return cells
    }

    /** Открытый ZIP «СкидКа»: cards.json с массивом cards и кодами. */
    private fun looksLikeOpenBackup(json: String): Boolean {
        val trimmed = json.trimStart()
        return trimmed.startsWith("{") && trimmed.contains("\"cards\"") &&
            json.contains("\"codes\"")
    }

    private fun parseOpenBackup(
        text: String,
        images: Map<String, ByteArray>,
        warnings: MutableList<String>
    ): List<ImportCandidate> {
        val root = runCatching { org.json.JSONObject(text) }.getOrNull() ?: return emptyList()
        val array = root.optJSONArray("cards") ?: return emptyList()
        val result = ArrayList<ImportCandidate>()
        for (i in 0 until array.length()) {
            val card = array.optJSONObject(i) ?: continue
            val store = card.optString("storeName").ifBlank { card.optString("title") }
            if (store.isBlank()) continue
            val codesArray = card.optJSONArray("codes")
            val codes = ArrayList<ImportedCode>()
            if (codesArray != null) {
                for (c in 0 until codesArray.length()) {
                    val code = codesArray.optJSONObject(c) ?: continue
                    val raw = code.optString("rawValue")
                    if (raw.isBlank()) continue
                    codes.add(
                        ImportedCode(
                            format = normalizeFormat(code.optString("format")) ?: guessFormat(raw),
                            rawValue = raw,
                            formatGuessed = normalizeFormat(code.optString("format")) == null
                        )
                    )
                }
            }
            if (codes.isEmpty()) {
                warnings.add("Карта «$store» пропущена: нет кода")
                continue
            }

            val attached = ArrayList<Pair<String, ByteArray>>()
            val imagesArray = card.optJSONArray("images")
            if (imagesArray != null) {
                for (k in 0 until imagesArray.length()) {
                    val image = imagesArray.optJSONObject(k) ?: continue
                    val file = image.optString("file")
                    val bytes = images[file] ?: continue
                    attached.add(image.optString("side", "FRONT") to bytes)
                }
            }

            result.add(
                ImportCandidate(
                    storeName = store,
                    title = card.optString("title"),
                    notes = card.optString("notes"),
                    codes = codes,
                    images = attached,
                    source = "skidka-zip",
                    favorite = card.optBoolean("favorite", false),
                    balance = card.optString("balance").takeIf { it.isNotBlank() && it != "null" },
                    currency = card.optString("currency").takeIf { it.isNotBlank() && it != "null" },
                    expiresAt = card.optLong("expiresAt", 0L).takeIf { it > 0 }
                )
            )
        }
        return result
    }

    /** Похоже ли содержимое на таблицу экспорта Catima/MyStoCard. */
    private fun looksLikeCsv(text: String): Boolean {
        val head = text.take(8192).lowercase()
        val hasStore = head.contains("store")
        val hasCode = head.contains("barcodeid") || head.contains("cardid") || head.contains("barcode")
        if (hasStore && hasCode && head.contains(",")) return true
        val first = text.lineSequence().firstOrNull()?.trim().orEmpty()
        return first == "2" && text.contains(",") && head.contains("barcode")
    }

    /**
     * Разбор CSV-экспорта Catima / MyStoCard.
     *
     * Формат версии 2 состоит из разделов, разделённых пустой строкой:
     * версия, группы, карты, связи карт с группами. Версия 1 — просто таблица
     * с заголовком. Поля barcodetype содержат имя типа кода.
     */
    private fun parseCatimaCsv(
        text: String,
        source: String,
        images: Map<String, ByteArray>,
        warnings: MutableList<String>
    ): List<ImportCandidate> {
        val sections = readCsvSections(text)
        val result = ArrayList<ImportCandidate>()
        sections.forEach { rows ->
            if (rows.size < 2) return@forEach
            val header = rows.first().map { it.trim().lowercase() }
            val storeIdx = header.indexOf("store")
            val barcodeIdx = header.indexOf("barcodeid")
            val cardIdx = header.indexOf("cardid")
            if (storeIdx < 0 || (barcodeIdx < 0 && cardIdx < 0)) return@forEach

            val idIdx = header.indexOf("_id")
            val noteIdx = header.indexOf("note")
            val typeIdx = header.indexOf("barcodetype")
            val starIdx = header.indexOf("starstatus")
            val expiryIdx = header.indexOf("expiry")
            val balanceIdx = header.indexOf("balance")
            val currencyIdx = header.indexOf("balancetype")

            rows.drop(1).forEach { row ->
                fun cell(index: Int): String =
                    if (index < 0) "" else row.getOrNull(index)?.trim().orEmpty()

                val store = cell(storeIdx)
                if (store.isBlank()) return@forEach
                val value = cell(barcodeIdx).ifBlank { cell(cardIdx) }
                if (value.isBlank()) {
                    warnings.add("Карта «$store» пропущена: нет номера")
                    return@forEach
                }
                val formatRaw = cell(typeIdx)
                val formatId = normalizeFormat(formatRaw) ?: guessFormat(value)
                val id = cell(idIdx)
                val expiry = cell(expiryIdx).toLongOrNull()
                result.add(
                    ImportCandidate(
                        storeName = store,
                        title = "",
                        notes = cell(noteIdx),
                        codes = listOf(
                            ImportedCode(
                                format = formatId,
                                rawValue = value,
                                formatGuessed = formatRaw.isBlank() || normalizeFormat(formatRaw) == null
                            )
                        ),
                        images = bindImages(id, images),
                        source = "csv:$source",
                        favorite = cell(starIdx) == "1",
                        balance = cell(balanceIdx).takeIf { it.isNotBlank() && it != "0" },
                        currency = cell(currencyIdx).takeIf { it.isNotBlank() },
                        expiresAt = expiry?.takeIf { it > 0 }
                    )
                )
            }
        }
        return result
    }

    /** Catima хранит фотографии как card_<id>_front.png и card_<id>_back.png. */
    private fun bindImages(cardId: String, images: Map<String, ByteArray>): List<Pair<String, ByteArray>> {
        if (cardId.isBlank()) return emptyList()
        val result = ArrayList<Pair<String, ByteArray>>(2)
        val names = images.entries.map { it.key.substringAfterLast('/').lowercase() }
        images.entries.firstOrNull { (path, _) ->
            val name = path.substringAfterLast('/').lowercase()
            name.startsWith("card_${cardId}_") && name.contains("front")
        }?.let { result.add("FRONT" to it.value) }
        images.entries.firstOrNull { (path, _) ->
            val name = path.substringAfterLast('/').lowercase()
            name.startsWith("card_${cardId}_") && name.contains("back")
        }?.let { result.add("BACK" to it.value) }
        if (result.isEmpty() && names.any { it.startsWith("card_$cardId") }) {
            images.entries.firstOrNull { (path, _) ->
                path.substringAfterLast('/').lowercase().startsWith("card_$cardId")
            }?.let { result.add("FRONT" to it.value) }
        }
        return result
    }

    /** Делит CSV на разделы по пустым строкам, корректно читая кавычки. */
    private fun readCsvSections(text: String): List<List<List<String>>> {
        val sections = ArrayList<List<List<String>>>()
        var current = ArrayList<List<String>>()
        var record = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val s = text.removePrefix("\uFEFF")
        fun endField() {
            record.add(field.toString())
            field.clear()
        }
        fun endRecord() {
            endField()
            if (record.size == 1 && record[0].isBlank()) {
                if (current.isNotEmpty()) {
                    sections.add(current)
                    current = ArrayList()
                }
            } else {
                current.add(record)
            }
            record = ArrayList()
        }
        while (i < s.length) {
            val c = s[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < s.length && s[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(c)
                    }
                }
                c == '"' -> inQuotes = true
                c == ',' -> endField()
                c == '\r' -> Unit
                c == '\n' -> endRecord()
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || record.isNotEmpty()) endRecord()
        if (current.isNotEmpty()) sections.add(current)
        return sections
    }

    private fun dedupeCandidates(
        list: List<ImportCandidate>,
        warnings: MutableList<String>
    ): List<ImportCandidate> {
        val result = ArrayList<ImportCandidate>()
        val seen = HashSet<String>()
        list.forEach { candidate ->
            val key = candidate.codes.firstOrNull()?.let { "${it.format}|${it.rawValue}" }
            if (key != null && !seen.add(key)) {
                warnings.add("Пропущен дубликат карты «${candidate.storeName}» с тем же кодом")
                return@forEach
            }
            result.add(candidate)
        }
        return result
    }

    // ---------------------------------------------------------------- JSON


    /** Разбор резервной копии «Море карт» (SeaCard): массив объектов cards.json. */
    private fun parseSeaCard(
        text: String,
        images: Map<String, ByteArray>,
        warnings: MutableList<String>
    ): List<ImportCandidate> {
        val trimmed = text.trim().removePrefix("\uFEFF")
        val array = runCatching { JSONArray(trimmed) }.getOrNull() ?: return emptyList()
        val out = ArrayList<ImportCandidate>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            val code = obj.optString("code").trim()
            if (name.isBlank() || code.isBlank()) {
                warnings.add("Карта $i: пустое имя или код")
                continue
            }
            val type = obj.optString("type", "barcode")
            val format = when {
                type.contains("qr", ignoreCase = true) -> "QR_CODE"
                code.length == 13 && code.all { it.isDigit() } -> "EAN_13"
                code.length == 8 && code.all { it.isDigit() } -> "EAN_8"
                else -> "CODE_128"
            }
            val pictures = ArrayList<Pair<String, ByteArray>>()
            obj.optString("frontCoverFile").takeIf { it.isNotBlank() }?.let { path ->
                images[path]?.let { pictures.add("front" to it) }
            }
            obj.optString("backCoverFile").takeIf { it.isNotBlank() }?.let { path ->
                images[path]?.let { pictures.add("back" to it) }
            }
            out.add(
                ImportCandidate(
                    storeName = name,
                    title = "",
                    notes = obj.optString("note", "").trim(),
                    codes = listOf(
                        ImportedCode(
                            format = format,
                            rawValue = code,
                            formatGuessed = true
                        )
                    ),
                    images = pictures,
                    source = "seacard"
                )
            )
        }
        return out
    }
    private fun parseJsonDocument(text: String, path: String): List<ImportCandidate> {
        val trimmed = text.trim().removePrefix("\uFEFF")
        val root: Any = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> JSONObject(trimmed)
            else -> return emptyList()
        }
        val collected = ArrayList<ImportCandidate>()
        walkJson(root, path, null, collected, 0)
        return collected
    }

    private fun walkJson(
        node: Any?,
        path: String,
        parentName: String?,
        out: MutableList<ImportCandidate>,
        depth: Int
    ) {
        if (depth > 12 || out.size > MAX_CANDIDATES) return
        when (node) {
            is JSONObject -> {
                val name = firstString(node, NAME_KEYS)
                val codes = extractCodes(node)
                // Объект, состоящий только из полей кода, — это описание кода внутри
                // карты, а не самостоятельная карта.
                if (codes.isNotEmpty() && !isCodeDescriptor(node)) {
                    val store = firstString(node, STORE_KEYS) ?: name ?: "Карта"
                    val guessed = codes.any { it.formatGuessed }
                    out.add(
                        ImportCandidate(
                            storeName = store.trim(),
                            title = firstString(node, TITLE_KEYS).orEmpty(),
                            notes = firstString(node, NOTE_KEYS).orEmpty(),
                            codes = codes,
                            images = emptyList(),
                            source = "json:$path",
                            warnings = if (guessed) {
                                listOf("Формат кода определён предположительно — проверьте карту")
                            } else emptyList()
                        )
                    )
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    walkJson(node.opt(key), path, name ?: parentName, out, depth + 1)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    walkJson(node.opt(i), path, parentName, out, depth + 1)
                }
            }
        }
    }

    private fun isCodeDescriptor(node: JSONObject): Boolean {
        val keys = ArrayList<String>()
        val iterator = node.keys()
        while (iterator.hasNext()) keys.add(iterator.next().lowercase())
        if (keys.isEmpty()) return false
        val hasName = keys.any {
            it in NAME_KEYS || it in NOTE_KEYS ||
                it == "title" || it == "cardname" || it == "card_name" || it == "description"
        }
        if (hasName) return false
        val allowed = setOf(
            "value", "code", "barcode", "barcodevalue", "barcode_value", "rawvalue", "raw_value",
            "format", "barcodetype", "barcode_type", "barcodeformat", "barcode_format",
            "label", "type", "symbology", "displayvalue", "display_value", "primary", "isprimary",
            "sequence", "id"
        )
        return keys.all { it in allowed }
    }

    private fun extractCodes(node: JSONObject): List<ImportedCode> {
        val codes = ArrayList<ImportedCode>()
        val raw = firstString(node, BARCODE_KEYS)
        if (raw != null && isPlausibleCode(raw)) {
            val formatRaw = firstString(node, FORMAT_KEYS)
            codes.add(buildCode(raw, formatRaw))
        }
        CODE_ARRAY_KEYS.forEach { key ->
            val array = optArray(node, key) ?: return@forEach
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i)
                val value = when {
                    item != null -> firstString(item, BARCODE_KEYS)
                    else -> array.optString(i).takeIf { it.isNotBlank() }
                }
                if (value != null && isPlausibleCode(value)) {
                    val format = item?.let { firstString(it, FORMAT_KEYS) }
                    val label = item?.let { firstString(it, TITLE_KEYS) }
                    codes.add(buildCode(value, format, label))
                }
            }
        }
        return codes.distinctBy { it.format + "|" + it.rawValue }
    }

    private fun buildCode(value: String, formatRaw: String?, label: String? = null): ImportedCode {
        val canonical = normalizeFormat(formatRaw)
        return ImportedCode(
            format = canonical ?: guessFormat(value),
            rawValue = value.trim(),
            displayValue = null,
            label = label?.takeIf { it.isNotBlank() },
            formatGuessed = canonical == null
        )
    }

    // -------------------------------------------------------------- SQLite

    private fun parseSqlite(zip: ZipFile, entry: Entry): List<ImportCandidate> {
        val temp = File.createTempFile("stocard-db", ".sqlite", context.cacheDir)
        try {
            zip.getInputStream(entry.header).use { input ->
                temp.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
            }
            val db = SQLiteDatabase.openDatabase(temp.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            try {
                val tables = ArrayList<String>()
                db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'",
                    null
                ).use { cursor ->
                    while (cursor.moveToNext()) tables.add(cursor.getString(0))
                }
                val result = ArrayList<ImportCandidate>()
                tables.forEach { table ->
                    val columns = tableColumns(db, table)
                    val nameColumn = columns.firstOrNull { c ->
                        val l = c.lowercase()
                        l.contains("store") || l.contains("merchant") || l == "name" || l == "brand"
                    }
                    val codeColumn = columns.firstOrNull { c ->
                        val l = c.lowercase().replace("_", "")
                        l.contains("barcode") || l.contains("cardnumber") ||
                            l == "number" || l == "code" || l == "value"
                    } ?: return@forEach
                    val formatColumn = columns.firstOrNull { c ->
                        val l = c.lowercase()
                        l.contains("format") || l.contains("symbology") || l.contains("barcodetype")
                    }
                    val noteColumn = columns.firstOrNull { c ->
                        val l = c.lowercase()
                        l.contains("note") || l.contains("comment") || l.contains("memo")
                    }
                    val titleColumn = columns.firstOrNull { c ->
                        val l = c.lowercase()
                        l.contains("title") || l.contains("cardname") || l.contains("label")
                    }
                    val projection = ArrayList<String>()
                    projection.add(codeColumn)
                    nameColumn?.let { projection.add(it) }
                    formatColumn?.let { projection.add(it) }
                    noteColumn?.let { projection.add(it) }
                    titleColumn?.let { projection.add(it) }
                    db.rawQuery(
                        "SELECT ${projection.joinToString(", ")} FROM $table LIMIT $MAX_DB_ROWS",
                        null
                    ).use { cursor ->
                        while (cursor.moveToNext()) {
                            val value = cursor.getString(0) ?: continue
                            if (!isPlausibleCode(value)) continue
                            val store = nameColumn?.let { cursor.getString(projection.indexOf(it)) }
                                ?.takeIf { it.isNotBlank() } ?: "Карта"
                            val format = formatColumn?.let { cursor.getString(projection.indexOf(it)) }
                            val notes = noteColumn?.let { cursor.getString(projection.indexOf(it)) }.orEmpty()
                            val title = titleColumn?.let { cursor.getString(projection.indexOf(it)) }.orEmpty()
                            result.add(
                                ImportCandidate(
                                    storeName = store.trim(),
                                    title = title,
                                    notes = notes,
                                    codes = listOf(buildCode(value, format)),
                                    images = emptyList(),
                                    source = "sqlite:$table"
                                )
                            )
                        }
                    }
                }
                return result
            } finally {
                db.close()
            }
        } finally {
            temp.delete()
        }
    }

    private fun tableColumns(db: SQLiteDatabase, table: String): List<String> {
        val columns = ArrayList<String>()
        db.rawQuery("PRAGMA table_info($table)", null).use { cursor: Cursor ->
            while (cursor.moveToNext()) {
                columns.add(cursor.getString(1))
            }
        }
        return columns
    }

    // --------------------------------------------------------------- Utils

    private fun copyToCache(uri: Uri): File {
        val temp = File.createTempFile("stocard-import", ".zip", context.cacheDir)
        context.contentResolver.openInputStream(uri)?.use { input ->
            temp.outputStream().use { output -> input.copyTo(output, 128 * 1024) }
        } ?: throw IllegalStateException("Не удалось открыть выбранный файл")
        if (temp.length() > MAX_ARCHIVE_BYTES) {
            temp.delete()
            throw IllegalStateException("Файл слишком большой для импорта (более 300 МБ)")
        }
        return temp
    }

    private fun firstString(node: JSONObject, keys: List<String>): String? {
        val rawKeys = HashMap<String, String>()
        val iterator = node.keys()
        while (iterator.hasNext()) {
            val key = iterator.next()
            rawKeys.putIfAbsent(key.lowercase(), key)
        }
        keys.forEach { wanted ->
            val actual = rawKeys[wanted] ?: return@forEach
            val value = node.optString(actual)
            if (value.isNotBlank() && value != "null") return value
        }
        return null
    }

    private fun optArray(node: JSONObject, key: String): JSONArray? {
        val iterator = node.keys()
        while (iterator.hasNext()) {
            val actual = iterator.next()
            if (actual.equals(key, ignoreCase = true)) return node.optJSONArray(actual)
        }
        return null
    }

    private fun isPlausibleCode(value: String): Boolean {
        val v = value.trim()
        if (v.length < 4 || v.length > 512) return false
        if (v.startsWith("http://") || v.startsWith("https://")) return false
        return v.any { it.isDigit() } || v.length >= 8
    }

    fun normalizeFormat(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val key = raw.uppercase().replace("-", "_").replace(" ", "_")
        return when {
            key.contains("EAN13") || key.contains("EAN_13") -> "EAN_13"
            key.contains("EAN8") || key.contains("EAN_8") -> "EAN_8"
            key.contains("UPCA") || key.contains("UPC_A") -> "UPC_A"
            key.contains("UPCE") || key.contains("UPC_E") -> "UPC_E"
            key.contains("CODE39") || key.contains("CODE_39") -> "CODE_39"
            key.contains("CODE93") || key.contains("CODE_93") -> "CODE_93"
            key.contains("CODE128") || key.contains("CODE_128") -> "CODE_128"
            key.contains("ITF") || key.contains("INTERLEAVED") -> "ITF"
            key.contains("CODABAR") -> "CODABAR"
            key.contains("QR") -> "QR_CODE"
            key.contains("DATAMATRIX") || key.contains("DATA_MATRIX") -> "DATA_MATRIX"
            key.contains("PDF417") || key.contains("PDF_417") -> "PDF417"
            key.contains("AZTEC") -> "AZTEC"
            else -> null
        }
    }

    fun guessFormat(value: String): String {
        val digits = value.all { it.isDigit() }
        return when {
            digits && value.length == 13 -> "EAN_13"
            digits && value.length == 12 -> "UPC_A"
            digits && value.length == 8 -> "EAN_8"
            else -> "CODE_128"
        }
    }

    private fun mapZipError(e: net.lingala.zip4j.exception.ZipException): String {
        val message = e.message.orEmpty()
        return when {
            message.contains("Wrong Password", ignoreCase = true) -> "Неверный пароль к архиву"
            message.contains("encrypted", ignoreCase = true) ->
                "Архив защищён паролем. Введите пароль и повторите попытку."
            message.contains("not a zip", ignoreCase = true) -> "Файл не является ZIP-архивом"
            else -> "Не удалось прочитать архив: $message"
        }
    }

    private fun normalizeForMatch(value: String): String =
        value.lowercase().replace(Regex("[^a-zа-я0-9]"), "").take(14)

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1024 * 1024 -> String.format("%.1f МБ", bytes / 1024.0 / 1024.0)
        bytes >= 1024 -> String.format("%.0f КБ", bytes / 1024.0)
        else -> "$bytes Б"
    }

    companion object {
        private const val MAX_ENTRIES = 20_000
        private const val MAX_UNCOMPRESSED = 300L * 1024 * 1024
        private const val MAX_ARCHIVE_BYTES = 300L * 1024 * 1024
        private const val MAX_IMAGES = 400
        private const val MAX_IMAGE_BYTES = 80L * 1024 * 1024
        private const val MAX_DB_ROWS = 5_000
        private const val MAX_CANDIDATES = 5_000

        private val NAME_KEYS = listOf(
            "storename", "store_name", "merchant", "merchantname", "brand", "company", "store", "name"
        )
        private val STORE_KEYS = listOf("storename", "store_name", "merchant", "merchantname", "brand", "company")
        private val TITLE_KEYS = listOf("title", "cardname", "card_name", "label", "description")
        private val BARCODE_KEYS = listOf(
            "barcodevalue", "barcode_value", "barcode", "barcodenumber", "cardnumber", "card_number",
            "loyaltynumber", "loyalty_number", "number", "code", "value", "rawvalue", "raw_value"
        )
        private val FORMAT_KEYS = listOf(
            "barcodetype", "barcode_type", "barcodeformat", "barcode_format", "format", "symbology", "type"
        )
        private val NOTE_KEYS = listOf("notes", "note", "comment", "comments", "description", "memo")
        private val CODE_ARRAY_KEYS = listOf("barcodes", "codes", "cardcodes", "loyaltycards")
    }
}
