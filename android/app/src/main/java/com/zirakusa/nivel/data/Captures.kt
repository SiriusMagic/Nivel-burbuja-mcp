package com.zirakusa.nivel.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * «Capturas»: the photos taken in Metro AR with the measures drawn on them, in folders, with search, order and a bin
 * that empties itself after [BIN_DAYS] days. Only the list lives here (the phone's preferences, as JSON); the pictures
 * are files in the app's own storage, which the Android side writes and deletes. Nothing leaves the phone unless the
 * person shares or saves a picture. Pure and tested.
 */
class CaptureStore(private val kv: KeyValues) {
    enum class Order(val key: String) { NEWEST("newest"), OLDEST("oldest"), NAME_AZ("name_az"), NAME_ZA("name_za");
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } } }

    /** A photo ([file] is its name in the app's storage) or a folder ([file] null). [measures]: the texts drawn on it. */
    data class Entry(val id: Long, val title: String, val file: String?, val folder: Long?, val created: Long, val updated: Long,
        val deleted: Long? = null, val measures: List<String> = emptyList()) {
        val isFolder: Boolean get() = file == null
    }

    fun all(): List<Entry> = runCatching {
        val a = JSONArray(kv.get(KEY) ?: "[]")
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            Entry(o.getLong("id"), o.getString("title"), o.optString("file").ifEmpty { null }, if (o.has("folder")) o.getLong("folder") else null,
                o.getLong("created"), o.getLong("updated"), if (o.has("deleted")) o.getLong("deleted") else null,
                o.optJSONArray("measures")?.let { m -> (0 until m.length()).map { m.getString(it) } } ?: emptyList())
        }
    }.getOrDefault(emptyList())

    private fun write(list: List<Entry>) = kv.put(KEY, JSONArray(list.map { e ->
        JSONObject().put("id", e.id).put("title", e.title).put("created", e.created).put("updated", e.updated)
            .put("measures", JSONArray(e.measures)).apply {
                e.file?.let { put("file", it) }; e.folder?.let { put("folder", it) }; e.deleted?.let { put("deleted", it) }
            }
    }).toString())

    private fun nextId(list: List<Entry>) = (list.maxOfOrNull { it.id } ?: 0) + 1

    /** A new photo in [folder]; its title is «Medición N» unless given. */
    fun addPhoto(file: String, measures: List<String>, at: Long, folder: Long? = null, title: String? = null): Entry {
        val list = all()
        val n = list.count { !it.isFolder } + 1
        val e = Entry(nextId(list), title?.trim()?.take(MAX_TITLE)?.ifEmpty { null } ?: "Medición $n", file, folder, at, at, null, measures)
        write(list + e); return e
    }

    fun addFolder(title: String, at: Long, parent: Long? = null): Entry {
        val list = all()
        val e = Entry(nextId(list), title.trim().take(MAX_TITLE).ifEmpty { "Carpeta" }, null, parent, at, at)
        write(list + e); return e
    }

    fun rename(id: Long, title: String, at: Long) = update(id) { it.copy(title = title.trim().take(MAX_TITLE).ifEmpty { it.title }, updated = at) }

    /** Into [folder] (null = the top). A folder never goes inside itself or its own subfolders. */
    fun move(id: Long, folder: Long?, at: Long): Boolean {
        val list = all()
        var f = folder
        while (f != null) { if (f == id) return false; f = list.firstOrNull { it.id == f }?.folder }
        if (folder != null && list.none { it.id == folder && it.isFolder && it.deleted == null }) return false
        update(id) { it.copy(folder = folder, updated = at) }; return true
    }

    /** To the bin (a folder takes what it holds with it). */
    fun trash(id: Long, at: Long) { val ids = withChildren(id); write(all().map { if (it.id in ids && it.deleted == null) it.copy(deleted = at) else it }) }
    fun restore(id: Long) {
        val list = all()
        val ids = withChildren(id)
        val parentGone = list.firstOrNull { it.id == id }?.folder?.let { p -> list.firstOrNull { it.id == p }?.deleted != null } ?: false
        write(list.map { if (it.id in ids) it.copy(deleted = null, folder = if (it.id == id && parentGone) null else it.folder) else it })
    }

    /** Deleted for good; returns the picture files to remove. */
    fun erase(id: Long): List<String> {
        val ids = withChildren(id)
        val gone = all().filter { it.id in ids }
        write(all().filterNot { it.id in ids })
        return gone.mapNotNull { it.file }
    }

    /** What has been in the bin for [BIN_DAYS] days is deleted for good; returns the files to remove. */
    fun purge(now: Long): List<String> {
        val old = all().filter { it.deleted != null && now - it.deleted >= BIN_DAYS * DAY }
        return old.flatMap { erase(it.id) }.distinct()
    }

    private fun withChildren(id: Long): Set<Long> {
        val list = all()
        val out = mutableSetOf(id)
        var grew = true
        while (grew) { grew = list.filter { it.folder in out && it.id !in out }.map { out.add(it.id) }.isNotEmpty() }
        return out
    }

    private fun update(id: Long, change: (Entry) -> Entry) = write(all().map { if (it.id == id) change(it) else it })

    /** What a folder shows (folders first), or every match when [query] is given (title or measures), in [order]. */
    fun list(folder: Long?, query: String = "", order: Order = Order.NEWEST): List<Entry> {
        val q = query.trim().lowercase()
        val live = all().filter { it.deleted == null }
        val shown = if (q.isEmpty()) live.filter { it.folder == folder }
            else live.filter { it.title.lowercase().contains(q) || it.measures.any { m -> m.lowercase().contains(q) } }
        val sorted = when (order) {
            Order.NEWEST -> shown.sortedByDescending { it.created }
            Order.OLDEST -> shown.sortedBy { it.created }
            Order.NAME_AZ -> shown.sortedBy { it.title.lowercase() }
            Order.NAME_ZA -> shown.sortedByDescending { it.title.lowercase() }
        }
        return sorted.sortedBy { !it.isFolder }
    }

    /** The bin, newest first; [daysLeft] says how long each has. */
    fun bin(): List<Entry> = all().filter { it.deleted != null }.let { d -> d.filter { e -> d.none { it.id == e.folder } } }.sortedByDescending { it.deleted }
    fun daysLeft(e: Entry, now: Long): Int = e.deleted?.let { (BIN_DAYS - (now - it) / DAY).toInt().coerceAtLeast(0) } ?: BIN_DAYS

    var order: Order
        get() = Order.from(kv.get(ORDER)) ?: Order.NEWEST
        set(value) = kv.put(ORDER, value.key)

    /** «Rejilla» or «Lista», kept like the order. */
    var grid: Boolean
        get() = kv.get(VIEW) != "list"
        set(value) = kv.put(VIEW, if (value) "grid" else "list")

    /** Several chosen at once (selection mode): all moved to [folder]; those that would go inside themselves stay. Returns how many moved. */
    fun moveAll(ids: Collection<Long>, folder: Long?, at: Long): Int = ids.count { move(it, folder, at) }
    /** The picture files of [ids] and of everything inside the chosen folders (not in the bin), each once: for «Galería» on a selection. */
    fun photosIn(ids: Collection<Long>): List<String> {
        val live = all().filter { it.deleted == null }
        val chosen = ids.flatMap { withChildren(it) }.toSet()
        return live.filter { it.id in chosen && !it.isFolder }.sortedBy { it.created }.mapNotNull { it.file }.distinct()
    }

    /** «Marcar todo»: the ids shown now in [folder] (or found by [query]). */
    fun allShown(folder: Long?, query: String = ""): Set<Long> = list(folder, query).map { it.id }.toSet()

    /** Several to the bin at once. */
    fun trashAll(ids: Collection<Long>, at: Long) = ids.forEach { trash(it, at) }

    companion object {
        const val BIN_DAYS = 30
        const val DAY = 86_400_000L
        const val MAX_TITLE = 60
        private const val KEY = "captures"
        private const val ORDER = "captures_order"
        private const val VIEW = "captures_view"
    }
}
