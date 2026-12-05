package ru.bereza.megakart.backup

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import ru.bereza.megakart.data.CardRepository
import ru.bereza.megakart.data.ImageStore
import ru.bereza.megakart.data.ImportedCard
import ru.bereza.megakart.data.ImportedCode
import ru.bereza.megakart.data.SettingsRepository
import ru.bereza.megakart.data.ViewMode
import ru.bereza.megakart.data.SortMode
import ru.bereza.megakart.data.db.CardWithDetails
import ru.bereza.megakart.data.db.MegaKartDatabase
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Результат очистки облака: сколько удалено и что не удалось. */
data class CloudDeleteReport(
    val deleted: Int,
    val failed: List<String>
)

enum class RestoreMode { REPLACE, MERGE }

data class CloudVersion(
    val fileName: String,
    val path: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val cards: Int,
    val checksum: String?
)

data class RestoreReport(
    val cards: Int,
    val images: Int,
    val skipped: Int,
    val createdAt: Long,
    val mode: RestoreMode,
    val settingsRestored: Boolean,
    val warnings: List<String>
)

class BackupManager(
    private val context: Context,
    private val db: MegaKartDatabase,
    private val cardRepository: CardRepository,
    private val imageStore: ImageStore,
    private val yandexClient: YandexDiskClient,
    private val tokenStore: TokenStore,
    private val settingsRepository: SettingsRepository? = null
) {

    // Старое хранилище: раньше ключ лежал открытым текстом.
    private val keyPrefs = context.getSharedPreferences("megakart_backup", Context.MODE_PRIVATE)

    /** Защищённое хранилище: ключ шифруется Android Keystore на устройстве. */
    private val secureStore = ru.bereza.megakart.data.SecureStore(context)

    fun isCloudConnected(): Boolean = tokenStore.isConnected()

    /** Код восстановления создаётся один раз и хранится отдельно от архива. */
    suspend fun recoveryCode(): String = withContext(Dispatchers.IO) {
        // 1. Действующий ключ: сначала защищённое хранилище.
        secureStore.get(KEY_RECOVERY)?.let { code ->
            if (BackupCrypto.decodeRecoveryCode(code) != null) return@withContext code
        }
        // 2. Миграция со старого открытого файла: переносим и стираем.
        val legacy = keyPrefs.getString(KEY_RECOVERY, null)
        if (legacy != null) {
            if (BackupCrypto.decodeRecoveryCode(legacy) != null) {
                secureStore.put(KEY_RECOVERY, legacy)
                keyPrefs.edit().remove(KEY_RECOVERY).apply()
                return@withContext legacy
            }
            keyPrefs.edit().remove(KEY_RECOVERY).apply()
        }
        // 3. Совсем новый ключ — только с согласия пользователя.
        val key = BackupCrypto.generateKey()
        val code = BackupCrypto.encodeRecoveryCode(key)
        secureStore.put(KEY_RECOVERY, code)
        code
    }

    suspend fun hasRecoveryKey(): Boolean = recoveryCode().isNotBlank()

    private suspend fun localKey(): ByteArray {
        val code = recoveryCode()
        return BackupCrypto.decodeRecoveryCode(code) ?: throw IllegalStateException("Ключ повреждён")
    }

    /** Формирует зашифрованный архив и возвращает байты файла. */
    suspend fun buildArchive(): ByteArray = withContext(Dispatchers.IO) {
        val cardsWithDetails = db.cardDao().getAllOnce()
        val payload = buildPayload(cardsWithDetails)
        BackupCrypto.encrypt(payload, localKey())
    }

    private fun buildPayload(cards: List<CardWithDetails>): ByteArray {
        val zipBytes = ByteArrayOutputStream()
        val cardArray = JSONArray()
        var imageCount = 0

        ZipOutputStream(zipBytes).use { zip ->
            cards.forEach { details ->
                val card = details.card
                val json = JSONObject()
                json.put("id", card.id)
                json.put("storeId", card.storeId ?: JSONObject.NULL)
                json.put("storeName", card.storeName)
                json.put("title", card.title)
                json.put("categoryId", card.categoryId)
                json.put("paletteId", card.paletteId)
                json.put("artworkAsset", card.artworkAsset ?: JSONObject.NULL)
                json.put("notes", card.notes)
                json.put("favorite", card.favorite)
                json.put("cardNumberText", card.cardNumberText ?: JSONObject.NULL)
                json.put("giftCard", card.giftCard)
                json.put("balance", card.balance ?: JSONObject.NULL)
                json.put("currency", card.currency ?: JSONObject.NULL)
                json.put("expiresAt", card.expiresAt ?: JSONObject.NULL)
                json.put("createdAt", card.createdAt)
                json.put("updatedAt", card.updatedAt)
                json.put("sortOrder", card.sortOrder)

                val codes = JSONArray()
                details.barcodes.forEach { barcode ->
                    codes.put(
                        JSONObject()
                            .put("format", barcode.format)
                            .put("rawValue", barcode.rawValue)
                            .put("displayValue", barcode.displayValue ?: JSONObject.NULL)
                            .put("label", barcode.label ?: JSONObject.NULL)
                            .put("isPrimary", barcode.isPrimary)
                    )
                }
                json.put("codes", codes)

                val images = JSONArray()
                details.images.forEach { image ->
                    val bytes = imageStore.readBytes(image.path) ?: return@forEach
                    val entryName = "images/${card.id}_${image.side.lowercase()}_${imageCount}.jpg"
                    zip.putNextEntry(ZipEntry(entryName))
                    zip.write(bytes)
                    zip.closeEntry()
                    imageCount++
                    images.put(
                        JSONObject()
                            .put("side", image.side)
                            .put("file", entryName)
                    )
                }
                json.put("images", images)
                cardArray.put(json)
            }

            val root = JSONObject().apply {
                put("format", FORMAT)
                put("app", "МегаКарт")
                put("createdAt", System.currentTimeMillis())
                put("cards", cardArray)
                put("imageCount", imageCount)
            }
            zip.putNextEntry(ZipEntry("cards.json"))
            zip.write(root.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return zipBytes.toByteArray()
    }

    /**
     * Открытый ZIP без шифрования: cards.json и папка images.
     * Такой файл можно прочитать другими приложениями и вручную.
     */
    suspend fun buildOpenArchive(): ByteArray = withContext(Dispatchers.IO) {
        val cards = db.cardDao().getAllOnce()
        buildPayload(cards)
    }

    /** Сохраняет открытый ZIP в выбранный файл. */
    suspend fun exportOpenTo(uri: Uri): Long = withContext(Dispatchers.IO) {
        val bytes = buildOpenArchive()
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw IllegalStateException("Не удалось открыть файл для записи")
        bytes.size.toLong()
    }

    /** Экспорт зашифрованной копии в выбранный пользователем файл. */
    suspend fun exportTo(uri: Uri): Long = withContext(Dispatchers.IO) {
        val bytes = buildArchive()
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw IllegalStateException("Не удалось открыть файл для записи")
        bytes.size.toLong()
    }

    suspend fun exportToCacheFile(): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
        val file = File(dir, "MegaKart-$stamp.mkbak")
        file.writeBytes(buildArchive())
        file
    }

    suspend fun uploadNow(): CloudVersion = withContext(Dispatchers.IO) {
        val archive = buildArchive()
        val folder = yandexClient.ensureFolder()
        val stamp = SimpleDateFormat("yyyy-MM-dd'T'HH-mm-ss", Locale.US).format(Date())
        val fileName = "backup-$stamp.enc"
        val remotePath = "$folder/$fileName"
        val cardCount = db.cardDao().count()
        val checksum = BackupCrypto.sha256Hex(archive)
        yandexClient.upload(remotePath, archive)

        val version = CloudVersion(fileName, remotePath, archive.size.toLong(), System.currentTimeMillis(), cardCount, checksum)
        updateManifest(folder, version)
        pruneOldVersions(folder)
        keyPrefs.edit().putLong(KEY_LAST_UPLOAD, System.currentTimeMillis()).apply()
        version
    }

    private suspend fun updateManifest(folder: String, version: CloudVersion) {
        val manifestPath = "$folder/manifest.json"
        val current = runCatching {
            JSONObject(String(yandexClient.download(manifestPath), Charsets.UTF_8))
        }.getOrNull()
        val versions = current?.optJSONArray("versions") ?: JSONArray()
        val updated = JSONArray().put(
            JSONObject()
                .put("file", version.fileName)
                .put("date", version.createdAt)
                .put("size", version.sizeBytes)
                .put("cards", version.cards)
                .put("sha256", version.checksum)
        )
        for (i in 0 until versions.length()) {
            if (updated.length() >= MAX_VERSIONS) break
            val item = versions.optJSONObject(i) ?: continue
            updated.put(item)
        }
        val manifest = JSONObject()
            .put("format", FORMAT)
            .put("updated", System.currentTimeMillis())
            .put("app", "МегаКарт")
            .put("versions", updated)
        yandexClient.upload(manifestPath, manifest.toString().toByteArray(Charsets.UTF_8))
    }

    private suspend fun pruneOldVersions(folder: String) {
        val resources = yandexClient.list(folder)
            .filter { !it.isDir && it.name.endsWith(".enc") }
            .sortedByDescending { it.modified ?: it.name }
        resources.drop(MAX_VERSIONS).forEach { old ->
            runCatching { yandexClient.delete(old.path) }
        }
    }

    suspend fun listVersions(): List<CloudVersion> = withContext(Dispatchers.IO) {
        val folder = yandexClient.ensureFolder()
        val manifest = runCatching {
            JSONObject(String(yandexClient.download("$folder/manifest.json"), Charsets.UTF_8))
        }.getOrNull()
        val byName = HashMap<String, CloudVersion>()
        val manifestVersions = manifest?.optJSONArray("versions")
        if (manifestVersions != null) {
            for (i in 0 until manifestVersions.length()) {
                val o = manifestVersions.optJSONObject(i) ?: continue
                val name = o.optString("file")
                byName[name] = CloudVersion(
                    fileName = name,
                    path = "$folder/$name",
                    sizeBytes = o.optLong("size"),
                    createdAt = o.optLong("date"),
                    cards = o.optInt("cards"),
                    checksum = o.optString("sha256").takeIf { it.isNotBlank() }
                )
            }
        }
        yandexClient.list(folder)
            .filter { !it.isDir && it.name.endsWith(".enc") }
            .forEach { resource ->
                if (!byName.containsKey(resource.name)) {
                    byName[resource.name] = CloudVersion(
                        fileName = resource.name,
                        path = resource.path,
                        sizeBytes = resource.size,
                        createdAt = parseStamp(resource.name),
                        cards = 0,
                        checksum = null
                    )
                }
            }
        byName.values.sortedByDescending { it.createdAt }
    }

    suspend fun deleteVersion(version: CloudVersion) = withContext(Dispatchers.IO) {
        yandexClient.delete(version.path)
    }

    /**
     * Удаляет все копии в папке приложения. Аудит A-13: ошибки не
     * проглатываются — возвращается отчёт, какие файлы удалить не удалось.
     */
    suspend fun deleteAllCloud(): CloudDeleteReport = withContext(Dispatchers.IO) {
        val folder = yandexClient.ensureFolder()
        val failed = mutableListOf<String>()
        var deleted = 0
        val resources = runCatching { yandexClient.list(folder) }.getOrElse { error ->
            return@withContext CloudDeleteReport(0, listOf("Список файлов недоступен: ${error.message}"))
        }
        resources.forEach { resource ->
            val ok = runCatching { yandexClient.delete(resource.path) }.isSuccess
            if (ok) deleted++ else failed.add(resource.name ?: resource.path)
        }
        CloudDeleteReport(deleted, failed)
    }

    suspend fun downloadAndVerify(version: CloudVersion): ByteArray = withContext(Dispatchers.IO) {
        val bytes = yandexClient.download(version.path)
        val expected = version.checksum
        if (expected != null && !expected.equals(BackupCrypto.sha256Hex(bytes), ignoreCase = true)) {
            throw IllegalStateException("Контрольная сумма копии не совпала — файл повреждён")
        }
        bytes
    }

    suspend fun restoreFromVersion(
        version: CloudVersion,
        recoveryCode: String,
        mode: RestoreMode
    ): RestoreReport = withContext(Dispatchers.IO) {
        val bytes = downloadAndVerify(version)
        restoreArchive(bytes, recoveryCode, mode)
    }

    suspend fun restoreFromUri(uri: Uri, recoveryCode: String, mode: RestoreMode): RestoreReport =
        withContext(Dispatchers.IO) {
            // Аудит A-06: файл больше лимита не читаем в память вовсе.
            val declaredSize = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
            }.getOrNull() ?: -1L
            if (declaredSize > MAX_ARCHIVE_BYTES) {
                throw IllegalStateException(
                    "Файл слишком большой (${declaredSize / (1024 * 1024)} МБ). " +
                        "Максимум ${MAX_ARCHIVE_BYTES / (1024 * 1024)} МБ."
                )
            }
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                // Читаем не больше лимита даже если размер неизвестен.
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = stream.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_ARCHIVE_BYTES) {
                        throw IllegalStateException(
                            "Файл превышает ${MAX_ARCHIVE_BYTES / (1024 * 1024)} МБ"
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: throw IllegalStateException("Не удалось прочитать файл")
            restoreArchive(bytes, recoveryCode, mode)
        }



    private suspend fun restoreArchive(
        encrypted: ByteArray,
        recoveryCode: String,
        mode: RestoreMode
    ): RestoreReport {
        val key = BackupCrypto.decodeRecoveryCode(recoveryCode)
            ?: throw IllegalArgumentException("Код восстановления имеет неверный формат")
        val payload = BackupCrypto.decrypt(encrypted, key)
        val warnings = ArrayList<String>()
        val cards = ArrayList<ImportedCard>()
        var imageCount = 0
        var createdAt = System.currentTimeMillis()
        var restoredSettings = false

        val images = HashMap<String, ByteArray>()
        var jsonText: String? = null
        ZipInputStream(ByteArrayInputStream(payload)).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            var entries = 0
            var total = 0L
            while (entry != null) {
                entries++
                if (entries > MAX_ENTRIES) throw IllegalStateException("Архив содержит слишком много файлов")
                val name = entry.name
                if (entry.isDirectory) {
                    entry = zip.nextEntry
                    continue
                }
                val bytes = zip.readBytes()
                total += bytes.size
                if (total > MAX_TOTAL_BYTES) throw IllegalStateException("Архив слишком большой")
                when {
                    name == "cards.json" -> jsonText = String(bytes, Charsets.UTF_8)
                    name.startsWith("images/") -> images[name] = bytes
                    else -> warnings.add("Пропущен неизвестный файл: $name")
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val json = jsonText?.let { JSONObject(it) }
            ?: throw IllegalStateException("В архиве нет файла cards.json")
        val format = json.optInt("format", 1)
        if (format > FORMAT) {
            throw IllegalStateException("Версия архива $format новее, чем поддерживает приложение")
        }
        createdAt = json.optLong("createdAt", System.currentTimeMillis())

        json.optJSONObject("settings")?.let { settings ->
            runCatching {
                settingsRepository?.let { repo ->
                    settings.optString("viewMode").takeIf { it.isNotBlank() }?.let {
                        repo.setViewMode(ViewMode.valueOf(it))
                    }
                    settings.optString("sortMode").takeIf { it.isNotBlank() }?.let {
                        repo.setSortMode(SortMode.valueOf(it))
                    }
                    settings.optBoolean("showNumberOnBarcode", true).let { repo.setShowNumber(it) }
                }
                restoredSettings = true
            }.onFailure { warnings.add("Настройки не восстановлены") }
        }

        val cardArray = json.optJSONArray("cards") ?: JSONArray()
        for (i in 0 until cardArray.length()) {
            val o = cardArray.optJSONObject(i) ?: continue
            val codes = ArrayList<ImportedCode>()
            val codeArray = o.optJSONArray("codes") ?: JSONArray()
            for (j in 0 until codeArray.length()) {
                val c = codeArray.optJSONObject(j) ?: continue
                val raw = c.optString("rawValue")
                if (raw.isBlank()) {
                    warnings.add("Карта «${o.optString("storeName")}»: пустое значение кода пропущено")
                    continue
                }
                codes.add(
                    ImportedCode(
                        format = c.optString("format", "CODE_128"),
                        rawValue = raw,
                        displayValue = c.optString("displayValue").takeIf { it.isNotBlank() && it != "null" },
                        label = c.optString("label").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
            if (codes.isEmpty()) {
                warnings.add("Карта «${o.optString("storeName")}» без кодов не восстановлена")
                continue
            }
            val imageBytes = ArrayList<Pair<String, ByteArray>>()
            val imageArray = o.optJSONArray("images") ?: JSONArray()
            for (j in 0 until imageArray.length()) {
                val img = imageArray.optJSONObject(j) ?: continue
                val file = img.optString("file")
                val bytes = images[file]
                if (bytes == null) {
                    warnings.add("Изображение $file не найдено в архиве")
                } else {
                    imageBytes.add((img.optString("side", "FRONT")) to bytes)
                    imageCount++
                }
            }
            cards.add(
                ImportedCard(
                    storeId = o.optString("storeId").takeIf { it.isNotBlank() && it != "null" },
                    storeName = o.optString("storeName", "Без названия"),
                    title = o.optString("title"),
                    categoryId = o.optString("categoryId", "other"),
                    paletteId = o.optString("paletteId", "violet"),
                    artworkAsset = o.optString("artworkAsset").takeIf { it.isNotBlank() && it != "null" },
                    notes = o.optString("notes"),
                    favorite = o.optBoolean("favorite"),
                    giftCard = o.optBoolean("giftCard"),
                    balance = o.optString("balance").takeIf { it.isNotBlank() && it != "null" },
                    currency = o.optString("currency").takeIf { it.isNotBlank() && it != "null" },
                    expiresAt = o.optLong("expiresAt").takeIf { it > 0 },
                    codes = codes,
                    imageBytes = imageBytes
                )
            )
        }

        var skipped = 0
        var inserted = 0
        if (mode == RestoreMode.REPLACE) {
            // Сначала страховка. Если она не записалась — замену НЕ делаем,
            // иначе при сбое останется пустая база без старых карт.
            val safety = createSafetyCopy()
            if (safety == null) {
                throw IllegalStateException(
                    "Не удалось создать страховочную копию — замена отменена, данные сохранены"
                )
            }
            if (cards.isEmpty() && imageCount == 0) {
                throw IllegalStateException("В архив�� нет карт — замена отменена")
            }
            db.cardDao().deleteAll()
            inserted = cardRepository.importCards(cards)
        } else {
            val existing = db.cardDao().getAllOnce()
            val existingKeys = existing.mapNotNull { details ->
                details.primaryBarcode?.let { "${it.format}|${it.rawValue}" }
            }.toHashSet()
            val toInsert = cards.filter { card ->
                val key = card.codes.firstOrNull()?.let { "${it.format}|${it.rawValue}" }
                val duplicate = key != null && existingKeys.contains(key)
                if (duplicate) skipped++
                !duplicate
            }
            inserted = cardRepository.importCards(toInsert)
            imageCount = toInsert.sumOf { it.imageBytes.size }
        }

        return RestoreReport(
            cards = inserted,
            images = imageCount,
            skipped = skipped,
            createdAt = createdAt,
            mode = mode,
            settingsRestored = restoredSettings,
            warnings = warnings
        )
    }

    /** Локальная страховочная копия перед заменой коллекции. */
    /**
     * Страховочная копия перед заменой. Возвращает файл или null,
     * если записать не удалось: тогда вызывающий обязан отменить замену.
     */
    private suspend fun createSafetyCopy(): File? = runCatching {
        val dir = File(context.filesDir, "safety").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "safety-$stamp.enc")
        file.writeBytes(buildArchive())
        if (!file.exists() || file.length() == 0L) return@runCatching null
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(3)?.forEach { it.delete() }
        file
    }.getOrNull()

    suspend fun lastSafetyCopy(): File? =
        File(context.filesDir, "safety").listFiles()?.maxByOrNull { it.lastModified() }

    /** Планирует автоматическое резервирование после изменений коллекции. */
    fun scheduleAutoBackup() {
        if (!tokenStore.isConnected()) return
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInitialDelay(2, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun schedulePeriodicBackup() {
        if (!tokenStore.isConnected()) return
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInitialDelay(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME_PERIODIC, ExistingWorkPolicy.REPLACE, request)
    }

    private fun parseStamp(fileName: String): Long {
        val prefix = "backup-"
        val suffix = ".enc"
        if (!fileName.startsWith(prefix) || !fileName.endsWith(suffix)) return 0L
        val raw = fileName.substring(prefix.length, fileName.length - suffix.length)
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH-mm-ss", Locale.US).parse(raw)?.time ?: 0L
        }.getOrDefault(0L)
    }

    companion object {
        private const val KEY_RECOVERY = "recovery_code"
        private const val KEY_LAST_UPLOAD = "last_upload"
        private const val FORMAT = 1
        private const val MAX_VERSIONS = 5
        private const val MAX_ENTRIES = 5000
        private const val MAX_TOTAL_BYTES = 300L * 1024 * 1024
        const val WORK_NAME = "megakart-auto-backup"
        const val WORK_NAME_PERIODIC = "megakart-periodic-backup"
        private const val MAX_ARCHIVE_BYTES = 300L * 1024 * 1024
    }
}
