package com.zirakusa.nivel.data

import org.json.JSONArray
import org.json.JSONObject

/** What the EMT page keeps, on the phone only: each size's bender («Mi dobladora»), the choices, the route being drawn and the ones saved with a name. */
class EmtStore(private val kv: KeyValues) {
    /** A route as it was drawn; it is worked out again when opened. */
    data class Job(val size: Emt.Size = Emt.Size.HALF, val steps: List<Emt.Step> = emptyList(), val reference: Emt.Reference = Emt.Reference.BACK, val fromEnd: Boolean = false)
    data class Saved(val id: Long, val name: String, val job: Job, val updated: Long)

    /** This size's bender: the person's own numbers, or the factory ones when there are none (or they make no sense). */
    fun bender(size: Emt.Size): Emt.Bender = runCatching {
        val o = JSONObject(kv.get(BENDER + size.key)!!)
        Emt.Bender(o.getDouble("od"), o.getDouble("radius"), o.getDouble("take_up"), o.getDouble("shoe")).takeIf { it.valid }
    }.getOrNull() ?: Emt.Bender.of(size)
    /** Null brings the factory numbers back. */
    fun setBender(size: Emt.Size, b: Emt.Bender?) = kv.put(BENDER + size.key, b?.takeIf { it.valid && it != Emt.Bender.of(size) }
        ?.let { JSONObject().put("od", it.od).put("radius", it.radius).put("take_up", it.takeUp).put("shoe", it.shoe).toString() })
    fun own(size: Emt.Size) = kv.get(BENDER + size.key) != null

    /** Inches unless the person chose cm or mm here. */
    var unit: LengthUnit
        get() = LengthUnit.from(kv.get(UNIT))?.takeIf { it in UNITS } ?: LengthUnit.IN
        set(value) = kv.put(UNIT, value.key)

    var draft: Job
        get() = runCatching { parseJob(JSONObject(kv.get(DRAFT)!!)) }.getOrNull() ?: Job()
        set(value) = kv.put(DRAFT, json(value).toString())

    fun list(): List<Saved> = runCatching {
        val a = JSONArray(kv.get(SAVED) ?: "[]")
        (0 until a.length()).mapNotNull { i -> runCatching { a.getJSONObject(i).let { Saved(it.getLong("id"), it.getString("name"), parseJob(it.getJSONObject("job"))!!, it.optLong("updated")) } }.getOrNull() }
    }.getOrDefault(emptyList()).sortedByDescending { it.updated }

    /** Keeps [job] as [name] (one with the same name is replaced). Its id, or null when there are already [MAX]: nothing saved is ever dropped. */
    fun save(name: String, job: Job, at: Long): Long? {
        val all = list()
        val title = name.trim().take(60).ifEmpty { (1..MAX + 1).map { "EMT $it" }.first { n -> all.none { it.name.equals(n, ignoreCase = true) } } }
        val same = all.firstOrNull { it.name.equals(title, ignoreCase = true) }
        if (same == null && all.size >= MAX) return null
        val id = same?.id ?: ((all.maxOfOrNull { it.id } ?: 0) + 1)
        write(listOf(Saved(id, title, job, at)) + all.filterNot { it.id == id })
        return id
    }
    fun delete(id: Long) = write(list().filterNot { it.id == id })
    private fun write(list: List<Saved>) = kv.put(SAVED, JSONArray(list.map {
        JSONObject().put("id", it.id).put("name", it.name).put("updated", it.updated).put("job", json(it.job)) }).toString())

    companion object {
        val UNITS = listOf(LengthUnit.IN, LengthUnit.CM, LengthUnit.MM)
        const val MAX = 100
        private const val BENDER = "emt_bender_"; private const val UNIT = "emt_unit"; private const val DRAFT = "emt_draft"; private const val SAVED = "emt_saved"

        fun json(j: Job): JSONObject = JSONObject().put("size", j.size.key).put("reference", j.reference.key).put("from_end", j.fromEnd)
            .put("steps", JSONArray(j.steps.map { s -> JSONObject().put("dir", s.dir.key).put("length", s.length).apply { s.turn?.let { put("turn", it) } } }))

        fun parseJob(o: JSONObject): Job? {
            val a = o.getJSONArray("steps")
            return Job(Emt.Size.from(o.getString("size")) ?: return null, (0 until minOf(a.length(), Emt.MAX_STEPS)).map { i ->
                val s = a.getJSONObject(i)
                Emt.Step(Emt.Dir.from(s.getString("dir")) ?: return null, s.getDouble("length").takeIf { it > 0 && it <= Emt.MAX_LEG } ?: return null, if (s.has("turn")) s.getDouble("turn") else null)
            }, Emt.Reference.from(o.optString("reference")) ?: Emt.Reference.BACK, o.optBoolean("from_end"))
        }
    }
}
