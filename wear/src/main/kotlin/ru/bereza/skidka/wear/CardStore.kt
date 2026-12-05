package ru.bereza.skidka.wear

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import ru.bereza.sync.SyncedCollection

/**
 * Локальная копия коллекции на часах.
 *
 * Данные приходят из Wear Data Layer и лежат в обычных SharedPreferences:
 * на часах десятки карточек, Room здесь избыточен.
 */
object CardStore {

    private const val PREFS = "skidka_wear"
    private const val KEY_SNAPSHOT = "snapshot"

    private val _collection = MutableStateFlow(SyncedCollection())
    val collection: StateFlow<SyncedCollection> = _collection

    private var started = false

    /** Счётчик изменений обложек: UI перечитывает файлы при каждом приросте. */
    private val _coversRevision = MutableStateFlow(0)
    val coversRevision: StateFlow<Int> = _coversRevision

    /** Каталог с обложками, полученными с телефона. */
    fun coversDir(context: Context): java.io.File =
        java.io.File(context.applicationContext.filesDir, "covers").apply { mkdirs() }

    fun coverFile(context: Context, cardId: String): java.io.File =
        java.io.File(coversDir(context), "$cardId.jpg")

    fun onCoverUpdated() {
        _coversRevision.value = _coversRevision.value + 1
    }

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _collection.value = read(prefs.getString(KEY_SNAPSHOT, null))
        prefs.registerOnSharedPreferenceChangeListener { p, key ->
            if (key == KEY_SNAPSHOT) _collection.value = read(p.getString(KEY_SNAPSHOT, null))
        }
    }

    fun save(context: Context, raw: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SNAPSHOT, raw).apply()
        _collection.value = read(raw)
    }

    fun clear(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_SNAPSHOT).apply()
        _collection.value = SyncedCollection()
    }

    private fun read(raw: String?): SyncedCollection =
        if (raw.isNullOrBlank()) {
            SyncedCollection()
        } else {
            runCatching { SyncedCollection.decode(raw) }.getOrDefault(SyncedCollection())
        }
}
