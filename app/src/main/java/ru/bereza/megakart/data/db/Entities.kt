package ru.bereza.megakart.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Карта пользователя. Значения штрихкодов хранятся отдельно (BarcodeEntity),
 * чтобы одна карточка могла содержать несколько кодов.
 */
@Entity(
    tableName = "cards",
    indices = [Index("categoryId"), Index("favorite"), Index("updatedAt"), Index("storeId")]
)
data class CardEntity(
    @PrimaryKey val id: String,
    val storeId: String? = null,
    val storeName: String,
    val title: String = "",
    val categoryId: String = "other",
    val paletteId: String = "violet",
    val notes: String = "",
    val favorite: Boolean = false,
    val sortOrder: Int = 0,
    val cardNumberText: String? = null,
    val logoPath: String? = null,
    /** Фирменный макет карты из локальной библиотеки оформления (assets/cards). */
    val artworkAsset: String? = null,

    /** Свой макет из галереи (путь к файлу), приоритетнее фирменного. */
    val customArt: String? = null,
    val giftCard: Boolean = false,
    val balance: String? = null,
    val currency: String? = null,
    val expiresAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastUsedAt: Long = 0L,
    val version: Long = 1L,
    val deleted: Boolean = false
)

@Entity(
    tableName = "barcodes",
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("cardId"), Index("rawValue")]
)
data class BarcodeEntity(
    @PrimaryKey val id: String,
    val cardId: String,
    val format: String,
    val rawValue: String,
    val displayValue: String? = null,
    val label: String? = null,
    val isPrimary: Boolean = false,
    val sequence: Int = 0,
    val sourceImagePath: String? = null
)

@Entity(
    tableName = "card_images",
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("cardId")]
)
data class CardImageEntity(
    @PrimaryKey val id: String,
    val cardId: String,
    /** FRONT — лицевая сторона, BACK — обратная, EXTRA — прочие изображения. */
    val side: String,
    val path: String,
    val mimeType: String = "image/jpeg",
    val sizeBytes: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

/** Каталог магазинов: локальная копия обновляемого справочника. */
@Entity(tableName = "stores", indices = [Index(value = ["name"], unique = false)])
data class StoreEntity(
    @PrimaryKey val id: String,
    val name: String,
    val normalizedName: String,
    val aliases: String = "",
    val categoryId: String = "other",
    val paletteId: String = "violet",
    val countryCode: String = "RU",
    val cardTypeHint: String = "",
    val logoAsset: String? = null,
    /** Макет карты по умолчанию для этого магазина. */
    val artworkAsset: String? = null,
    val custom: Boolean = false,
    val popular: Boolean = false,
    val usageCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Точка магазина, привязанная пользователем к карте.
 * Координаты хранятся в зашифрованном виде и никогда не покидают устройство.
 */
@Entity(
    tableName = "card_locations",
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("cardId")]
)
data class CardLocationEntity(
    @PrimaryKey val id: String,
    val cardId: String,
    /** Шифртекст широты (Android Keystore, AES-256-GCM). */
    val latitude: String,
    /** Шифртекст долготы. */
    val longitude: String,
    val radiusMeters: Int = 45,
    val label: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class CardWithDetails(
    @Embedded val card: CardEntity,
    @Relation(parentColumn = "id", entityColumn = "cardId")
    val barcodes: List<BarcodeEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "cardId")
    val images: List<CardImageEntity> = emptyList()
) {
    val primaryBarcode: BarcodeEntity?
        get() = barcodes.firstOrNull { it.isPrimary } ?: barcodes.minByOrNull { it.sequence }

    val frontImage: CardImageEntity?
        get() = images.firstOrNull { it.side == "FRONT" }

    val backImage: CardImageEntity?
        get() = images.firstOrNull { it.side == "BACK" }
}

/** Категории карт — соответствуют привычным разделам кошелька. */
data class CardCategory(
    val id: String,
    val title: String,
    val emoji: String
)

val defaultCategories: List<CardCategory> = listOf(
    CardCategory("grocery", "Продукты", "🛒"),
    CardCategory("pharmacy", "Аптеки", "💊"),
    CardCategory("fuel", "АЗС", "⛽"),
    CardCategory("fashion", "Одежда", "👕"),
    CardCategory("electronics", "Электроника", "💻"),
    CardCategory("restaurants", "Кафе и рестораны", "🍔"),
    CardCategory("beauty", "Красота", "💅"),
    CardCategory("home", "Дом и ремонт", "🏠"),
    CardCategory("entertainment", "Развлечения", "🎟️"),
    CardCategory("travel", "Путешествия", "✈️"),
    CardCategory("gift", "Подарочные карты", "🎁"),
    CardCategory("other", "Другое", "🏷️")
)

fun categoryTitle(id: String): String = defaultCategories.firstOrNull { it.id == id }?.title ?: "Другое"

fun categoryEmoji(id: String): String = defaultCategories.firstOrNull { it.id == id }?.emoji ?: "🏷️"
