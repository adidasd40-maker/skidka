package ru.bereza.megakart.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.bereza.megakart.data.db.MegaKartDatabase
import ru.bereza.megakart.data.db.StoreEntity
import ru.bereza.megakart.data.db.StoreDao

/**
 * Локальный каталог магазинов. Справочник поставляется в assets и обновляется
 * отдельным файлом: приложение всегда работает с последней локальной копией,
 * поэтому выбор магазина доступен без интернета.
 */
class CatalogRepository(
    private val context: Context,
    private val storeDao: StoreDao,
    private val db: MegaKartDatabase
) {

    val stores: Flow<List<StoreEntity>> = storeDao.observeAll()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val assetsVersion = assetVersion()
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_VERSION, 0)
        val needSeed = storeDao.catalogCount() == 0 || stored < assetsVersion
        if (needSeed) {
            val parsed = parseAsset()
            if (parsed.isNotEmpty()) {
                storeDao.clearCatalog()
                storeDao.insertAll(parsed)
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putInt(KEY_VERSION, assetsVersion).apply()
            }
        }
    }

    suspend fun popular(limit: Int = 12): List<StoreEntity> = storeDao.popular(limit)

    suspend fun findById(id: String): StoreEntity? = storeDao.getById(id)

    suspend fun findByNormalized(name: String): StoreEntity? = storeDao.findByNormalized(name)

    suspend fun bumpUsage(id: String) = storeDao.bumpUsage(id)

    suspend fun createCustom(name: String, categoryId: String, paletteId: String): StoreEntity =
        withContext(Dispatchers.IO) {
            val normalized = normalize(name)
            val existing = storeDao.findByNormalized(normalized)
            if (existing != null) return@withContext existing
            val store = StoreEntity(
                id = "custom-" + normalized.replace(' ', '-').take(40) + "-" + System.currentTimeMillis().toString(36),
                name = name.trim(),
                normalizedName = normalized,
                categoryId = categoryId,
                paletteId = paletteId,
                custom = true
            )
            storeDao.insertAll(listOf(store))
            store
        }

    private fun assetVersion(): Int = try {
        context.assets.open(ASSET).bufferedReader().use { reader ->
            JSONObject(reader.readText()).optInt("version", 1)
        }
    } catch (t: Throwable) {
        1
    }

    private fun parseAsset(): List<StoreEntity> = try {
        context.assets.open(ASSET).bufferedReader().use { reader ->
            val root = JSONObject(reader.readText())
            val arr = root.optJSONArray("stores") ?: return emptyList()
            val list = ArrayList<StoreEntity>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isEmpty()) continue
                val aliases = o.optString("aliases").trim()
                list.add(
                    StoreEntity(
                        id = o.optString("id", normalize(name)),
                        name = name,
                        normalizedName = normalize(name),
                        aliases = aliases,
                        categoryId = o.optString("category", "other"),
                        paletteId = o.optString("palette", "violet"),
                        countryCode = o.optString("country", "RU"),
                        cardTypeHint = o.optString("type", ""),
                        popular = o.optBoolean("popular", false)
                    )
                )
            }
            list
        }
    } catch (t: Throwable) {
        emptyList()
    }

    companion object {
        private const val ASSET = "catalog/stores.json"
        private const val PREFS = "catalog_state"
        private const val KEY_VERSION = "catalog_version"

        fun normalize(value: String): String = value
            .lowercase()
            .replace('ё', 'е')
            .replace(Regex("[^a-zа-я0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
