package ru.bereza.megakart.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.bereza.megakart.util.GeoPoint

/**
 * Проверка геометрии «карт рядом»: расстояние и отбор точек по радиусу.
 * Логика не зависит от Android, поэтому тестируется на JVM.
 */
class GeoMathTest {

    private val moscow = GeoPoint(55.7558, 37.6173)
    private val spb = GeoPoint(59.9390, 30.3160)

    private fun point(cardId: String, geo: GeoPoint, radius: Int = 45) = SavedPoint(
        id = "id-$cardId",
        cardId = cardId,
        point = geo,
        radiusMeters = radius,
        label = null,
        createdAt = 0L
    )

    @Test
    fun `distance between cities is realistic`() {
        val distance = GeoMath.distanceMeters(moscow, spb)
        assertTrue("Москва–Петербург около 630 км, получено $distance", distance in 600_000.0..660_000.0)
    }

    @Test
    fun `distance to itself is zero`() {
        assertEquals(0.0, GeoMath.distanceMeters(moscow, moscow), 0.001)
    }

    @Test
    fun `short distance is measured in meters`() {
        // ~111 метров на 0.001° широты.
        val near = GeoPoint(55.7568, 37.6173)
        val distance = GeoMath.distanceMeters(moscow, near)
        assertTrue("ожидалось около 111 м, получено $distance", distance in 100.0..125.0)
    }

    @Test
    fun `nearby returns only points inside radius`() {
        val points = listOf(
            point("magnit", GeoPoint(55.75585, 37.61735)),
            point("lenta", GeoPoint(55.7578, 37.6173)), // ~220 м
            point("pharmacy", GeoPoint(55.7558, 37.6173), radius = 30)
        )
        val hits = GeoMath.nearby(points, moscow)
        assertEquals(setOf("magnit", "pharmacy"), hits.map { it.cardId }.toSet())
        assertTrue("ближайшая точка должна быть первой", hits.first().distanceMeters < 20)
    }

    @Test
    fun `far point is not nearby`() {
        val hits = GeoMath.nearby(listOf(point("spb", spb)), moscow)
        assertTrue(hits.isEmpty())
    }

    @Test
    fun `radius is honoured`() {
        val point = point("lenta", GeoPoint(55.7578, 37.6173), radius = 300)
        assertEquals(1, GeoMath.nearby(listOf(point), moscow).size)
    }

    @Test
    fun `several points of one card collapse into the nearest`() {
        val points = listOf(
            point("magnit", GeoPoint(55.7560, 37.6175)),   // ~25 м
            point("magnit", GeoPoint(55.75585, 37.6173)),  // ~6 м
            point("lenta", GeoPoint(55.7578, 37.6173), radius = 30) // ~220 м, вне радиуса
        )
        val hits = GeoMath.nearby(points, moscow)
        assertEquals(1, hits.size)
        assertEquals("magnit", hits.first().cardId)
        assertTrue(hits.first().distanceMeters < 10)
    }
}
