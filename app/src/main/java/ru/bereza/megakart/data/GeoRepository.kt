package ru.bereza.megakart.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ru.bereza.megakart.data.db.CardLocationDao
import ru.bereza.megakart.data.db.CardLocationEntity
import ru.bereza.megakart.util.GeoPoint
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class SavedPoint(
    val id: String,
    val cardId: String,
    val point: GeoPoint,
    val radiusMeters: Int,
    val label: String?,
    val createdAt: Long
)

data class NearbyHit(
    val cardId: String,
    val distanceMeters: Double,
    val point: SavedPoint
)

/**
 * Локальные геоточки магазинов.
 *
 * Координаты шифруются ключом Android Keystore перед записью в базу, поэтому
 * даже копия файла базы не раскрывает, где бывает пользователь. Наружу ничего
 * не передаётся: сравнение с текущей позицией выполняется на устройстве.
 */
class GeoRepository(private val dao: CardLocationDao) {

    suspend fun add(
        cardId: String,
        point: GeoPoint,
        label: String? = null,
        radiusMeters: Int = DEFAULT_RADIUS_METERS
    ): SavedPoint? = withContext(Dispatchers.IO) {
        runCatching {
            val entity = CardLocationEntity(
                id = UUID.randomUUID().toString(),
                cardId = cardId,
                latitude = LocalCipher.encrypt(point.latitude.toString()),
                longitude = LocalCipher.encrypt(point.longitude.toString()),
                radiusMeters = radiusMeters.coerceIn(20, 500),
                label = label?.takeIf { it.isNotBlank() },
                createdAt = System.currentTimeMillis()
            )
            dao.upsert(entity)
            entity.toSavedPoint()
        }.getOrNull()
    }

    suspend fun forCard(cardId: String): List<SavedPoint> = withContext(Dispatchers.IO) {
        dao.forCard(cardId).mapNotNull { it.toSavedPoint() }
    }

    /** Живой список точек: обновляется при изменении базы (в том числе из других экранов). */
    fun observeForCard(cardId: String): kotlinx.coroutines.flow.Flow<List<SavedPoint>> =
        dao.observeForCard(cardId).map { entities -> entities.mapNotNull { it.toSavedPoint() } }

    suspend fun all(): List<SavedPoint> = withContext(Dispatchers.IO) {
        dao.all().mapNotNull { it.toSavedPoint() }
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        dao.delete(id)
    }

    suspend fun deleteForCard(cardId: String) = withContext(Dispatchers.IO) {
        dao.deleteForCard(cardId)
    }

    /**
     * Карты, рядом с которыми находится пользователь.
     *
     * У одной карты может быть несколько точек (например, пять «Магнитов» по
     * дороге). В результат попадает одна строка на карту — ближайшая точка.
     */
    fun nearby(points: List<SavedPoint>, current: GeoPoint): List<NearbyHit> =
        GeoMath.nearby(points, current)

    private fun CardLocationEntity.toSavedPoint(): SavedPoint? {
        val lat = LocalCipher.decrypt(latitude)?.toDoubleOrNull() ?: return null
        val lon = LocalCipher.decrypt(longitude)?.toDoubleOrNull() ?: return null
        return SavedPoint(
            id = id,
            cardId = cardId,
            point = GeoPoint(lat, lon),
            radiusMeters = radiusMeters,
            label = label,
            createdAt = createdAt
        )
    }

    companion object {
        const val DEFAULT_RADIUS_METERS = 45

        /** Сколько точек можно привязать к одной карте. */
        const val MAX_POINTS_PER_CARD = 10
    }
}

/** Чистая геометрия: используется и в приложении, и в модульных тестах. */
object GeoMath {

    /** Расстояние по формуле гаверсинуса, в метрах. */
    fun distanceMeters(from: GeoPoint, to: GeoPoint): Double {
        val earthRadius = 6_371_000.0
        val dLat = Math.toRadians(to.latitude - from.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(from.latitude)) * cos(Math.toRadians(to.latitude)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadius * c
    }

    fun nearby(points: List<SavedPoint>, current: GeoPoint): List<NearbyHit> =
        points.mapNotNull { saved ->
            val distance = distanceMeters(current, saved.point)
            if (distance <= saved.radiusMeters) NearbyHit(saved.cardId, distance, saved) else null
        }
            .groupBy { it.cardId }
            .map { (_, hits) -> hits.minBy { it.distanceMeters } }
            .sortedBy { it.distanceMeters }
}
