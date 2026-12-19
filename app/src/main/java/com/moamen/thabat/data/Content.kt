package com.moamen.thabat.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class Ayah(val surah: Int, val ayah: Int, val text: String)

/** The Madani mushaf (604 pages) from assets/quran_pages.json, loaded once and kept in memory. */
object QuranText {
    @Volatile
    private var pages: List<List<Ayah>>? = null
    @Volatile
    private var surahNames: List<String> = emptyList()
    @Volatile
    private var surahStart: IntArray = IntArray(0)

    val isLoaded: Boolean get() = pages != null

    suspend fun load(context: Context) = withContext(Dispatchers.IO) {
        if (pages != null) return@withContext
        synchronized(this@QuranText) {
            if (pages != null) return@synchronized
            val text = context.assets.open("quran_pages.json").use { it.readBytes().decodeToString() }
            val root = JSONObject(text)
            val names = root.getJSONArray("surahs")
            surahNames = (0 until names.length()).map { names.getString(it) }
            val arr = root.getJSONArray("pages")
            val start = IntArray(115)
            val list = ArrayList<List<Ayah>>(arr.length())
            for (p in 0 until arr.length()) {
                val pageArr = arr.getJSONArray(p)
                val ayahs = ArrayList<Ayah>(pageArr.length())
                for (i in 0 until pageArr.length()) {
                    val a = pageArr.getJSONArray(i)
                    val ayah = Ayah(a.getInt(0), a.getInt(1), a.getString(2))
                    if (ayah.ayah == 1 && start[ayah.surah] == 0) start[ayah.surah] = p + 1
                    ayahs.add(ayah)
                }
                list.add(ayahs)
            }
            surahStart = start
            pages = list
        }
    }

    fun page(number: Int): List<Ayah> = pages?.getOrNull(number - 1).orEmpty()

    fun surahName(surah: Int): String = surahNames.getOrElse(surah - 1) { "" }

    /** First page of a surah (1-based surah number). */
    fun startPage(surah: Int): Int = surahStart.getOrElse(surah) { 1 }.coerceAtLeast(1)
}

data class Dhikr(val text: String, val count: Int, val note: String)

data class AdhkarGroup(val id: String, val title: String, val items: List<Dhikr>)

data class AdhkarBook(val core: List<AdhkarGroup>, val misc: List<AdhkarGroup>, val source: String)

/** Hisn al-Muslim adhkar from assets/adhkar.json. */
object AdhkarData {
    @Volatile
    private var book: AdhkarBook? = null

    suspend fun load(context: Context): AdhkarBook = withContext(Dispatchers.IO) {
        book ?: synchronized(this@AdhkarData) {
            book ?: parse(context.assets.open("adhkar.json").use { it.readBytes().decodeToString() }).also { book = it }
        }
    }

    private fun parse(text: String): AdhkarBook {
        val root = JSONObject(text)
        fun groups(name: String, prefix: String): List<AdhkarGroup> {
            val arr = root.getJSONArray(name)
            return (0 until arr.length()).map { i ->
                val g = arr.getJSONObject(i)
                val items = g.getJSONArray("items")
                AdhkarGroup(
                    id = g.optString("id", "$prefix$i"),
                    title = g.getString("title"),
                    items = (0 until items.length()).map { j ->
                        val d = items.getJSONObject(j)
                        Dhikr(d.getString("text"), d.optInt("count", 1).coerceAtLeast(1), d.optString("note"))
                    },
                )
            }
        }
        return AdhkarBook(groups("core", "core"), groups("misc", "misc"), root.optString("source"))
    }
}
