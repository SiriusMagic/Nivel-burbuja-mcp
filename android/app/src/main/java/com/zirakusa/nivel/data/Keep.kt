package com.zirakusa.nivel.data

import org.json.JSONArray
import org.json.JSONObject

/** «Lista de materiales»: what to buy, by hand or from a calculator's result, ticked off as it is found. On the phone only. */
class MaterialStore(private val kv: KeyValues) {
    data class Item(val id: Long, val name: String, val quantity: String, val done: Boolean, val from: String = "", val at: Long = 0)

    fun list(): List<Item> = read(kv, KEY) { Item(it.getLong("id"), it.getString("name"), it.optString("quantity"), it.optBoolean("done"), it.optString("from"), it.optLong("at")) }
    private fun write(l: List<Item>) = kv.put(KEY, JSONArray(l.map { JSONObject().put("id", it.id).put("name", it.name).put("quantity", it.quantity).put("done", it.done).put("from", it.from).put("at", it.at) }).toString())

    /** Adds one at the end; its id, or null when it has no name or the list is full. */
    fun add(name: String, quantity: String, from: String, at: Long): Long? {
        val all = list(); val n = name.trim().take(80)
        if (n.isEmpty() || all.size >= MAX) return null
        val id = (all.maxOfOrNull { it.id } ?: 0) + 1
        write(all + Item(id, n, quantity.trim().take(40), false, from.take(60), at))
        return id
    }
    fun toggle(id: Long) = write(list().map { if (it.id == id) it.copy(done = !it.done) else it })
    fun delete(id: Long) = write(list().filterNot { it.id == id })
    fun clearDone() = write(list().filterNot { it.done })

    companion object {
        private const val KEY = "materials"
        const val MAX = 500
        /** For a spreadsheet; a text that looks like a formula is kept as text. */
        fun csv(items: List<Item>, head: List<String>): String {
            fun cell(t: String) = "\"" + (if (t.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) "'$t" else t).replace("\"", "\"\"") + "\""
            return (listOf(head) + items.map { listOf(if (it.done) "x" else "", it.name, it.quantity, it.from) }).joinToString("\r\n", postfix = "\r\n") { r -> r.joinToString(";", transform = ::cell) }
        }
    }
}

/**
 * «Proyectos»: a name that groups what is already saved (EMT jobs, cut plans, forms, measurements, captures, materials).
 * It only points at things: deleting a project deletes nothing else, and a thing deleted elsewhere just stops showing.
 */
class ProjectStore(private val kv: KeyValues) {
    enum class Kind(val key: String) { EMT("emt"), PLAN("plan"), FORM("form"), MEASUREMENT("measurement"), CAPTURE("capture"), MATERIAL("material");
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } } }
    data class Ref(val kind: Kind, val id: Long)
    data class Project(val id: Long, val name: String, val refs: Set<Ref>, val updated: Long)

    fun list(): List<Project> = read(kv, KEY) { o ->
        val a = o.optJSONArray("refs") ?: JSONArray()
        Project(o.getLong("id"), o.getString("name"), (0 until a.length()).mapNotNull { i -> a.getString(i).split(':').let { (k, n) -> Kind.from(k)?.let { Ref(it, n.toLong()) } } }.toSet(), o.optLong("updated"))
    }.sortedByDescending { it.updated }
    private fun write(l: List<Project>) = kv.put(KEY, JSONArray(l.map { p -> JSONObject().put("id", p.id).put("name", p.name).put("updated", p.updated).put("refs", JSONArray(p.refs.map { "${it.kind.key}:${it.id}" })) }).toString())

    fun add(name: String, at: Long): Long? {
        val all = list(); val n = name.trim().take(60)
        if (n.isEmpty() || all.size >= MAX) return null
        val id = (all.maxOfOrNull { it.id } ?: 0) + 1
        write(all + Project(id, n, emptySet(), at)); return id
    }
    fun rename(id: Long, name: String, at: Long) = name.trim().take(60).let { n -> if (n.isNotEmpty()) write(list().map { if (it.id == id) it.copy(name = n, updated = at) else it }) }
    fun toggle(id: Long, ref: Ref, at: Long) = write(list().map { if (it.id == id) it.copy(refs = if (ref in it.refs) it.refs - ref else it.refs + ref, updated = at) else it })
    fun delete(id: Long) = write(list().filterNot { it.id == id })
    companion object { private const val KEY = "projects"; const val MAX = 100 }
}

/** A saved list; an entry that cannot be read is skipped, never the rest with it. */
private fun <T> read(kv: KeyValues, key: String, parse: (JSONObject) -> T): List<T> = runCatching {
    val a = JSONArray(kv.get(key) ?: "[]")
    (0 until a.length()).mapNotNull { i -> runCatching { parse(a.getJSONObject(i)) }.getOrNull() }
}.getOrDefault(emptyList())

/** Inicio: the starred cards, and finding one by any of its words. */
class Favourites(private val kv: KeyValues) {
    fun list(): List<String> = kv.get(KEY)?.split(',')?.filter { it.isNotEmpty() } ?: emptyList()
    fun toggle(id: String) = list().let { l -> kv.put(KEY, (if (id in l) l - id else l + id).joinToString(",")) }

    companion object {
        private const val KEY = "favourites"
        /** Lower case and without accents: «Ángulo» is found with «angulo». */
        fun plain(t: String) = java.text.Normalizer.normalize(t.lowercase(), java.text.Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        /** Every word typed starts or sits inside something in [texts]. */
        fun matches(query: String, texts: List<String>): Boolean {
            val all = texts.joinToString(" ", transform = ::plain)
            return plain(query).split(' ').filter { it.isNotBlank() }.all { it in all }
        }
    }
}
