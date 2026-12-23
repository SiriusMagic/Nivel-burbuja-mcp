package com.zirakusa.nivel.mcp

import com.zirakusa.nivel.mcp.WorkshopTools.written
import com.zirakusa.nivel.data.Build
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.EmtAssist
import com.zirakusa.nivel.data.EmtStore
import com.zirakusa.nivel.data.Format
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.ProjectStore
import com.zirakusa.nivel.data.Room
import com.zirakusa.nivel.data.Units
import com.zirakusa.nivel.mcp.LevelTools.Tool
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * The 1.1.0 tools («Obra»): EMT bending, the building calculators and the room by hand only calculate; the saved routes,
 * the materials and the projects are only read. Every argument is checked; what is typed goes through data/Calc.
 */
internal object BuildTools {
    private fun obj(vararg props: Pair<String, JSONObject>) = JSONObject()
        .put("type", "object").put("properties", JSONObject().apply { props.forEach { (k, v) -> put(k, v) } }).put("required", JSONArray()).put("additionalProperties", false)
    private fun of(type: String, d: String) = JSONObject().put("type", type).put("description", d)
    private fun choice(d: String, values: List<String>) = of("string", d).put("enum", JSONArray(values))
    /** A number, or text such as «12 3/8» or «30 cm». */
    private fun length(d: String) = JSONObject().put("type", JSONArray(listOf("number", "string"))).put("description", d)
    private fun list(d: String) = of("array", d).put("items", JSONObject().put("type", "object"))
    private fun fail(message: String): Nothing = throw ToolFailure("BAD_ARGUMENT", message)

    private const val CHECK = "Check the local code; this does not replace an electrician or an engineer."

    val tools = listOf(
        Tool("level_emt_bend", "EMT conduit bending: from the route (a direction and a length for each leg) or a preset (stub_90, offset, saddle_3, saddle_4, " +
            "back_to_back) to the cut length and the marks. mark_in is where the bender's arrow goes (take-up already taken off); start_in is where the bend " +
            "geometrically starts. Uses the bender kept on the phone (Mi dobladora) unless bender is given. With possible=false it gives the warnings and no marks. Pure calculation.", false,
            obj("size" to choice("Trade size; default 1/2.", Emt.Size.entries.map { it.key }),
                "route" to list("Legs in order, each {direction ${Emt.Dir.entries.joinToString("|") { it.key }}, length, turn_degrees (optional: bend only this much towards direction; default 90)}. Lengths reach the reference line of the next bend."),
                "preset" to of("object", "Instead of route: {type ${EmtAssist.Kind.entries.joinToString("|") { it.key }}, height (stub, offset or obstacle), distance (to the end of the offset, the middle of the obstacle or between backs), width (saddle_4 top, or the second stub), angle (default 30; saddle_3's middle bend 45), after (straight left at the end, default 12 in)}."),
                "unit" to choice("Unit of plain numbers; default in.", EmtStore.UNITS.map { it.key }),
                "reference" to choice("What lengths are measured to: the back of the bend (default), the tube's axis or its inner side.", Emt.Reference.entries.map { it.key }),
                "measure_from" to choice("Which end of the tube marks are measured from; default start.", listOf("start", "end")),
                "bender" to of("object", "This bender's own numbers, inches: any of {take_up_in, radius_in, od_in, shoe_in}."),
                "stock_length" to length("Length of the tubes bought; default 10 ft."))),
        Tool("level_emt_routes", "Doblado EMT: the routes saved with a name on the phone. Without route_id, the list; with it, its legs, cut length and marks. Read only.", false,
            obj("route_id" to of("integer", "One saved route."))),
        Tool("level_build_calc", "Building calculators: ${Build.all.joinToString { it.id }}. Without calculator, lists them with their inputs and starting values. " +
            "Inputs left out take their starting value (listed in assumed; typical_assumed names the ones that are only usual figures: ask for the product's own, or check the job and the local code). In the list, typical says product or practice. Results in SI (m, m2, m3) and as text. Pure calculation. $CHECK", false,
            obj("calculator" to choice("Which one.", Build.all.map { it.id }),
                "inputs" to of("object", "Values by input key: a number (read in unit; small sizes in cm or in), text with its unit («4 in», «2,5 m»), or an option."),
                "group" to choice("List only this group.", Build.Group.entries.map { it.key }),
                "unit" to choice("Units for plain numbers, starting values and texts; default the one chosen in Herramientas.", LengthUnit.entries.map { it.key }))),
        Tool("level_room", "Room by hand: walls walked in order, each with a direction and a length; the last one closes by itself. Gives area, perimeter, the closing wall, " +
            "the corners (for level_plan's points) and, with ceiling_height, walls and volume. Pure calculation.", false,
            obj("walls" to list("In order, each {direction ${Room.DIRS.joinToString("|") { it.key }}, length}. Up to ${Room.MAX_WALLS}."),
                "ceiling_height" to length("Adds walls_m2 and volume_m3."), "unit" to choice("Unit of plain numbers; default the one chosen in Herramientas.", LengthUnit.entries.map { it.key }))),
        Tool("level_materials", "Lista de materiales: what is on the phone's materials list, with quantities and whether it is ticked off. Read only.", false,
            obj("pending_only" to of("boolean", "Only what is not ticked off."))),
        Tool("level_projects", "Proyectos: the names that group what is saved. Without project_id, the list; with it, what it groups (kind, id and name). Read only.", false,
            obj("project_id" to of("integer", "One project."))),
    )

