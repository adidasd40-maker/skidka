package ru.bereza.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Контракт синхронизации телефона с часами.
 *
 * Телефон — единственный источник правды: он собирает снимок коллекции
 * и кладёт его в Wear Data Layer. Часы только читают и показывают.
 * Схема версионируется, чтобы старая сборка часов не падала на новых полях.
 */
@Serializable
data class SyncedCard(
    val id: String,
    @SerialName("store") val storeName: String,
    @SerialName("cat") val categoryId: String? = null,
    @SerialName("value") val codeValue: String,
    @SerialName("format") val codeFormat: String,
    @SerialName("color") val colorArgb: Long = 0xFF1E88E5,
    val favorite: Boolean = false,
    @SerialName("updated") val updatedAt: Long = 0L
)

@Serializable
data class SyncedCollection(
    @SerialName("schema") val schemaVersion: Int = SCHEMA_VERSION,
    @SerialName("phoneUpdated") val phoneUpdatedAt: Long = 0L,
    @SerialName("cards") val cards: List<SyncedCard> = emptyList()
) {
    companion object {
        /** Версия схемы: меняется при несовместимых правках полей. */
        const val SCHEMA_VERSION = 1

        /** DataItem со снимком коллекции. */
        const val PATH_SNAPSHOT = "/skidka/snapshot"

        /** Префикс DataItem с обложкой карты: /skidka/image/{id}. */
        const val PATH_IMAGE_PREFIX = "/skidka/image/"

        /** Запрос полной синхронизации: часы → телефон. */
        const val PATH_REQUEST_SYNC = "/skidka/request-sync"

        /** Сигнал очистки данных: телефон → часы. */
        const val PATH_WIPE = "/skidka/wipe"

        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun encode(collection: SyncedCollection): String = json.encodeToString(collection)

        fun decode(raw: String): SyncedCollection = json.decodeFromString(raw)
    }
}
