package ru.bereza.megakart.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Макет карты магазина из локальной библиотеки оформления. */
data class CardArt(
    val storeName: String,
    val key: String,
    val assetPath: String,
    val variant: Int
)

/**
 * Локальная библиотека фирменных макетов карт (assets/cards).
 *
 * Макеты поставляются вместе с приложением, поэтому выбор оформления работает
 * без интернета. Библиотека сопоставляется с магазином каталога по названию,
 * а пользователь всегда может выбрать другой макет или отказаться от него.
 */
class CardArtRepository(private val context: Context) {

    private var loaded = false
    private val loadMutex = Mutex()
    private val all = ArrayList<CardArt>(340)
    private val byKey = HashMap<String, MutableList<CardArt>>(340)
    private val byStoreId = HashMap<String, MutableList<CardArt>>(64)
    private val bitmapCache = object : LruCache<String, Bitmap>(cacheSizeKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    /** Сопоставление идентификаторов каталога с названиями в библиотеке макетов. */
    private val storeIdToKey = mapOf(
        "magnit" to "магнит",
        "pyaterochka" to "пятерочка",
        "perekrestok" to "перекресток",
        "lenta" to "лента",
        "vkusvill" to "вкусвилл",
        "azbuka-vkusa" to "азбукавкуса",
        "dixy" to "дикси",
        "auchan" to "ашан",
        "metro" to "metro",
        "okey" to "окей",
        "samolet" to "самокат",
        "verny" to "верный",
        "svetofor" to "светофор",
        "fix-price" to "fixprice",
        "krasnoe-beloe" to "красноеибелое",
        "bristol" to "bristol",
        "globus" to "глобус",
        "monetka" to "монетка",
        "chizhik" to "чижик",
        "dobrotsen" to "доброцен",
        "spar" to "spar",
        "bakhetle" to "бахетле",
        "apteka366" to "366",
        "rigla" to "ригла",
        "april" to "апрель",
        "ozerki" to "озерки",
        "planeta-zdorovya" to "планетаздоровья",
        "stolichki" to "столички",
        "neopharm" to "неофарм",
        "samson" to "самсонфарма",
        "zdorovye-lyudi" to "здоровыелюди",
        "lukoil" to "лукойл",
        "gazpromneft" to "газпромнефть",
        "rosneft" to "роснефть",
        "tatneft" to "татнефть",
        "bashneft" to "башнефть",
        "shell" to "shell",
        "sportmaster" to "спортмастер",
        "decathlon" to "decathlon",
        "gloria-jeans" to "gloriajeans",
        "ostin" to "ostin",
        "befree" to "befree",
        "tvoe" to "твое",
        "incity" to "incity",
        "zarina" to "zarina",
        "love-republic" to "loverepublic",
        "modis" to "modis",
        "sela" to "sela",
        "baon" to "baon",
        "finn-flare" to "finnflare",
        "henderson" to "henderson",
        "zolla" to "zolla",
        "familiya" to "фамилия",
        "terranova" to "terranova",
        "respect" to "rendezvous",
        "ekonika" to "эконика",
        "dns" to "dns",
        "mvideo" to "мвидео",
        "eldorado" to "эльдорадо",
        "restore" to "restore",
        "citilink" to "ситилинк",
        "technopark" to "технопарк",
        "mts" to "мтс",
        "megafon" to "мегафон",
        "beeline" to "билайн",
        "t2" to "t2",
        "yota" to "yota",
        "ozon" to "ozon",
        "wildberries" to "wildberries",
        "yandex-market" to "яндексмаркет",
        "aliexpress" to "aliexpress",
        "vkusno-i-tochka" to "вкусноиточка",
        "rostics" to "rostics",
        "burger-king" to "burgerking",
        "dodo" to "додопицца",
        "papa-johns" to "пападжонс",
        "shokoladnitsa" to "шоколадница",
        "surf-coffee" to "surfcoffee",
        "cofix" to "cofix",
        "doubleby" to "даблби",
        "teremok" to "теремок",
        "kroshka-kartoshka" to "крошкакартошка",
        "subway" to "subway",
        "tanuki" to "тануки",
        "yakitoriya" to "якитория",
        "mumu" to "муму",
        "stolovaya-1" to "столовая1",
        "black-star-burger" to "blackstarburger",
        "il-patio" to "ilpatio",
        "varenichnaya" to "вареничная",
        "riv-gosh" to "ривгош",
        "letual" to "летуаль",
        "ile-de-beaute" to "ильдебртэ",
        "zolotoe-yabloko" to "золотоеяблоко",
        "podruzhka" to "подружка",
        "ulybka-radugi" to "улыбкарадуги",
        "magnit-kosmetik" to "магниткосметик",
        "leroy-merlin" to "леруамерлен",
        "obi" to "obi",
        "petrovich" to "петрович",
        "maxidom" to "максидом",
        "hoff" to "hoff",
        "tvoj-dom" to "твойдом",
        "kari" to "kari",
        "detmir" to "детскиймир",
        "chitai-gorod" to "читайгород",
        "leonardo" to "леонардо",
        "mosigra" to "мосигра",
        "karoprokat" to "каро",
        "formula-kino" to "формулакино",
        "cinema-park" to "синемапарк",
        "world-class" to "worldclass",
        "fitness-one" to "fitnessone",
        "alex-fitness" to "alexfitness",
        "aeroflot" to "аэрофлот",
        "s7" to "s7",
        "utair" to "utair",
        "pobeda" to "победа",
        "rzd" to "ржд",
        "tutu" to "туту",
        "anex" to "anex",
        "pegas" to "pegas"
    )

    suspend fun ensureLoaded() = withContext(Dispatchers.IO) {
        loadMutex.withLock {
            if (loaded) return@withLock
            runCatching {
                val json = context.assets.open(MANIFEST).bufferedReader().use { it.readText() }
                val root = JSONObject(json)
                val items = root.optJSONArray("items") ?: return@runCatching
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val art = CardArt(
                        storeName = item.optString("store"),
                        key = item.optString("key"),
                        assetPath = item.optString("file"),
                        variant = item.optInt("variant", 1)
                    )
                    if (art.assetPath.isBlank()) continue
                    if (all.any { it.assetPath == art.assetPath }) continue
                    all.add(art)
                    byKey.getOrPut(art.key) { ArrayList() }.add(art)
                    val normalizedName = normalize(art.storeName)
                    if (normalizedName != art.key) {
                        byKey.getOrPut(normalizedName) { ArrayList() }.add(art)
                    }
                    // Латиница ↔ кириллица: «Bristol» должен находить макет «Бристоль».
                    val latin = transliterate(art.key)
                    if (latin != art.key) {
                        byKey.getOrPut(latin) { ArrayList() }.add(art)
                    }
                }
                storeIdToKey.forEach { (storeId, key) ->
                    byKey[key]?.let { list -> byStoreId[storeId] = list }
                }
                all.sortWith(compareBy({ it.storeName.lowercase() }, { it.variant }))
            }
            loaded = true
        }
    }