    fun call(name: String, a: JSONObject, data: LevelData): JSONObject = when (name) {
        "level_emt_bend" -> bend(a, data)
        "level_emt_routes" -> routes(a, data)
        "level_build_calc" -> calc(a, data)
        "level_room" -> room(a, data)
        "level_materials" -> materials(a, data)
        else -> projects(a, data)
    }

    private fun <T> pick(a: JSONObject, key: String, default: T, from: (String) -> T?, names: List<String>): T =
        if (!a.has(key)) default else (a.opt(key) as? String)?.let(from) ?: fail("$key must be one of ${names.joinToString()}.")
    private fun unit(a: JSONObject, data: LevelData) = pick(a, "unit", data.lengthUnit(), { LengthUnit.from(it) }, LengthUnit.entries.map { it.key })
    private fun only(o: JSONObject, where: String, vararg keys: String) = o.keys().forEach { if (it !in keys) fail("$where: unknown key «$it».") }
    private fun items(a: JSONObject, key: String, max: Int): List<JSONObject> {
        val l = a.opt(key) as? JSONArray ?: fail("$key must be a list.")
        if (l.length() !in 1..max) fail("$key must have from 1 to $max entries.")
        return (0 until l.length()).map { l.opt(it) as? JSONObject ?: fail("$key[$it] must be an object.") }
    }
    /** Inches from a number in [unit] or a text with its own. */
    private fun inches(o: JSONObject, key: String, where: String, unit: LengthUnit): Double = when (val v = o.opt(key)) {
        is Number -> v.toDouble().let { unit.toMetres(it) / Emt.INCH }
        is String -> Emt.parse(v, unit)
        else -> null
    }?.takeIf { it.isFinite() && it > 0 && it <= Emt.MAX_LEG } ?: fail("$where$key must be a length above 0 and up to 100 ft.")
    private fun degrees(o: JSONObject, key: String, where: String, max: Double): Double =
        (o.opt(key) as? Number)?.toDouble()?.takeIf { it.isFinite() && it > 0 && it <= max } ?: fail("$where$key must be degrees above 0 and up to ${max.toInt()}.")
    private fun direction(o: JSONObject, where: String, allowed: List<Emt.Dir>) =
        Emt.Dir.from(o.opt("direction") as? String)?.takeIf { it in allowed } ?: fail("$where.direction must be one of ${allowed.joinToString { it.key }}.")

