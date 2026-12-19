package com.zirakusa.nivel.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/**
 * «Formularios»: a measuring sheet of your own. Each form has typed fields (measure, angle, number, text, yes/no,
 * one choice, several choices, formula) and rows of values, one per thing measured (each window, each room). A
 * formula uses the other fields by their [Field.id] («ancho * alto») and is worked out by [Calc] (no `eval`). Measures
 * can carry a target with a tolerance, so a value out of it is flagged. Kept on the phone (preferences, JSON) and
 * exported as CSV. Pure and tested.
 */
object Forms {
    enum class Type(val key: String) {
        MEASURE("measure"), ANGLE("angle"), NUMBER("number"), TEXT("text"), YESNO("yesno"), CHOICE("choice"), MULTI("multi"), FORMULA("formula");
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } }
    }

    data class Field(val id: String, val label: String, val type: Type, val unit: LengthUnit = LengthUnit.M,
        val options: List<String> = emptyList(), val formula: String = "", val target: Double? = null, val tolerance: Double? = null,
        val note: String = "")

    data class Form(val id: Long, val name: String, val fields: List<Field>, val rows: List<Map<String, String>>, val updated: Long)

    /** What one cell holds once read: a value (for measures, angles, numbers and formulas), its text and any problem. */
    data class Cell(val quantity: Calc.Quantity?, val text: String, val problem: String? = null, val outOfTolerance: Boolean = false)

    const val MAX_FIELDS = 40
    const val MAX_ROWS = 500

    /** A field's name for formulas from its label: «Ancho total» → «ancho_total»; unique among [taken]. */
    fun slug(label: String, taken: Set<String>): String {
        val plain = Normalizer.normalize(label.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        var base = plain.replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "campo" }
        if (base[0].isDigit()) base = "c_$base"
        if (base in RESERVED) base = "${base}_1"
        var id = base; var n = 2
        while (id in taken) id = "${base}_${n++}"
        return id
    }
    private val RESERVED = setOf("pi", "sqrt", "sin", "cos", "tan", "asin", "acos", "atan", "abs", "round", "mm", "cm", "m", "km", "in", "ft", "yd")

    /** The value of [field] in [row]; formulas follow the fields they use (a loop is a problem, not a hang). */
    fun cell(form: Form, row: Map<String, String>, field: Field, unit: LengthUnit, visiting: Set<String> = emptySet()): Cell {
        val raw = row[field.id].orEmpty().trim()
        fun numeric(q: Calc.Quantity, dim: Int): Cell {
            val text = when (field.type) {
                Type.ANGLE -> Format.angle(q.value)
                else -> Calc.text(q, if (field.type == Type.MEASURE) field.unit else unit)
            }
            val out = field.target != null && field.tolerance != null && dim == q.dim &&
                kotlin.math.abs(q.value - field.target) > field.tolerance + 1e-12
            return Cell(q, text, outOfTolerance = out)
        }
        return when (field.type) {
            Type.TEXT, Type.CHOICE -> Cell(null, raw)
            Type.MULTI -> Cell(null, raw.split('|').filter { it.isNotBlank() }.joinToString(", "))
            Type.YESNO -> Cell(if (raw.isEmpty()) null else Calc.Quantity(if (raw == "1") 1.0 else 0.0), when (raw) { "1" -> "sí"; "0" -> "no"; else -> "" })
            Type.MEASURE, Type.ANGLE, Type.NUMBER -> {
                if (raw.isEmpty()) return Cell(null, "")
                val q = try { Calc.evaluate(raw) } catch (e: Calc.Error) { return Cell(null, raw, e.message) }
                when (field.type) {
                    Type.MEASURE -> when (q.dim) {
                        0 -> numeric(Calc.Quantity(field.unit.toMetres(q.value), 1), 1)
                        1 -> numeric(q, 1)
                        else -> Cell(null, raw, "A measure is a length.")
                    }
                    else -> if (q.dim == 0) numeric(q, 0) else Cell(null, raw, "A plain number is expected.")
                }
            }
            Type.FORMULA -> {
                if (field.formula.isBlank()) return Cell(null, "", "The formula is empty.")
                if (field.id in visiting) return Cell(null, "", "The formula refers to itself.")
                val seen = visiting + field.id
                val q = try {
                    Calc.evaluate(field.formula) { name ->
                        val other = form.fields.firstOrNull { it.id == name } ?: return@evaluate null
                        val c = cell(form, row, other, unit, seen)
                        c.problem?.let { throw Calc.Error("BAD_FIELD", "«${other.label}»: $it") }
                        c.quantity ?: throw Calc.Error("MISSING", "«${other.label}» has no value.")
                    }
                } catch (e: Calc.Error) { return Cell(null, "", e.message) }
                numeric(q, q.dim)
            }
        }
    }

    /** Formulas that use names no field has, or form loops: the field's label and why. */
    fun problems(form: Form): List<Pair<String, String>> = form.fields.filter { it.type == Type.FORMULA }.mapNotNull { f ->
        val names = try { Calc.names(f.formula) } catch (e: Calc.Error) { return@mapNotNull f.label to (e.message ?: "") }
        val unknown = names.filter { n -> form.fields.none { it.id == n } }
        if (unknown.isNotEmpty()) f.label to "Unknown: ${unknown.joinToString()}" else null
    }

    /** The whole form as CSV (one row per row, one column per field), with formulas worked out. */
    fun csv(form: Form, unit: LengthUnit): String = buildString {
        fun cell(t: String) = Cuts.safe(t).let { if (it.any { c -> c == ';' || c == '"' || c == '\n' }) "\"" + it.replace("\"", "\"\"") + "\"" else it }
        append(form.fields.joinToString(";") { cell(it.label) }).append('\n')
        form.rows.forEach { row -> append(form.fields.joinToString(";") { f -> cell(cell(form, row, f, unit).text) }).append('\n') }
    }

    fun json(form: Form): JSONObject = JSONObject().put("id", form.id).put("name", form.name).put("updated", form.updated)
        .put("fields", JSONArray(form.fields.map { f ->
            JSONObject().put("id", f.id).put("label", f.label).put("type", f.type.key).put("unit", f.unit.key)
                .put("options", JSONArray(f.options)).put("formula", f.formula).put("note", f.note)
                .apply { f.target?.let { put("target", it) }; f.tolerance?.let { put("tolerance", it) } }
        }))
        .put("rows", JSONArray(form.rows.map { JSONObject(it as Map<*, *>) }))

    fun parse(o: JSONObject): Form? = runCatching {
        val fields = o.getJSONArray("fields").let { a -> (0 until a.length()).mapNotNull { i ->
            val f = a.getJSONObject(i)
            val type = Type.from(f.optString("type")) ?: return@mapNotNull null
            Field(f.getString("id"), f.getString("label"), type, LengthUnit.from(f.optString("unit")) ?: LengthUnit.M,
                f.optJSONArray("options")?.let { op -> (0 until op.length()).map { op.getString(it) } } ?: emptyList(),
                f.optString("formula"), if (f.has("target")) f.getDouble("target") else null,
                if (f.has("tolerance")) f.getDouble("tolerance") else null, f.optString("note"))
        } }
        val rows = o.getJSONArray("rows").let { a -> (0 until a.length()).map { i ->
            val r = a.getJSONObject(i); r.keys().asSequence().associateWith { r.getString(it) }
        } }
        Form(o.getLong("id"), o.getString("name"), fields, rows, o.optLong("updated"))
    }.getOrNull()
}

/** «Formularios» kept in the app's preferences (out of backups), newest change first. */
class FormStore(private val kv: KeyValues) {
    fun list(): List<Forms.Form> = runCatching {
        val a = JSONArray(kv.get(KEY) ?: "[]")
        (0 until a.length()).mapNotNull { Forms.parse(a.getJSONObject(it)) }
    }.getOrDefault(emptyList()).sortedByDescending { it.updated }

    fun get(id: Long) = list().firstOrNull { it.id == id }
    fun nextId() = (list().maxOfOrNull { it.id } ?: 0) + 1

    fun save(form: Forms.Form) {
        val others = list().filterNot { it.id == form.id }
        kv.put(KEY, JSONArray((listOf(form) + others).take(MAX).map(Forms::json)).toString())
    }

    fun delete(id: Long) = kv.put(KEY, JSONArray(list().filterNot { it.id == id }.map(Forms::json)).toString())

    companion object {
        const val MAX = 100
        private const val KEY = "forms"
    }
}
