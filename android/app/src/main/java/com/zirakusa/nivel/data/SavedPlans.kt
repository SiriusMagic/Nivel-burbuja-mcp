package com.zirakusa.nivel.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Cut plans and mitre settings kept with a name («Cocina, zócalos»), on the phone only. Each keeps what was typed (the
 * texts of the page), so opening it fills the page again and the plan is worked out anew with [boards], [sheets] or
 * [miter]. Pure and tested; [SavedPlanStore] keeps them in the preferences.
 */
object SavedPlans {
    enum class Kind(val key: String) { BOARDS("boards"), SHEETS("sheets"), MITER("miter");
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } } }

    /** One row of pieces as typed: length (or height), width (sheets), quantity and name. */
    data class Row(val length: String = "", val width: String = "", val quantity: String = "1", val label: String = "")

    /** What a page holds. Boards: [stock] («2440; 3000») and [kerf]; sheets: [width], [height], [kerf], [rotate], [way]; mitre: [corner], [spring]. */
    data class Inputs(val stock: String = "", val kerf: String = "", val rows: List<Row> = emptyList(), val width: String = "", val height: String = "",
        val rotate: Boolean = true, val way: Cuts.Way = Cuts.Way.SAVE, val corner: String = "", val spring: String = "")

    data class Entry(val id: Long, val name: String, val kind: Kind, val inputs: Inputs, val updated: Long)

    const val MAX = 100

    /** A number as people type it: «3,5», «3.5», « 12 ». */
    fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    private fun count(r: Row) = r.quantity.trim().toIntOrNull()?.coerceIn(1, Cuts.MAX_PIECES) ?: 1
    private fun label(r: Row, i: Int) = r.label.trim().ifEmpty { "P${i + 1}" }
    private fun kerf(i: Inputs) = number(i.kerf)?.coerceIn(0.0, 50.0) ?: 0.0

    fun boards(i: Inputs): Cuts.BoardPlan? {
        val lengths = i.stock.split(';', ' ', '/').mapNotNull { number(it) }.filter { it > 0 }
        if (lengths.isEmpty()) return null
        val list = i.rows.withIndex().flatMap { (n, r) -> number(r.length)?.takeIf { it > 0 }?.let { l -> List(count(r)) { Cuts.Piece(label(r, n), l) } } ?: emptyList() }
            .take(Cuts.MAX_PIECES)
        return if (list.isEmpty()) null else Cuts.boards(lengths, list, kerf(i))
    }

    fun sheets(i: Inputs): Cuts.SheetPlan? {
        val w = number(i.width)?.takeIf { it > 0 } ?: return null
        val h = number(i.height)?.takeIf { it > 0 } ?: return null
        val list = i.rows.withIndex().flatMap { (n, r) ->
            val pw = number(r.width)?.takeIf { it > 0 }; val ph = number(r.length)?.takeIf { it > 0 }
            if (pw == null || ph == null) emptyList() else List(count(r)) { Cuts.Part(label(r, n), pw, ph) }
        }.take(Cuts.MAX_PIECES)
        return if (list.isEmpty()) null else Cuts.sheets(w, h, list, kerf(i), i.rotate, i.way)
    }

    fun miter(i: Inputs): Miter.Cut? = number(i.corner)?.let(Miter::cut)
    fun crown(i: Inputs): Miter.Compound? = number(i.spring)?.let { s -> number(i.corner)?.let { Miter.compound(it, s) } }

    fun json(e: Entry): JSONObject = JSONObject().put("id", e.id).put("name", e.name).put("kind", e.kind.key).put("updated", e.updated)
        .put("stock", e.inputs.stock).put("kerf", e.inputs.kerf).put("width", e.inputs.width).put("height", e.inputs.height)
        .put("rotate", e.inputs.rotate).put("way", e.inputs.way.key).put("corner", e.inputs.corner).put("spring", e.inputs.spring)
        .put("rows", JSONArray(e.inputs.rows.map { JSONObject().put("length", it.length).put("width", it.width).put("quantity", it.quantity).put("label", it.label) }))

    fun parse(o: JSONObject): Entry? = runCatching {
        val rows = o.optJSONArray("rows")?.let { a -> (0 until a.length()).map { k -> a.getJSONObject(k).let {
            Row(it.optString("length"), it.optString("width"), it.optString("quantity", "1"), it.optString("label")) } } } ?: emptyList()
        Entry(o.getLong("id"), o.getString("name"), Kind.from(o.getString("kind"))!!,
            Inputs(o.optString("stock"), o.optString("kerf"), rows, o.optString("width"), o.optString("height"),
                o.optBoolean("rotate", true), Cuts.Way.of(o.optString("way")) ?: if (o.optBoolean("horizontal", true)) Cuts.Way.ACROSS else Cuts.Way.DOWN, // before 1.2.0 a yes or no
                 o.optString("corner"), o.optString("spring")), o.optLong("updated"))
    }.getOrNull()
}

/** The named plans, newest change first, in the app's preferences (out of backups). */
class SavedPlanStore(private val kv: KeyValues) {
    fun list(): List<SavedPlans.Entry> = runCatching {
        val a = JSONArray(kv.get(KEY) ?: "[]")
        (0 until a.length()).mapNotNull { SavedPlans.parse(a.getJSONObject(it)) }
    }.getOrDefault(emptyList()).sortedByDescending { it.updated }

    /** Keeps [inputs] as [name] (a plan of the same kind and name is replaced; without a name it takes the first free «Plan N»). Its id, or null when there are already [SavedPlans.MAX]: none is ever dropped. */
    fun save(name: String, kind: SavedPlans.Kind, inputs: SavedPlans.Inputs, at: Long): Long? {
        val all = list()
        val title = name.trim().take(60).ifEmpty { (1..SavedPlans.MAX + 1).map { "Plan $it" }.first { n -> all.none { it.name.equals(n, ignoreCase = true) } } }
        val same = all.firstOrNull { it.kind == kind && it.name.equals(title, ignoreCase = true) }
        if (same == null && all.size >= SavedPlans.MAX) return null
        val id = same?.id ?: ((all.maxOfOrNull { it.id } ?: 0) + 1)
        val e = SavedPlans.Entry(id, title, kind, inputs.copy(rows = inputs.rows.take(Cuts.MAX_PIECES)), at)
        write(listOf(e) + all.filterNot { it.id == id })
        return id
    }

    fun delete(id: Long) = write(list().filterNot { it.id == id })
    private fun write(list: List<SavedPlans.Entry>) = kv.put(KEY, JSONArray(list.map(SavedPlans::json)).toString())

    companion object { private const val KEY = "saved_plans" }
}
