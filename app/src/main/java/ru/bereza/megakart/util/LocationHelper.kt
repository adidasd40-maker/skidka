package ru.bereza.megakart.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class GeoPoint(val latitude: Double, val longitude: Double)

/**
 * Точечное определение местоположения.
 *
 * Никакого фонового отслеживания: координаты запрашиваются только когда
 * пользователь сам открыл приложение или нажал «Добавить геопозицию здесь».
 * Сначала используется последняя известная точка (без включения GPS),
 * и только если она устарела — один запрос текущей позиции с таймаутом.
 */
class LocationHelper(private val context: Context) {

    private val manager: LocationManager?
        get() = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    fun hasPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationEnabled(): Boolean {
        val lm = manager ?: return false
        return runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    private fun lastKnown(): Location? {
        val lm = manager ?: return null
        return listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    private fun bestProvider(): String? {
        val lm = manager ?: return null
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
    }

    suspend fun currentLocation(timeoutMs: Long = 5000): GeoPoint? = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext null
        val last = lastKnown()
        // Свежую точку (до 30 секунд) берём без включения GPS, иначе — один запрос.
        if (last != null && System.currentTimeMillis() - last.time < 30 * 1000L) {
            return@withContext GeoPoint(last.latitude, last.longitude)
        }
        val provider = bestProvider()
        val fresh = if (provider != null) requestSingle(provider, timeoutMs) else null
        val result = fresh ?: last
        result?.let { GeoPoint(it.latitude, it.longitude) }
    }

    private suspend fun requestSingle(provider: String, timeoutMs: Long): Location? =
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                val lm = manager ?: run {
                    continuation.resume(null)
                    return@suspendCancellableCoroutine
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val signal = android.os.CancellationSignal()
                    continuation.invokeOnCancellation { signal.cancel() }
                    runCatching {
                        lm.getCurrentLocation(
                            provider,
                            signal,
                            context.mainExecutor
                        ) { location -> if (continuation.isActive) continuation.resume(location) }
                    }.onFailure { if (continuation.isActive) continuation.resume(null) }
                } else {
                    @Suppress("DEPRECATION")
                    runCatching {
                        lm.requestSingleUpdate(provider, { location ->
                            if (continuation.isActive) continuation.resume(location)
                        }, Looper.getMainLooper())
                    }.onFailure { if (continuation.isActive) continuation.resume(null) }
                }
            }
        }
}