    private fun bend(a: JSONObject, data: LevelData): JSONObject {
        val size = pick(a, "size", Emt.Size.HALF, { Emt.Size.from(it) }, Emt.Size.entries.map { it.key })
        val unit = pick(a, "unit", LengthUnit.IN, { k -> LengthUnit.from(k)?.takeIf { it in EmtStore.UNITS } }, EmtStore.UNITS.map { it.key })
        if (a.has("route") == a.has("preset")) fail("Give exactly one of route or preset.")
        val steps = if (a.has("route")) items(a, "route", Emt.MAX_STEPS).mapIndexed { i, o ->
            only(o, "route[$i]", "direction", "length", "turn_degrees")
            Emt.Step(direction(o, "route[$i]", Emt.Dir.entries), inches(o, "length", "route[$i].", unit), if (o.has("turn_degrees")) degrees(o, "turn_degrees", "route[$i].", 180.0) else null)
        } else preset(a.opt("preset") as? JSONObject ?: fail("preset must be an object."), unit)
        val reference = pick(a, "reference", Emt.Reference.BACK, { Emt.Reference.from(it) }, Emt.Reference.entries.map { it.key })
        val fromEnd = pick(a, "measure_from", false, { mapOf("start" to false, "end" to true)[it] }, listOf("start", "end"))
        val kept = data.bender(size)
        val bender = if (!a.has("bender")) kept else (a.opt("bender") as? JSONObject ?: fail("bender must be an object.")).let { b ->
            only(b, "bender", "take_up_in", "radius_in", "od_in", "shoe_in")
            fun n(k: String, d: Double) = if (!b.has(k)) d else (b.opt(k) as? Number)?.toDouble() ?: fail("bender.$k must be a number of inches.")
            Emt.Bender(n("od_in", kept.od), n("radius_in", kept.radius), n("take_up_in", kept.takeUp), n("shoe_in", kept.shoe)).takeIf { it.valid } ?: fail("bender: those numbers cannot be a bender's.")
        }
        val stock = if (a.has("stock_length")) inches(a, "stock_length", "", unit) else Emt.STOCK
        return route(size, steps, reference, fromEnd, bender, stock)
    }

    private fun preset(p: JSONObject, unit: LengthUnit): List<Emt.Step> {
        only(p, "preset", "type", "height", "distance", "width", "angle", "after")
        val kind = EmtAssist.Kind.from(p.opt("type") as? String) ?: fail("preset.type must be one of ${EmtAssist.Kind.entries.joinToString { it.key }}.")
        if (p.has("width") != kind.wide) fail(if (kind.wide) "preset.width is needed for ${kind.key}." else "preset.width does not go with ${kind.key}.")
        val ask = EmtAssist.Ask(kind, inches(p, "height", "preset.", unit), inches(p, "distance", "preset.", unit), if (kind.wide) inches(p, "width", "preset.", unit) else 0.0,
            if (p.has("angle")) degrees(p, "angle", "preset.", 120.0) else if (kind == EmtAssist.Kind.SADDLE_3) 45.0 else 30.0, if (p.has("after")) inches(p, "after", "preset.", unit) else 12.0)
        return EmtAssist.steps(ask) ?: fail("preset: those numbers do not make a ${kind.key} (is the distance long enough for the height and angle?).")
    }

    private fun route(size: Emt.Size, steps: List<Emt.Step>, reference: Emt.Reference, fromEnd: Boolean, bender: Emt.Bender, stock: Double): JSONObject {
        val r = Emt.solve(steps, bender, reference, fromEnd, stock) ?: fail("The route cannot be worked out.")
        fun n(v: Double) = Math.round(v * 1000) / 1000.0
        val out = JSONObject().put("size", size.key).put("possible", r.possible).put("reference", reference.key).put("measured_from", if (fromEnd) "end" else "start")
            .put("bender", JSONObject().put("take_up_in", bender.takeUp).put("radius_in", bender.radius).put("od_in", bender.od).put("shoe_in", bender.shoe))
            .put("warnings", JSONArray(r.notices.map { JSONObject().put("code", it.problem.name).put("stops", it.problem.stops).put("leg", it.leg).put("value", n(it.value)) }))
            .put("note", "Take-up, radius and shoe are this bender's own numbers: check them on yours. NEC 358.26: no more than 360° of bends between pull points. $CHECK")
        if (!r.possible) return out
        return out.put("cut_length_in", n(r.cut)).put("cut_length_text", Emt.text(r.cut, LengthUnit.IN)).put("tubes", r.pieces).put("couplings_in", JSONArray(r.couplings.map(::n)))
            .put("bends_total_degrees", Format.round1(r.degrees)).put("marks", JSONArray(r.marks.map { m ->
                JSONObject().put("bend", m.number).put("mark_in", n(m.mark)).put("mark_text", Emt.text(m.mark, LengthUnit.IN)).put("start_in", n(m.start)).put("end_in", n(m.end))
                    .put("angle_degrees", Format.round1(m.angle)).put("rotate_degrees", Format.round1(m.rotate)).put("tube", m.piece).put("mark_on_tube_in", n(m.pieceMark))
            })).put("rotate_hint", "rotate_degrees: turn the tube this much from the previous bend before bending; + is clockwise looking from the end marks are measured from.")
    }

