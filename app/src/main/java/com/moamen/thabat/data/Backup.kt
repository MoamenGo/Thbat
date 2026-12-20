package com.moamen.thabat.data

import org.json.JSONArray
import org.json.JSONObject

/** Full JSON backup of every table, so data can move to a new phone or survive a reinstall. */
object Backup {
    private const val VERSION = 1

    suspend fun export(dao: ThabatDao): String {
        val root = JSONObject()
        root.put("app", "thabat")
        root.put("version", VERSION)
        root.put("goals", arr(dao.allGoals()) { g ->
            JSONObject().put("id", g.id).put("title", g.title).put("domain", g.domain).put("progress", g.progress)
                .put("note", g.note).put("archived", g.archived).put("createdAt", g.createdAt)
        })
        root.put("tasks", arr(dao.allTasks()) { t ->
            JSONObject().put("id", t.id).put("title", t.title).put("date", t.date).put("goalId", t.goalId ?: JSONObject.NULL)
                .put("domain", t.domain).put("done", t.done).put("priority", t.priority)
        })
        root.put("habits", arr(dao.allHabits()) { h ->
            JSONObject().put("id", h.id).put("name", h.name).put("domain", h.domain).put("goalId", h.goalId ?: JSONObject.NULL)
                .put("daysMask", h.daysMask).put("target", h.target).put("unit", h.unit).put("archived", h.archived)
                .put("sortOrder", h.sortOrder).put("createdAt", h.createdAt)
        })
        root.put("habitLogs", arr(dao.allHabitLogs()) { l ->
            JSONObject().put("habitId", l.habitId).put("date", l.date).put("value", l.value)
        })
        root.put("prayers", arr(dao.allPrayers()) { p ->
            JSONObject().put("date", p.date).put("prayer", p.prayer).put("status", p.status).put("jamaa", p.jamaa)
        })
        root.put("sunnah", arr(dao.allSunnah()) { s ->
            JSONObject().put("date", s.date).put("sunnah", s.sunnah).put("done", s.done)
        })
        root.put("reading", arr(dao.allReading()) { r ->
            JSONObject().put("date", r.date).put("pages", r.pages)
        })
        root.put("hifz", arr(dao.allHifz()) { h ->
            JSONObject().put("page", h.page).put("mastery", h.mastery).put("memorizedOn", h.memorizedOn)
                .put("lastReview", h.lastReview ?: JSONObject.NULL)
        })
        root.put("periodItems", arr(dao.allPeriodItems()) { i ->
            JSONObject().put("id", i.id).put("periodType", i.periodType).put("periodKey", i.periodKey)
                .put("text", i.text).put("done", i.done)
        })
        root.put("reviews", arr(dao.allReviews()) { r ->
            JSONObject().put("periodType", r.periodType).put("periodKey", r.periodKey).put("wentWell", r.wentWell)
                .put("postponed", r.postponed).put("rating", r.rating)
        })
        root.put("books", arr(dao.allBooks()) { b ->
            JSONObject().put("id", b.id).put("title", b.title).put("author", b.author).put("category", b.category)
                .put("url", b.url).put("status", b.status).put("pagesRead", b.pagesRead).put("totalPages", b.totalPages)
                .put("suggested", b.suggested).put("addedAt", b.addedAt).put("finishedAt", b.finishedAt ?: JSONObject.NULL)
                .put("lastPage", b.lastPage ?: JSONObject.NULL)
        })
        root.put("bookLogs", arr(dao.allBookLogs()) { l ->
            JSONObject().put("bookId", l.bookId).put("date", l.date).put("pages", l.pages)
        })
        root.put("settings", arr(dao.settingsOnce()) { s -> JSONObject().put("key", s.key).put("value", s.value) })
        return root.toString(2)
    }

    /** Merges a backup into the database (rows with the same key are replaced). */
    suspend fun import(dao: ThabatDao, text: String) {
        val root = JSONObject(text)
        require(root.optString("app") == "thabat") { "الملف مش نسخة احتياطية من ثبات" }
        dao.insertGoals(list(root, "goals") { o ->
            Goal(o.getLong("id"), o.getString("title"), o.getString("domain"), o.optInt("progress"),
                o.optString("note"), o.optBoolean("archived"), o.getString("createdAt"))
        })
        dao.insertTasks(list(root, "tasks") { o ->
            TaskItem(o.getLong("id"), o.getString("title"), o.getString("date"), optLong(o, "goalId"),
                o.optString("domain", "work"), o.optBoolean("done"), o.optInt("priority", 1))
        })
        dao.insertHabits(list(root, "habits") { o ->
            Habit(o.getLong("id"), o.getString("name"), o.getString("domain"), optLong(o, "goalId"),
                o.optInt("daysMask", 127), o.optInt("target", 1), o.optString("unit"), o.optBoolean("archived"),
                o.optInt("sortOrder"), o.getString("createdAt"))
        })
        dao.insertHabitLogs(list(root, "habitLogs") { o -> HabitLog(o.getLong("habitId"), o.getString("date"), o.getInt("value")) })
        dao.insertPrayers(list(root, "prayers") { o ->
            PrayerLog(o.getString("date"), o.getInt("prayer"), o.getInt("status"), o.optBoolean("jamaa"))
        })
        dao.insertSunnah(list(root, "sunnah") { o -> SunnahLog(o.getString("date"), o.getInt("sunnah"), o.optBoolean("done")) })
        dao.insertReading(list(root, "reading") { o -> QuranReading(o.getString("date"), o.getInt("pages")) })
        dao.insertHifz(list(root, "hifz") { o ->
            HifzPage(o.getInt("page"), o.optInt("mastery"), o.getString("memorizedOn"),
                if (o.isNull("lastReview")) null else o.optString("lastReview"))
        })
        dao.insertPeriodItems(list(root, "periodItems") { o ->
            PeriodItem(o.getLong("id"), o.getString("periodType"), o.getString("periodKey"), o.getString("text"), o.optBoolean("done"))
        })
        dao.insertReviews(list(root, "reviews") { o ->
            PeriodReview(o.getString("periodType"), o.getString("periodKey"), o.optString("wentWell"),
                o.optString("postponed"), o.optInt("rating"))
        })
        dao.insertBooks(list(root, "books") { o ->
            Book(o.getLong("id"), o.getString("title"), o.optString("author"), o.optString("category"), o.optString("url"),
                o.optInt("status"), o.optInt("pagesRead"), o.optInt("totalPages"), o.optBoolean("suggested"),
                o.getString("addedAt"), if (o.isNull("finishedAt")) null else o.optString("finishedAt"),
                null, if (o.isNull("lastPage")) null else o.optInt("lastPage"))
        })
        dao.insertBookLogs(list(root, "bookLogs") { o -> BookLog(o.getLong("bookId"), o.getString("date"), o.getInt("pages")) })
        dao.insertSettings(list(root, "settings") { o -> SettingEntry(o.getString("key"), o.getString("value")) })
    }

    private fun <T> arr(items: List<T>, toJson: (T) -> JSONObject): JSONArray {
        val a = JSONArray()
        items.forEach { a.put(toJson(it)) }
        return a
    }

    private fun <T> list(root: JSONObject, name: String, parse: (JSONObject) -> T): List<T> {
        val a = root.optJSONArray(name) ?: return emptyList()
        return (0 until a.length()).map { parse(a.getJSONObject(it)) }
    }

    private fun optLong(o: JSONObject, name: String): Long? = if (o.isNull(name)) null else o.optLong(name)
}
