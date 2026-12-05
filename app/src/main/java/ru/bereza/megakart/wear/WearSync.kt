package ru.bereza.megakart.wear

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import ru.bereza.megakart.data.db.CardWithDetails
import ru.bereza.megakart.util.AppFiles
import java.io.ByteArrayOutputStream
import java.io.File
import ru.bereza.sync.SyncedCard
import ru.bereza.sync.SyncedCollection

/**
 * Отправка коллекции на часы.
 *
 * Телефон — источник правды: собираем снимок и кладём его в Wear Data Layer.
 * DataItem доставляется, даже если приложение часов закрыто, и хранится на
 * часах, пока не будет заменён новым снимком.
 */
object WearSync {

    private const val TAG = "WearSync"

    /** Цвета палитры: совпадают с CardPalette в приложении телефона. */
    private val PALETTE_COLORS = mapOf(
        "violet" to 0xFF6C3BFF,
        "crimson" to 0xFFF2545B,
        "ocean" to 0xFF1C7ED6,
        "forest" to 0xFF2F9E44,
        "sunset" to 0xFFFF9F1C,
        "plum" to 0xFFAE3EC9,
        "slate" to 0xFF495057,
        "teal" to 0xFF0CA678
    )

    /** Публикует снимок коллекции. Тихо выходит, если часов рядом нет. */
    suspend fun push(context: Context, cards: List<CardWithDetails>) = withContext(Dispatchers.IO) {
        // Аудит A-04: без явного согласия штрихкод на часы не уходит.
        val allowed = runCatching {
            val container = (context.applicationContext as ru.bereza.megakart.MegaKartApp).container
            container.settingsRepository.settings.first().watchBarcodeSync
        }.getOrDefault(false)
        if (!allowed) return@withContext
        runCatching {
            val payload = SyncedCollection(
                phoneUpdatedAt = System.currentTimeMillis(),
                cards = cards.mapNotNull { it.toSynced() }
            )
            val request = PutDataMapRequest
                .create(SyncedCollection.PATH_SNAPSHOT)
                .apply {
                    dataMap.putString(KEY_PAYLOAD, SyncedCollection.encode(payload))
                    dataMap.putLong(KEY_UPDATED_AT, payload.phoneUpdatedAt)
                }
                .asPutDataRequest()
                .setUrgent()

            val dataClient = Wearable.getDataClient(context)
            Tasks.await(dataClient.putDataItem(request))

            // Обложки отправляем отдельными элементами: снимок остаётся
            // маленьким, а картинка не упирается в лимит 100 КБ.
            cards.forEach { details ->
                val bytes = coverThumbnail(context, details) ?: return@forEach
                val cover = PutDataMapRequest
                    .create(SyncedCollection.PATH_IMAGE_PREFIX + details.card.id)
                    .apply { dataMap.putByteArray(KEY_IMAGE, bytes) }
                    .asPutDataRequest()
                    .setUrgent()
                runCatching { Tasks.await(dataClient.putDataItem(cover)) }
            }
        }.onFailure { Log.d(TAG, "часы недоступны: ${it.message}") }
    }

    private fun CardWithDetails.toSynced(): SyncedCard? {
        val barcode = primaryBarcode ?: return null
        return SyncedCard(
            id = card.id,
            storeName = card.storeName,
            categoryId = card.categoryId,
            codeValue = barcode.rawValue,
            codeFormat = barcode.format,
            colorArgb = PALETTE_COLORS[card.paletteId] ?: 0xFF1E88E5,
            favorite = card.favorite,
            updatedAt = card.updatedAt
        )
    }

    /** Уменьшенная обложка: 240 px по ширине, JPEG. Хватает для круга 1,4". */
    private fun coverThumbnail(context: Context, card: CardWithDetails): ByteArray? = runCatching {
        val bitmap = loadCoverBitmap(context, card) ?: return null
        val scaled = if (bitmap.width > 240) {
            val height = (bitmap.height * 240f / bitmap.width).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, 240, height, true)
        } else {
            bitmap
        }
        ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            out.toByteArray()
        }
    }.getOrNull()

    private fun loadCoverBitmap(context: Context, card: CardWithDetails): Bitmap? {
        val file = card.card.customArt?.let { AppFiles.resolve(context, it) }
            ?: card.frontImage?.let { AppFiles.resolve(context, it.path) }
        if (file != null) return decodeFile(file)
        val asset = card.card.artworkAsset ?: return null
        return runCatching {
            context.assets.open(asset).use { decodeStream(it) }
        }.getOrNull()
    }

    private fun decodeFile(file: File): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth)
        })
    }.getOrNull()

    private fun decodeStream(stream: java.io.InputStream): Bitmap? = runCatching {
        val bytes = stream.readBytes()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth)
        })
    }.getOrNull()

    private fun sampleSize(width: Int): Int {
        var sample = 1
        while (width / sample > 480) sample *= 2
        return sample
    }

    private const val KEY_PAYLOAD = "payload"
    private const val KEY_IMAGE = "image"
    private const val KEY_UPDATED_AT = "updatedAt"
}