    private fun routes(a: JSONObject, data: LevelData): JSONObject {
        val all = data.emtRoutes()
        if (!a.has("route_id")) return JSONObject().put("total", all.size).put("routes", JSONArray(all.map {
            JSONObject().put("id", it.id).put("name", written(it.name)).put("size", it.job.size.key).put("legs", it.job.steps.size).put("updated", Instant.ofEpochMilli(it.updated).toString()) }))
        val s = all.byId(a, "route_id", "saved route") { it.id }
        return route(s.job.size, s.job.steps, s.job.reference, s.job.fromEnd, data.bender(s.job.size), Emt.STOCK).put("id", s.id).put("name", written(s.name))
            .put("route", JSONArray(s.job.steps.map { t -> JSONObject().put("direction", t.dir.key).put("length_in", t.length).apply { t.turn?.let { put("turn_degrees", it) } } }))
    }
    private fun <T> List<T>.byId(a: JSONObject, key: String, what: String, id: (T) -> Long): T {
        val n = (a.opt(key) as? Number)?.takeIf { it is Int || it is Long }?.toLong() ?: fail("$key must be an integer.")
        return firstOrNull { id(it) == n } ?: throw ToolFailure("NOT_FOUND", "There is no $what $n.")
    }

    private fun calc(a: JSONObject, data: LevelData): JSONObject {
        val system = Build.System.of(unit(a, data))
        if (!a.has("calculator")) {
            if (a.has("inputs")) fail("inputs goes with calculator.")
            val group = pick(a, "group", null, { k -> Build.Group.entries.firstOrNull { it.key == k } }, Build.Group.entries.map { it.key })
            return JSONObject().put("calculators", JSONArray(Build.all.filter { group == null || it.group == group }.map { d ->
                JSONObject().put("id", d.id).put("group", d.group.key).put("inputs", JSONArray(d.inputs.map { i ->
                    JSONObject().put("key", i.key).put("kind", i.kind.name.lowercase()).put("start", Build.start(i, system)).apply {
                        if (i.options.isNotEmpty()) put("options", JSONArray(i.options)); if (i.only.isNotEmpty()) put("only_for", JSONArray(i.only.toList())); if (i.optional) put("optional", true)
                        i.typical?.let { put("typical", it.key) } }
                }))
            }))
        }
        if (a.has("group")) fail("group only filters the list: leave calculator out.")
        val id = a.opt("calculator") as? String ?: fail("calculator must be text.")
        val d = Build.find(id) ?: throw ToolFailure("NOT_FOUND", "No calculator called «$id». Call without calculator for the list.")
        val given = if (!a.has("inputs")) JSONObject() else a.opt("inputs") as? JSONObject ?: fail("inputs must be an object.")
        only(given, "inputs", *d.inputs.map { it.key }.toTypedArray())
        val texts = given.keys().asSequence().associateWith { k -> when (val v = given.opt(k)) {
            // Plain digits, never «1.0E-4», and choices such as 12 or 2 as they are written.
            is Number -> v.toDouble().takeIf { it.isFinite() }?.let { java.math.BigDecimal(it.toString()).stripTrailingZeros().toPlainString() }
            is String -> v.take(40); else -> null } ?: fail("inputs.$k must be a number or text.") }
            // Ohm's law starts with two filled in: when any is given, only the given ones count.
            .let { t -> if (d.id == "ohm" && t.isNotEmpty()) d.inputs.associate { it.key to (t[it.key] ?: "") } else t }
        val asked = Build.asked(d, texts)
        texts.keys.firstOrNull { k -> asked.none { it.key == k } }?.let { fail("inputs.$it does not go with the option chosen.") }
        val values = try { Build.values(d, texts, system) } catch (e: Build.BadInput) { fail("inputs.${e.key} is missing or cannot be read.") }
        val outs = d.formula(values) ?: throw ToolFailure("IMPOSSIBLE", "It does not work out with those numbers.")
        return JSONObject().put("calculator", d.id)
            .put("assumed", JSONObject().apply { asked.filter { it.key !in texts && Build.start(it, system).isNotEmpty() }.forEach { put(it.key, Build.start(it, system)) } })
            .put("typical_assumed", JSONArray(asked.filter { it.key !in texts && it.typical != null }.map { it.key }))
            .put("results", JSONObject().apply { outs.forEach { o -> put(o.key, JSONObject().apply {
                if (o.show == Build.Show.VERDICT) put("ok", o.value > 0).apply { if (o.key == "fits") put("only_tilted", o.value == 1.0) }
                else put("value", Math.round(o.value * 1e6) / 1e6).put("unit", unitOf(o.show)).put("text", Build.text(o, system)) }) } })
            .apply { if (d.code) put("note", CHECK) }
    }
    private fun unitOf(s: Build.Show) = when (s) { Build.Show.LENGTH, Build.Show.SMALL -> "m"; Build.Show.AREA -> "m2"; Build.Show.VOLUME -> "m3"; Build.Show.PERCENT -> "%"; Build.Show.ANGLE -> "deg"
        Build.Show.TONNES -> "t"; Build.Show.LITRES -> "L"; Build.Show.VOLTS -> "V"; Build.Show.AMPS -> "A"; Build.Show.OHMS -> "ohm"; Build.Show.WATTS -> "W"; else -> "" }