    /** Все макеты магазина: сначала по идентификатору каталога, затем по названию. */
    suspend fun forStore(storeId: String?, storeName: String): List<CardArt> {
        ensureLoaded()
        storeId?.let { id ->
            byStoreId[id]?.takeIf { it.isNotEmpty() }?.let { return onePerStore(it) }
        }
        val key = normalize(storeName)
        if (key.isBlank()) return emptyList()
        byKey[key]?.takeIf { it.isNotEmpty() }?.let { return it.distinctBy { art -> art.assetPath } }
        // Мягкое совпадение: только при похожей длине названий.
        // Иначе «Радуга» цепляло «Аптека Радуга», а короткие названия
        // находили макеты чужих брендов.
        return all.filter { art ->
            val artKey = art.key
            if (artKey.length < 5 || key.length < 5) return@filter false
            if (!artKey.contains(key) && !key.contains(artKey)) return@filter false
            val ratio = artKey.length.toDouble() / key.length
            ratio in (1.0 / 1.6)..1.6
        }.distinctBy { it.assetPath }.take(8)
    }

    suspend fun defaultFor(storeId: String?, storeName: String): String? =
        forStore(storeId, storeName).firstOrNull()?.assetPath

    suspend fun search(query: String): List<CardArt> {
        ensureLoaded()
        val key = normalize(query)
        if (key.isBlank()) return all
        return onePerStore(
            all.filter { art ->
                art.key.contains(key) || art.storeName.lowercase().contains(query.lowercase())
            }
        )
    }

    suspend fun all(): List<CardArt> {
        ensureLoaded()
        return onePerStore(all)
    }

    /**
     * Один макет на магазин: у бренда может быть несколько вариантов,
     * в библиотеке оставляем самый первый (вариант 1), чтобы не было
     * «Ашан», «Ашан 1», «Ашан 2», «Ашан 32».
     */
    private fun onePerStore(source: List<CardArt>): List<CardArt> =
        source.groupBy { baseKey(it.storeName.ifBlank { it.key }) }
            .values
            .map { variants -> variants.minByOrNull { it.variant } ?: variants.first() }
            .sortedBy { it.storeName.lowercase() }

    /**
     * Ключ «бренда»: без пробелов, знаков и хвостового номера варианта,
     * поэтому «Ашан», «Ашан 1» и «Ашан 32» попадают в одну группу.
     */
    private fun baseKey(value: String): String {
        val normalized = value.lowercase().replace('ё', 'е').replace(Regex("[^0-9a-zа-я]+"), "")
        return normalized.replace(Regex("(?<=[a-zа-я])[0-9]{1,2}$"), "")
    }

    suspend fun byAssetPath(path: String): CardArt? {
        ensureLoaded()
        return all.firstOrNull { it.assetPath == path }
    }

    /** Загружает макет с уменьшением под размер плитки, кэшируя результат. */
    fun load(path: String?, maxWidthPx: Int = 1080): Bitmap? {
        if (path.isNullOrBlank()) return null
        // Кэш по пути: для виджета и списка годится один и тот же битмап,
        // иначе на каждое изменение размера виджета картинка декодируется заново.
        val cacheKey = path
        bitmapCache.get(cacheKey)?.let { return it }
        val bitmap = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > maxWidthPx) sample *= 2
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull()
        if (bitmap != null) bitmapCache.put(cacheKey, bitmap)
        return bitmap
    }

    private fun normalize(value: String): String = value
        .lowercase()
        .replace('ё', 'е')
        .replace(Regex("[^a-zа-я0-9]"), "")

    private fun cacheSizeKb(): Int {
        val maxMemory = Runtime.getRuntime().maxMemory() / 1024
        return (maxMemory / 8).toInt()
    }

    companion object {
        private const val MANIFEST = "catalog/card_art.json"
    }
}

/** Простая транслитерация ключа: кириллица → латиница, чтобы «Bristol» и «Бристоль» совпадали. */
private fun transliterate(value: String): String {
    val table = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e",
        'ж' to "zh", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l",
        'м' to "m", 'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s",
        'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "kh", 'ц' to "ts", 'ч' to "ch",
        'ш' to "sh", 'щ' to "sch", 'ъ' to "", 'ы' to "y", 'ь' to "", 'э' to "e",
        'ю' to "yu", 'я' to "ya"
    )
    val builder = StringBuilder(value.length * 2)
    for (ch in value) {
        builder.append(table[ch] ?: ch)
    }
    return builder.toString()
}