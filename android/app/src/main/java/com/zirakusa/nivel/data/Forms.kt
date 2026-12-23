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
        MEASURE("measure"), ANGLE("angle"), NUMBER("number"), TEXT("text"), YESNO("yesno"), CHOICE("choice"), MULTI("multi"), FORMULA("formula"), CONVERSION("conversion");
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } }
    }

    data class Field(val id: String, val label: String, val type: Type, val unit: LengthUnit = LengthUnit.M,
        val options: List<String> = emptyList(), val formula: String = "", val target: Double? = null, val tolerance: Double? = null,
        val note: String = "", val locked: Boolean = false)

    /** [cover] and [conclusion] are the optional first and last texts of the PDF report. */
    data class Form(val id: Long, val name: String, val fields: List<Field>, val rows: List<Map<String, String>>, val updated: Long,
        val cover: String = "", val conclusion: String = "")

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
            Type.FORMULA, Type.CONVERSION -> {
                if (field.formula.isBlank()) return Cell(null, "", if (field.type == Type.CONVERSION) "Choose the field to convert." else "The formula is empty.")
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
                // A conversion shows the same value in its own unit (its field's [Field.unit]); a formula in the form's unit.
                if (field.type == Type.CONVERSION) Cell(q, if (q.dim == 1) Units.length(q.value, field.unit) else Calc.text(q, field.unit)) else numeric(q, q.dim)
            }
        }
    }

    /** Formulas that use names no field has, or form loops: the field's label and why. */
    fun problems(form: Form): List<Pair<String, String>> = form.fields.filter { it.type == Type.FORMULA || it.type == Type.CONVERSION }.mapNotNull { f ->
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

    /** A copy of row [index] right after it (a full form keeps its rows). */
    fun duplicateRow(form: Form, index: Int): Form =
        if (index !in form.rows.indices || form.rows.size >= MAX_ROWS) form
        else form.copy(rows = form.rows.toMutableList().also { it.add(index + 1, form.rows[index]) })

    /** [row] (copied earlier) put in place of row [index]: only the values of fields this form has, locked ones kept. */
    fun pasteRow(form: Form, index: Int, row: Map<String, String>): Form {
        if (index !in form.rows.indices) return form
        val old = form.rows[index]
        val kept = form.fields.associate { f -> f.id to (if (f.locked) old[f.id] else row[f.id]) }.filterValues { it != null }.mapValues { it.value!! }
        return form.copy(rows = form.rows.toMutableList().also { it[index] = kept })
    }

    /** A copy of [field] after its place (or at the end), with «(2)» in its label and a new formula name. */
    fun duplicateField(form: Form, field: Field): Form {
        if (form.fields.size >= MAX_FIELDS) return form
        val label = (field.label + " (2)").take(60)
        val copy = field.copy(id = slug(label, form.fields.map { it.id }.toSet()), label = label, locked = false)
        val at = form.fields.indexOfFirst { it.id == field.id }.let { if (it < 0) form.fields.size else it + 1 }
        return form.copy(fields = form.fields.toMutableList().also { it.add(at, copy) },
            rows = form.rows.map { r -> r[field.id]?.let { r + (copy.id to it) } ?: r })
    }

    /** A field copied from this or another form added at the end, with a formula name of its own and unlocked. */
    fun pasteField(form: Form, field: Field): Form {
        if (form.fields.size >= MAX_FIELDS) return form
        return form.copy(fields = form.fields + field.copy(id = slug(field.label, form.fields.map { it.id }.toSet()), locked = false))
    }

    /** The report's pages: cover (if any), the table split into pages of [rowsPerPage] rows, conclusion (if any). */
    sealed interface Page { data object Cover : Page; data class Table(val from: Int, val to: Int) : Page; data object Conclusion : Page }
    fun reportPages(form: Form, rowsPerPage: Int): List<Page> = buildList {
        if (form.cover.isNotBlank()) add(Page.Cover)
        val n = rowsPerPage.coerceAtLeast(1)
        if (form.rows.isEmpty()) add(Page.Table(0, 0)) else (form.rows.indices step n).forEach { add(Page.Table(it, minOf(it + n, form.rows.size))) }
        if (form.conclusion.isNotBlank()) add(Page.Conclusion)
    }

    fun json(form: Form): JSONObject = JSONObject().put("id", form.id).put("name", form.name).put("updated", form.updated)
        .put("fields", JSONArray(form.fields.map { f ->
            JSONObject().put("id", f.id).put("label", f.label).put("type", f.type.key).put("unit", f.unit.key)
                .put("options", JSONArray(f.options)).put("formula", f.formula).put("note", f.note)
                .apply { f.target?.let { put("target", it) }; f.tolerance?.let { put("tolerance", it) }; if (f.locked) put("locked", true) }
        }))
        .put("cover", form.cover).put("conclusion", form.conclusion)
        .put("rows", JSONArray(form.rows.map { JSONObject(it as Map<*, *>) }))

    fun parse(o: JSONObject): Form? = runCatching {
        val fields = o.getJSONArray("fields").let { a -> (0 until a.length()).mapNotNull { i ->
            val f = a.getJSONObject(i)
            val type = Type.from(f.optString("type")) ?: return@mapNotNull null
            Field(f.getString("id"), f.getString("label"), type, LengthUnit.from(f.optString("unit")) ?: LengthUnit.M,
                f.optJSONArray("options")?.let { op -> (0 until op.length()).map { op.getString(it) } } ?: emptyList(),
                f.optString("formula"), if (f.has("target")) f.getDouble("target") else null,
                if (f.has("tolerance")) f.getDouble("tolerance") else null, f.optString("note"), f.optBoolean("locked"))
        } }
        val rows = o.getJSONArray("rows").let { a -> (0 until a.length()).map { i ->
            val r = a.getJSONObject(i); r.keys().asSequence().associateWith { r.getString(it) }
        } }
        Form(o.getLong("id"), o.getString("name"), fields, rows, o.optLong("updated"), o.optString("cover"), o.optString("conclusion"))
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

    /** False when it is a new one and there are already [MAX]: nothing kept is ever dropped. */
    fun save(form: Forms.Form): Boolean {
        val others = list().filterNot { it.id == form.id }
        if (others.size >= MAX) return false
        kv.put(KEY, JSONArray((listOf(form) + others).map(Forms::json)).toString())
        return true
    }

    fun delete(id: Long) = kv.put(KEY, JSONArray(list().filterNot { it.id == id }.map(Forms::json)).toString())

    companion object {
        const val MAX = 100
        private const val KEY = "forms"
    }
}
