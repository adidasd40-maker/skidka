package ru.bereza.megakart.util

import android.app.Activity
import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.NfcManager
import android.util.Log

/**
 * «Пауза NFC» на время, пока приложение на экране.
 *
 * Android не даёт обычному приложению выключить NFC: для этого нужны
 * права системного приложения или владельца устройства. Зато контроллер
 * можно перевести в режим чтения — тогда эмуляция карты (HCE) не работает,
 * и бесконтактная оплата не срабатывает, пока приложение открыто.
 *
 * Режим привязан к конкретной Activity: как только она уходит в фон,
 * система снимает его сама, и NFC снова работает как обычно.
 */
object NfcPauseManager {

    private const val TAG = "NfcPause"

    /** Читать метки нам не нужно — важен сам факт режима чтения. */
    private val readerCallback = NfcAdapter.ReaderCallback { }

    private val readerFlags =
        NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_NFC_BARCODE or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or
            NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS

    /** Activity, для которой сейчас удерживается режим чтения. */
    private var pausedActivity: Activity? = null

    /** Активность, которая сейчас на экране: нужна для переключения на лету. */
    private var currentActivity: Activity? = null

    /** Есть ли на устройстве NFC-контроллер. */
    fun isSupported(context: Context): Boolean = adapter(context) != null

    /** Включена ли пауза в настройках. */
    fun isPaused(activity: Activity): Boolean = pausedActivity === activity

    /** Включает или снимает паузу для конкретной Activity. */
    fun apply(activity: Activity, pause: Boolean) {
        currentActivity = activity
        runCatching { if (pause) enable(activity) else disable(activity) }
            .onFailure { Log.d(TAG, "NFC недоступен: ${it.message}") }
    }

    /** Применяет новое значение настройки к текущей активности. */
    fun applyCurrent(pause: Boolean) {
        val activity = currentActivity ?: return
        apply(activity, pause)
    }

    fun enable(activity: Activity) {
        val nfc = runCatching { adapter(activity) }.getOrNull() ?: return
        if (runCatching { nfc.isEnabled }.getOrDefault(false).not()) return
        if (pausedActivity === activity) return
        releaseCurrent()
        runCatching {
            nfc.enableReaderMode(activity, readerCallback, readerFlags, null)
            pausedActivity = activity
        }.onFailure { Log.d(TAG, "не удалось включить режим чтения: ${it.message}") }
    }

    fun disable(activity: Activity) {
        if (pausedActivity === activity) releaseCurrent()
    }

    private fun releaseCurrent() {
        val activity = pausedActivity ?: return
        pausedActivity = null
        runCatching { adapter(activity)?.disableReaderMode(activity) }
    }

    private fun adapter(context: Context): NfcAdapter? =
        runCatching {
            context.getSystemService(NfcManager::class.java)?.defaultAdapter
        }.getOrNull()
}
