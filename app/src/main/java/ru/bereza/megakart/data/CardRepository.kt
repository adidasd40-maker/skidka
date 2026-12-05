package ru.bereza.megakart.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

import ru.bereza.megakart.data.db.BarcodeEntity
import ru.bereza.megakart.data.db.CardEntity
import ru.bereza.megakart.data.db.CardImageEntity
import ru.bereza.megakart.data.db.CardWithDetails
import ru.bereza.megakart.data.db.MegaKartDatabase
import java.util.UUID

data class CodeDraft(
    val id: String = UUID.randomUUID().toString(),
    val format: String,
    val rawValue: String,
    val label: String? = null,
    val displayValue: String? = null,
    val isPrimary: Boolean = false
)

data class CardDraft(
    val id: String? = null,
    val storeId: String? = null,
    val storeName: String = "",
    val title: String = "",
    val categoryId: String = "other",
    val paletteId: String = "violet",
    val notes: String = "",
    val favorite: Boolean = false,
    val cardNumberText: String? = null,
    val artworkAsset: String? = null,
    val giftCard: Boolean = false,
    val balance: String? = null,
    val currency: String? = null,
    val expiresAt: Long? = null,
    val codes: List<CodeDraft> = emptyList(),
    val newFrontUri: Uri? = null,
    /** Свой макет из галереи. */
    val newArtworkUri: Uri? = null,
    /** Готовый обрезанный макет (после кадрирования). */
    val newArtworkBitmap: android.graphics.Bitmap? = null,
    val clearArtwork: Boolean = false,
    /** Своё фото выбрано как основное оформление. */
    val useCustomArt: Boolean = false,
    val newBackUri: Uri? = null,
    val existingFrontPath: String? = null,
    val existingBackPath: String? = null,
    val removeFront: Boolean = false,
    val removeBack: Boolean = false
) {
    fun isValid(): Boolean = storeName.isNotBlank() || title.isNotBlank()
}

/**
 * Единая точка работы с коллекцией карт: создание, изменение, удаление,
 * поиск, дубликаты. Все операции локальные и выполняются без сети.
 */