    private fun room(a: JSONObject, data: LevelData): JSONObject {
        val unit = unit(a, data); val base = Build.System.of(unit).base
        val walls = items(a, "walls", Room.MAX_WALLS).mapIndexed { i, o -> only(o, "walls[$i]", "direction", "length"); Room.Wall(direction(o, "walls[$i]", Room.DIRS), inches(o, "length", "walls[$i].", unit) * Emt.INCH) }
        val height = if (a.has("ceiling_height")) inches(a, "ceiling_height", "", unit) * Emt.INCH else null
        val r = Room.solve(walls); val s = r.shape ?: throw ToolFailure("IMPOSSIBLE", "Those walls cross or enclose nothing: check the directions.")
        return JSONObject().put("area_m2", Format.round2(s.area)).put("perimeter_m", Format.round2(s.perimeter)).put("closing_wall_m", Format.round2(r.closing))
            .put("text", "${Units.area(s.area, base)} · ${Units.length(s.perimeter, unit)}").put("points", JSONArray(r.corners.map { JSONObject().put("x", Math.round(it.x * 1000) / 1000.0).put("y", Math.round(it.y * 1000) / 1000.0) }))
            .apply { if (height != null) put("walls_m2", Format.round2(Room.wallArea(s, height))).put("volume_m3", Format.round2(Room.volume(s, height))) }
    }

    private fun materials(a: JSONObject, data: LevelData): JSONObject {
        val pending = if (!a.has("pending_only")) false else a.opt("pending_only") as? Boolean ?: fail("pending_only must be true or false.")
        val all = data.materials()
        return JSONObject().put("total", all.size).put("pending", all.count { !it.done }).put("items", JSONArray(all.filter { !pending || !it.done }.map {
            JSONObject().put("id", it.id).put("name", written(it.name)).put("quantity", written(it.quantity)).put("done", it.done).apply { if (it.from.isNotEmpty()) put("from", written(it.from)) } }))
    }

    private fun projects(a: JSONObject, data: LevelData): JSONObject {
        val all = data.projects()
        if (!a.has("project_id")) return JSONObject().put("total", all.size).put("projects", JSONArray(all.map {
            JSONObject().put("id", it.id).put("name", written(it.name)).put("updated", Instant.ofEpochMilli(it.updated).toString()) }))
        val p = all.byId(a, "project_id", "project") { it.id }
        fun name(r: ProjectStore.Ref): String? = when (r.kind) {
            ProjectStore.Kind.EMT -> data.emtRoutes().firstOrNull { it.id == r.id }?.name
            ProjectStore.Kind.PLAN -> data.plans().firstOrNull { it.id == r.id }?.name
            ProjectStore.Kind.FORM -> data.forms().firstOrNull { it.id == r.id }?.name
            ProjectStore.Kind.MEASUREMENT -> data.measurements().firstOrNull { it.id == r.id }?.mode?.name?.lowercase()
            ProjectStore.Kind.CAPTURE -> data.captures().firstOrNull { it.id == r.id && it.deleted == null }?.title
            ProjectStore.Kind.MATERIAL -> data.materials().firstOrNull { it.id == r.id }?.let { "${it.name} ${it.quantity}".trim() }
        }
        // A thing deleted elsewhere is left out, as on the phone.
        return JSONObject().put("id", p.id).put("name", written(p.name)).put("things", JSONArray(p.refs.mapNotNull { r -> name(r)?.let { JSONObject().put("kind", r.kind.key).put("id", r.id).put("name", written(it)) } }))
    }
}
