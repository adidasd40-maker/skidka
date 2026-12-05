package ru.bereza.megakart.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {

    @Transaction
    @Query("SELECT * FROM cards WHERE deleted = 0 ORDER BY sortOrder ASC, updatedAt DESC")
    fun observeAll(): Flow<List<CardWithDetails>>

    @Transaction
    @Query("SELECT * FROM cards WHERE id = :id AND deleted = 0")
    fun observeById(id: String): Flow<CardWithDetails?>

    @Transaction
    @Query("SELECT * FROM cards WHERE id = :id AND deleted = 0")
    suspend fun getById(id: String): CardWithDetails?

    @Transaction
    @Query("SELECT * FROM cards WHERE deleted = 0")
    suspend fun getAllOnce(): List<CardWithDetails>

    @Upsert
    suspend fun upsertCard(card: CardEntity)

    @Upsert
    suspend fun upsertCards(cards: List<CardEntity>)

    @Upsert
    suspend fun upsertBarcodes(barcodes: List<BarcodeEntity>)

    @Upsert
    suspend fun upsertImages(images: List<CardImageEntity>)

    @Query("DELETE FROM barcodes WHERE cardId = :cardId")
    suspend fun deleteBarcodesOf(cardId: String)

    @Query("DELETE FROM card_images WHERE cardId = :cardId AND side = :side")
    suspend fun deleteImagesOfSide(cardId: String, side: String)

    @Query("UPDATE cards SET deleted = 1, updatedAt = :now, version = version + 1 WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("DELETE FROM cards WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("UPDATE cards SET lastUsedAt = :now WHERE id = :id")
    suspend fun markUsed(id: String, now: Long)

    @Query("UPDATE cards SET favorite = :favorite, updatedAt = :now, version = version + 1 WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, now: Long)

    @Query("UPDATE cards SET sortOrder = :order, updatedAt = :now WHERE id = :id")
    suspend fun setSortOrder(id: String, order: Int, now: Long)

    @Query("UPDATE barcodes SET isPrimary = 0 WHERE cardId = :cardId")
    suspend fun clearPrimary(cardId: String)

    @Query("UPDATE barcodes SET isPrimary = 1 WHERE id = :id")
    suspend fun markPrimary(id: String)

    @Query("UPDATE barcodes SET sequence = :sequence WHERE id = :id")
    suspend fun setSequence(id: String, sequence: Int)

    @Query("SELECT * FROM barcodes WHERE cardId = :cardId ORDER BY sequence ASC")
    suspend fun barcodesOf(cardId: String): List<BarcodeEntity>

    @Query("SELECT COUNT(*) FROM cards WHERE deleted = 0")
    suspend fun count(): Int

    @Query("DELETE FROM cards")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM barcodes")
    suspend fun barcodeCount(): Int

    @Query("SELECT * FROM barcodes WHERE rawValue = :value AND format = :format LIMIT 1")
    suspend fun findBarcode(value: String, format: String): BarcodeEntity?

    @Query(
        "SELECT cards.storeName FROM barcodes INNER JOIN cards ON cards.id = barcodes.cardId " +
            "WHERE barcodes.rawValue = :value AND barcodes.format = :format " +
            "AND cards.deleted = 0 AND cards.id != COALESCE(:excludeCardId, '') LIMIT 1"
    )
    suspend fun findDuplicateStoreName(value: String, format: String, excludeCardId: String?): String?

    @Query("SELECT * FROM cards WHERE deleted = 0 AND (storeName LIKE :q OR title LIKE :q OR notes LIKE :q) ORDER BY updatedAt DESC LIMIT 20")
    suspend fun quickSearch(q: String): List<CardEntity>

    @Update
    suspend fun update(card: CardEntity)

    /** Массовый импорт одной транзакцией: либо применяется целиком, либо не применяется вовсе. */
    @Transaction
    suspend fun insertImported(
        cards: List<CardEntity>,
        barcodes: List<BarcodeEntity>,
        images: List<CardImageEntity>
    ) {
        upsertCards(cards)
        if (barcodes.isNotEmpty()) upsertBarcodes(barcodes)
        if (images.isNotEmpty()) upsertImages(images)
    }
}

@Dao
interface CardLocationDao {

    @Query("SELECT * FROM card_locations WHERE cardId = :cardId ORDER BY createdAt DESC")
    suspend fun forCard(cardId: String): List<CardLocationEntity>

    @Query("SELECT * FROM card_locations WHERE cardId = :cardId ORDER BY createdAt DESC")
    fun observeForCard(cardId: String): kotlinx.coroutines.flow.Flow<List<CardLocationEntity>>

    @Query("SELECT * FROM card_locations")
    suspend fun all(): List<CardLocationEntity>

    @Upsert
    suspend fun upsert(location: CardLocationEntity)

    @Query("DELETE FROM card_locations WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM card_locations WHERE cardId = :cardId")
    suspend fun deleteForCard(cardId: String)
}

@Dao
interface StoreDao {

    @Query("SELECT * FROM stores ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<StoreEntity>>

    @Query("SELECT * FROM stores WHERE id = :id")
    suspend fun getById(id: String): StoreEntity?

    @Query("SELECT * FROM stores WHERE normalizedName = :name LIMIT 1")
    suspend fun findByNormalized(name: String): StoreEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(stores: List<StoreEntity>)

    @Query("SELECT COUNT(*) FROM stores")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM stores WHERE custom = 0")
    suspend fun catalogCount(): Int

    @Query("UPDATE stores SET usageCount = usageCount + 1 WHERE id = :id")
    suspend fun bumpUsage(id: String)

    @Query("SELECT * FROM stores WHERE custom = 0 ORDER BY usageCount DESC, name ASC LIMIT :limit")
    suspend fun popular(limit: Int): List<StoreEntity>

    @Query("DELETE FROM stores WHERE custom = 0")
    suspend fun clearCatalog()
}

@Dao
interface SyncDao {
    @Query("SELECT MAX(updatedAt) FROM cards")
    suspend fun lastUpdated(): Long?
}