class CardRepository(
    private val context: Context,
    private val db: MegaKartDatabase,
    private val imageStore: ImageStore
) {
    private val cardDao = db.cardDao()

    val cards: Flow<List<CardWithDetails>> = cardDao.observeAll()

    fun observeCard(id: String): Flow<CardWithDetails?> = cardDao.observeById(id)

    suspend fun getCard(id: String): CardWithDetails? = cardDao.getById(id)

    suspend fun save(draft: CardDraft, usageBumpStoreId: String? = null): String =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val existing = draft.id?.let { cardDao.getById(it) }
            val id = draft.id ?: UUID.randomUUID().toString()
            val previous = existing?.card

            val card = CardEntity(
                id = id,
                storeId = draft.storeId ?: previous?.storeId,
                storeName = draft.storeName.ifBlank { draft.title },
                title = draft.title,
                categoryId = draft.categoryId,
                paletteId = draft.paletteId,
                notes = draft.notes,
                favorite = draft.favorite,
                sortOrder = previous?.sortOrder ?: nextSortOrder(),
                cardNumberText = draft.cardNumberText,
                logoPath = previous?.logoPath,
                // Явно снятый макет не восстанавливаем из прошлой версии карты.
                artworkAsset = if (draft.clearArtwork) draft.artworkAsset else
                    (draft.artworkAsset ?: previous?.artworkAsset),
                customArt = if (draft.clearArtwork) null else previous?.customArt,
                giftCard = draft.giftCard,
                balance = draft.balance,
                currency = draft.currency,
                expiresAt = draft.expiresAt,
                createdAt = previous?.createdAt ?: now,
                updatedAt = now,
                lastUsedAt = previous?.lastUsedAt ?: 0L,
                version = (previous?.version ?: 0L) + 1,
                deleted = false
            )
            cardDao.upsertCard(card)

            // Своё фото приходит в черновике — файл уже сохранён при выборе,
            // поэтому не удаляем его при снятии фирменного макета.
            var savedCustom = card.customArt
            if (draft.clearArtwork) {
                // Снимаем только фирменный макет, если своего снимка нет.
                if (draft.newArtworkBitmap == null && draft.newArtworkUri == null) {
                    imageStore.delete(previous?.customArt)
                    savedCustom = null
                }
                cardDao.upsertCard(card.copy(artworkAsset = null, customArt = savedCustom))
            }
            draft.newArtworkBitmap?.let { bitmap ->
                val bytes = java.io.ByteArrayOutputStream().use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                    out.toByteArray()
                }
                imageStore.savePng(bytes, id, "CUSTOM")?.let { path ->
                    imageStore.delete(previous?.customArt)
                    // Свой макет главнее фирменного — иначе он не покажется.
                    savedCustom = path
                    cardDao.upsertCard(card.copy(customArt = path, artworkAsset = null))
                }
            }
            draft.newArtworkUri?.let { uri ->
                imageStore.saveCardImage(uri, id, "CUSTOM")?.let { path ->
                    imageStore.delete(previous?.customArt)
                    savedCustom = path
                    cardDao.upsertCard(card.copy(customArt = path, artworkAsset = null))
                }
            }

            // Штрихкоды: полная синхронизация состава карточки.
            cardDao.deleteBarcodesOf(id)
            val codes = draft.codes.filter { it.rawValue.isNotBlank() }
            if (codes.isNotEmpty()) {
                val primaryIndex = codes.indexOfFirst { it.isPrimary }.let { if (it < 0) 0 else it }
                cardDao.upsertBarcodes(
                    codes.mapIndexed { index, code ->
                        BarcodeEntity(
                            id = code.id,
                            cardId = id,
                            format = code.format,
                            rawValue = code.rawValue,
                            displayValue = code.displayValue,
                            label = code.label,
                            isPrimary = index == primaryIndex,
                            sequence = index
                        )
                    }
                )
            }

            // Изображения.
            if (draft.removeFront) {
                cardDao.deleteImagesOfSide(id, "FRONT")
                imageStore.delete(existing?.frontImage?.path)
            }
            if (draft.removeBack) {
                cardDao.deleteImagesOfSide(id, "BACK")
                imageStore.delete(existing?.backImage?.path)
            }
            draft.newFrontUri?.let { uri ->
                imageStore.saveCardImage(uri, id, "FRONT")?.let { path ->
                    cardDao.deleteImagesOfSide(id, "FRONT")
                    cardDao.upsertImages(listOf(CardImageEntity(UUID.randomUUID().toString(), id, "FRONT", path)))
                }
            }
            draft.newBackUri?.let { uri ->
                imageStore.saveCardImage(uri, id, "BACK")?.let { path ->
                    cardDao.deleteImagesOfSide(id, "BACK")
                    cardDao.upsertImages(listOf(CardImageEntity(UUID.randomUUID().toString(), id, "BACK", path)))
                }
            }

            usageBumpStoreId?.let { runCatching { db.storeDao().bumpUsage(it) } }
            id
        }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        val existing = cardDao.getById(id)
        existing?.images?.forEach { imageStore.delete(it.path) }
        cardDao.softDelete(id, System.currentTimeMillis())
    }

    /** Полная очистка локальной коллекции (вместе с фотографиями). */
    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        cardDao.getAllOnce().forEach { details ->
            details.images.forEach { imageStore.delete(it.path) }
        }
        cardDao.deleteAll()
    }

    suspend fun toggleFavorite(id: String, favorite: Boolean) = withContext(Dispatchers.IO) {
        cardDao.setFavorite(id, favorite, System.currentTimeMillis())
    }

    suspend fun markUsed(id: String) = withContext(Dispatchers.IO) {
        cardDao.markUsed(id, System.currentTimeMillis())
    }

    /** Переставляет карты вручную: порядок в списке сохраняется по sortOrder. */
    suspend fun reorder(idsInOrder: List<String>) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        idsInOrder.forEachIndexed { index, id -> cardDao.setSortOrder(id, index, now) }
    }

    /** Делает выбранный код основным и поднимает его первым в списке. */
    suspend fun setPrimaryBarcode(cardId: String, barcodeId: String) = withContext(Dispatchers.IO) {
        cardDao.clearPrimary(cardId)
        cardDao.markPrimary(barcodeId)
        cardDao.barcodesOf(cardId)
            .sortedBy { if (it.id == barcodeId) 0 else 1 }
            .forEachIndexed { index, barcode -> cardDao.setSequence(barcode.id, index) }
    }

    /** Смена фирменного макета карты; попадает в резервную копию вместе с картой. */
    suspend fun setArtwork(cardId: String, assetPath: String?) = withContext(Dispatchers.IO) {
        val current = cardDao.getById(cardId)?.card ?: return@withContext
        cardDao.upsertCard(
            current.copy(
                artworkAsset = assetPath,
                updatedAt = System.currentTimeMillis(),
                version = current.version + 1
            )
        )
    }
    /**
     * Ставит пользовательский макет как обложку карты. Фирменный макет
     * сбрасывается, иначе он перекрывает пользовательский при отрисовке.
     */
    suspend fun setCustomCover(cardId: String, relativePath: String) = withContext(Dispatchers.IO) {
        val existing = cardDao.getById(cardId) ?: return@withContext
        cardDao.deleteImagesOfSide(cardId, "FRONT")
        cardDao.upsertImages(
            listOf(CardImageEntity(UUID.randomUUID().toString(), cardId, "FRONT", relativePath))
        )
        cardDao.upsertCard(
            existing.card.copy(
                artworkAsset = null,
                updatedAt = System.currentTimeMillis(),
                version = existing.card.version + 1
            )
        )
    }

    /** Убирает пользовательский макет, возвращая карту к выбранной палитре. */
    suspend fun clearCustomCover(cardId: String) = withContext(Dispatchers.IO) {
        val existing = cardDao.getById(cardId) ?: return@withContext
        cardDao.deleteImagesOfSide(cardId, "FRONT")
        imageStore.delete(existing.frontImage?.path)
        cardDao.upsertCard(
            existing.card.copy(
                updatedAt = System.currentTimeMillis(),
                version = existing.card.version + 1
            )
        )
    }

    /** Ставит свой макет (файл PNG/JPEG) как оформление карты. */
    suspend fun setCustomArt(cardId: String, relativePath: String) = withContext(Dispatchers.IO) {
        val existing = cardDao.getById(cardId) ?: return@withContext
        imageStore.delete(existing.card.customArt)
        cardDao.upsertCard(
            existing.card.copy(
                customArt = relativePath,
                updatedAt = System.currentTimeMillis(),
                version = existing.card.version + 1
            )
        )
    }

    /** Убирает свой макет: карта вернётся к фирменному или к палитре. */
    suspend fun clearCustomArt(cardId: String) = withContext(Dispatchers.IO) {
        val existing = cardDao.getById(cardId) ?: return@withContext
        imageStore.delete(existing.card.customArt)
        cardDao.upsertCard(
            existing.card.copy(
                customArt = null,
                updatedAt = System.currentTimeMillis(),
                version = existing.card.version + 1
            )
        )
    }

    suspend fun count(): Int = cardDao.count()

    suspend fun findByCode(value: String, format: String): BarcodeEntity? =
        cardDao.findBarcode(value, format)

    /** Название магазина карты с таким же кодом — для предупреждения о дубликате. */
    suspend fun findDuplicateStoreName(value: String, format: String, excludeCardId: String?): String? =
        cardDao.findDuplicateStoreName(value, format, excludeCardId)

    /**
     * Импорт набора карт одной транзакцией: при сбое коллекция остаётся прежней.
     * Возвращает количество созданных карт.
     */
    suspend fun importCards(cards: List<ImportedCard>): Int = withContext(Dispatchers.IO) {
        if (cards.isEmpty()) return@withContext 0
        val now = System.currentTimeMillis()
        var order = nextSortOrder()
        val cardEntities = ArrayList<CardEntity>(cards.size)
        val barcodeEntities = ArrayList<BarcodeEntity>()
        val imageEntities = ArrayList<CardImageEntity>()

        cards.forEach { imported ->
            val id = UUID.randomUUID().toString()
            cardEntities.add(
                CardEntity(
                    id = id,
                    storeId = imported.storeId,
                    storeName = imported.storeName,
                    title = imported.title,
                    categoryId = imported.categoryId,
                    paletteId = imported.paletteId,
                    artworkAsset = imported.artworkAsset,
                    notes = imported.notes,
                    favorite = imported.favorite,
                    sortOrder = order++,
                    giftCard = imported.giftCard,
                    balance = imported.balance,
                    currency = imported.currency,
                    expiresAt = imported.expiresAt,
                    createdAt = now,
                    updatedAt = now,
                    version = 1
                )
            )
            imported.codes.forEachIndexed { index, code ->
                barcodeEntities.add(
                    BarcodeEntity(
                        id = UUID.randomUUID().toString(),
                        cardId = id,
                        format = code.format,
                        rawValue = code.rawValue,
                        displayValue = code.displayValue,
                        label = code.label,
                        isPrimary = index == 0,
                        sequence = index
                    )
                )
            }
            imported.imageBytes.forEach { (side, bytes) ->
                val path = imageStore.saveRawImage(bytes, id, side)
                if (path != null) {
                    imageEntities.add(
                        CardImageEntity(
                            id = UUID.randomUUID().toString(),
                            cardId = id,
                            side = side,
                            path = path,
                            sizeBytes = bytes.size.toLong()
                        )
                    )
                }
            }
        }

        cardDao.insertImported(cardEntities, barcodeEntities, imageEntities)
        cardEntities.size
    }

    private suspend fun nextSortOrder(): Int = (cardDao.count() + 1) * 10

    suspend fun quickSearch(query: String): List<CardEntity> =
        cardDao.quickSearch("%${query.trim()}%")
}

/** Промежуточная модель импорта (Stocard, резервная копия, ручной ввод). */
data class ImportedCard(
    val storeId: String?,
    val storeName: String,
    val title: String = "",
    val categoryId: String = "other",
    val paletteId: String = "violet",
    val artworkAsset: String? = null,
    val notes: String = "",
    val favorite: Boolean = false,
    val giftCard: Boolean = false,
    val balance: String? = null,
    val currency: String? = null,
    val expiresAt: Long? = null,
    val codes: List<ImportedCode> = emptyList(),
    val imageBytes: List<Pair<String, ByteArray>> = emptyList(),
    val sourceId: String? = null
)

data class ImportedCode(
    val format: String,
    val rawValue: String,
    val displayValue: String? = null,
    val label: String? = null,
    /** Формат не был указан в источнике и определён по виду значения. */
    val formatGuessed: Boolean = false
)
