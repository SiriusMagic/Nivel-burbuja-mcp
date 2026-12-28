package com.zirakusa.nivel.mcp

import com.zirakusa.nivel.data.Secrets
import com.zirakusa.nivel.data.Calc
import com.zirakusa.nivel.data.Convert
import com.zirakusa.nivel.data.Cuts
import com.zirakusa.nivel.data.Figure
import com.zirakusa.nivel.data.Format
import com.zirakusa.nivel.data.Forms
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.Miter
import com.zirakusa.nivel.data.PhotoScale
import com.zirakusa.nivel.data.SavedPlans
import com.zirakusa.nivel.data.Shapes
import com.zirakusa.nivel.data.Tape
import com.zirakusa.nivel.data.Units
import com.zirakusa.nivel.mcp.LevelTools.Tool
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * The 1.0.0 tools: Metro AR's shapes, the capture library and the forms (read only), and the workshop calculators
 * (pure calculation: nothing is read from or saved on the phone). Arguments are checked one by one; formulas go through
 * [Calc], never `eval`.
 */
internal object WorkshopTools {
    private fun obj(vararg props: Pair<String, JSONObject>) = JSONObject()
        .put("type", "object").put("properties", JSONObject().apply { props.forEach { (k, v) -> put(k, v) } })
        .put("required", JSONArray()).put("additionalProperties", false)
    private fun num(d: String) = JSONObject().put("type", "number").put("description", d)
    private fun str(d: String) = JSONObject().put("type", "string").put("description", d)
    private fun enum(d: String, values: List<String>) = str(d).put("enum", JSONArray(values))
    private fun xy() = JSONObject().put("type", "object").put("properties", JSONObject()
        .put("x", JSONObject().put("type", "number")).put("y", JSONObject().put("type", "number")))
    private val unitArg = enum("Length unit for the texts; default the one chosen in Herramientas › Ajustes.", LengthUnit.entries.map { it.key })

    val tools = listOf(
        Tool("level_ar_shapes", "Metro AR's shapes (beta): with no arguments, the line, height, angle, distance, polyline, rectangle, circle, " +
            "area or volume measured now in Herramientas › Metro AR (read only), with the advice shown about the surroundings " +
            "(dark, fast, featureless, too_close, steep) and whether a volume's height is held because the phone points almost straight up. Or give kind and points ([{x, y, z}] in metres, y up; height_m " +
            "for volume) to work a shape out without the phone. Areas use the shoelace formula (exact for concave shapes).", false,
            obj("kind" to enum("Shape to work out from points.", Shapes.Kind.entries.filter { it != Shapes.Kind.DISTANCE && it != Shapes.Kind.HEIGHT }.map { it.key }),
                "points" to JSONObject().put("type", "array").put("description", "Points in order, each {x, y, z} in metres.")
                    .put("items", JSONObject().put("type", "object")),
                "height_m" to num("Volume: how high the box rises over its base, metres."), "unit" to unitArg)),
        Tool("level_captures", "Capturas: the photos taken in Metro AR with the measures drawn on them, in folders (titles, folders, dates " +
            "and the measures' texts; never the pictures). Read only.", false,
            obj("folder_id" to JSONObject().put("type", "integer").put("description", "Folder to list; default the top."),
                "query" to str("Search in titles and measures (all folders)."),
                "limit" to JSONObject().put("type", "integer").put("description", "How many, 1–100 (default 20)."))),
        Tool("level_forms", "Formularios: the measuring forms kept in Herramientas (fields and rows, with formulas and conversions worked " +
            "out, values out of tolerance flagged, locked fields marked, and the report's cover and conclusion). Without form_id, the list. Read only.", false,
            obj("form_id" to JSONObject().put("type", "integer").put("description", "One form, with its rows."), "unit" to unitArg)),
        Tool("level_calc", "Construction calculator: + − × ÷ ^ and brackets with fractions («3/16», «72 3/16»), feet and inches («5' 7 1/2\"»), " +
            "mm, cm, m, areas (m2, ft2) and volumes, sqrt/sin/cos/tan/asin/acos/atan (degrees), abs, round, pi. Answers in the unit asked " +
            "and in feet-inches. Pure calculation (a parser of its own, nothing is run as code).", false,
            obj("expression" to str("For example «5' 7 1/2\" + 32 cm» or «3 m * 4,5 m»; up to ${Calc.MAX_LENGTH} characters."), "unit" to unitArg,
                "denominator" to JSONObject().put("type", "integer").put("description", "Fraction for feet-inches and for «rounded»: 2, 4, 8, 16, 32 or 64 (default 16)."),
                "decimals" to JSONObject().put("type", "integer").put("description", "Rounding: decimals for «rounded» (0–6). Without it, «rounded» uses the fraction when denominator is given, else 2 decimals."))),
        Tool("level_convert", "Unit converter: length, area, volume, mass, temperature, speed, pressure, force, power, flow and angle " +
            "(including slope in percent and mm per metre). Pure calculation.", false,
            obj("category" to enum("Kind of quantity.", Convert.Category.entries.map { it.key }), "value" to num("Number to convert."),
                "from" to str("Unit key, e.g. ft, m2, psi, c, gpm, percent."), "to" to str("Unit key to convert to."))),
        Tool("level_cut_boards", "Cut list for boards (one dimension): which pieces to cut from each board so the least stock is used, " +
            "with the saw's kerf, offcuts and waste, plus a CSV. Heuristic. Millimetres. Pure calculation.", false,
            obj("stock_mm" to JSONObject().put("type", "array").put("description", "Board lengths you can buy, mm.").put("items", JSONObject().put("type", "number")),
                "pieces" to JSONObject().put("type", "array").put("description", "Each {length_mm, quantity?, label?}.").put("items", JSONObject().put("type", "object")),
                "kerf_mm" to num("Saw blade width, mm (default 3)."))),
        Tool("level_cut_sheets", "Cut list for sheets (plywood, board, glass): pieces laid in strips, or one by one when that saves a sheet (always guillotine cuts), " +
            "turned when allowed, with kerf, number of sheets and waste, plus a CSV. Heuristic. Millimetres. Pure calculation.", false,
            obj("sheet_width_mm" to num("Sheet width, mm."), "sheet_height_mm" to num("Sheet height, mm."),
                "parts" to JSONObject().put("type", "array").put("description", "Each {width_mm, height_mm, quantity?, label?}.").put("items", JSONObject().put("type", "object")),
                "kerf_mm" to num("Saw blade width, mm (default 3)."),
                "rotate" to JSONObject().put("type", "boolean").put("description", "Pieces may be turned 90° (default true; false for grain)."),
                "direction" to enum("auto (default): whatever uses fewer sheets; or strips along the width (horizontal) or the height (vertical).", Cuts.Way.entries.map { it.key }))),
        Tool("level_miter", "Mitre cuts: for a corner angle (90 for a frame) or a frame of N sides, each board's angle from its edge and the " +
            "mitre saw setting; with spring_degrees also the compound mitre and bevel for crown moulding. Pure calculation.", false,
            obj("corner_degrees" to num("Corner between the two boards, 1–359."), "sides" to JSONObject().put("type", "integer").put("description", "Closed frame of N equal sides, 3–360."),
                "spring_degrees" to num("Crown moulding: its angle against the wall (e.g. 38 or 45)."))),
        Tool("level_photo_measure", "Measure on a photo (Herramientas › Anotar foto): from a scale (two points and their real distance) or a " +
            "perspective (the four corners of a real rectangle and its size), the real length of a line or path, an angle or an area of " +
            "points in pixels. Pure calculation: no photo is sent or read.", false,
            obj("scale" to JSONObject().put("type", "object").put("description", "{a: {x, y}, b: {x, y}, metres}"),
                "perspective" to JSONObject().put("type", "object").put("description", "{corners: [4 × {x, y}] round the rectangle, width_m, height_m}"),
                "points" to JSONObject().put("type", "array").put("items", xy()).put("description", "Pixels: 2+ for a line or path, 3 for an angle (vertex in the middle), 3+ for an area."),
                "measure" to enum("What to measure (default path).", listOf("path", "angle", "area")), "unit" to unitArg)),
        Tool("level_annotation", "The photo or PDF page open now in Herramientas › Anotar foto o PDF: its size, page, whether it has a scale " +
            "or perspective, and each note on it (line, angle, area with their real measure; arrow; typed text) with its pixels. Never the " +
            "picture itself. Read only.", false, obj("unit" to unitArg)),
        Tool("level_saved_plans", "Cut plans (boards, sheets) and mitre settings kept with a name in Herramientas. Without plan_id, the list; " +
            "with it, that plan worked out again (boards or sheets needed, waste, mitre angles). Read only.", false,
            obj("plan_id" to JSONObject().put("type", "integer").put("description", "One kept plan."),
                "kind" to enum("Only plans of this kind.", SavedPlans.Kind.entries.map { it.key }))),
    )

    private fun fail(msg: String): Nothing = throw ToolFailure("BAD_ARGUMENT", msg)
    private fun unit(args: JSONObject, data: LevelData): LengthUnit =
        if (!args.has("unit")) data.lengthUnit() else LengthUnit.from(args.opt("unit") as? String) ?: fail("unit must be one of ${LengthUnit.entries.joinToString { it.key }}.")
    private fun number(o: JSONObject, key: String, min: Double = 0.0, max: Double = 1e7, strictMin: Boolean = true): Double =
        (o.opt(key) as? Number)?.toDouble()?.takeIf { it.isFinite() && (if (strictMin) it > min else it >= min) && it <= max }
            ?: fail("$key must be a number ${if (strictMin) "above" else "from"} ${Calc.plain(min)} up to ${Calc.plain(max)}.")
    private fun array(o: JSONObject, key: String, max: Int): JSONArray =
        (o.opt(key) as? JSONArray)?.takeIf { it.length() in 1..max } ?: fail("$key must be a list of 1 to $max items.")

    fun call(name: String, args: JSONObject, data: LevelData): JSONObject = when (name) {
        "level_ar_shapes" -> arShapes(args, data)
        "level_captures" -> captures(args, data)
        "level_forms" -> forms(args, data)
        "level_calc" -> calc(args, data)
        "level_convert" -> convert(args)
        "level_cut_boards" -> boards(args)
        "level_cut_sheets" -> sheets(args)
        "level_miter" -> miter(args)
        "level_annotation" -> annotation(args, data)
        "level_saved_plans" -> savedPlans(args, data)
        else -> photo(args, data)
    }

    private fun measuresJson(f: Figure, m: Figure.Measures, unit: LengthUnit) = JSONObject().put("kind", f.kind.key).put("done", f.done)
        .put("points", JSONArray(f.corners.map { JSONObject().put("x", Format.round2(it.x)).put("y", Format.round2(it.y)).put("z", Format.round2(it.z)) }))
        .apply {
            m.length?.let { put("length_m", Format.round2(it)) }; m.perimeter?.let { put("perimeter_m", Format.round2(it)) }
            m.area?.let { put("area_m2", Format.round2(it)) }; m.volume?.let { put("volume_m3", Format.round2(it)) }
            m.angle?.let { put("angle_degrees", Format.round2(it)) }; m.radius?.let { put("radius_m", Format.round2(it)) }
            m.height?.let { put("height_m", Format.round2(it)) }
            if (m.sides.isNotEmpty()) put("sides_m", JSONArray(m.sides.map(Format::round2)))
        }.put("text", com.zirakusa.nivel.data.ArDrawing.summary(f, m, unit).replace('\n', ' '))

    private fun arShapes(args: JSONObject, data: LevelData): JSONObject {
        val unit = unit(args, data)
        if (!args.has("kind")) {
            if (args.has("points") || args.has("height_m")) fail("points and height_m go with kind.")
            val live = data.arShapes()?.takeIf { data.now() - it.at <= LevelTools.FRESH_MS }
                ?: throw ToolFailure("NO_READING", "Metro AR is not open: open Herramientas › Metro AR on the phone.")
            return JSONObject().put("unit", unit.key).put("shapes", JSONArray(live.figures.map { measuresJson(it, it.measures(live.cursor, live.camera, live.liveHeight), unit) }))
                .put("age_ms", data.now() - live.at)
                .put("advice", live.advice?.name?.lowercase() ?: JSONObject.NULL).put("height_held", live.heightHeld)
        }
        val kind = Shapes.Kind.from(args.opt("kind") as? String)?.takeIf { it != Shapes.Kind.DISTANCE && it != Shapes.Kind.HEIGHT }
            ?: fail("kind must be one of line, angle, polyline, rectangle, circle, area, volume.")
        val raw = array(args, "points", Figure.MAX_POINTS)
        val points = (0 until raw.length()).map { i ->
            val o = raw.opt(i) as? JSONObject ?: fail("points[$i] must be {x, y, z}.")
            fun c(k: String) = (o.opt(k) as? Number)?.toDouble()?.takeIf { it.isFinite() && kotlin.math.abs(it) <= 10_000 } ?: fail("points[$i].$k must be a number of metres.")
            Tape.Point3(c("x"), c("y"), c("z"))
        }
        val need = when (kind) { Shapes.Kind.LINE, Shapes.Kind.CIRCLE -> 2; Shapes.Kind.ANGLE, Shapes.Kind.RECTANGLE -> 3; Shapes.Kind.POLYLINE -> 2; else -> 3 }
        if (points.size < need || (kind in setOf(Shapes.Kind.LINE, Shapes.Kind.CIRCLE) && points.size != 2) ||
            (kind in setOf(Shapes.Kind.ANGLE, Shapes.Kind.RECTANGLE) && points.size != 3))
            fail("${kind.key} takes ${if (kind == Shapes.Kind.POLYLINE || kind == Shapes.Kind.AREA || kind == Shapes.Kind.VOLUME) "at least $need" else "exactly $need"} points.")
        val height = if (kind == Shapes.Kind.VOLUME) number(args, "height_m", max = 1000.0) else if (args.has("height_m")) fail("height_m goes with kind=volume.") else null
        val fig = Figure(kind, points, height, done = true, closed = kind == Shapes.Kind.AREA || kind == Shapes.Kind.VOLUME)
        val m = fig.measures()
        if (kind == Shapes.Kind.AREA && (m.area ?: 0.0) < 1e-9) throw ToolFailure("NOT_A_SHAPE", "The points are in a line: they enclose no area.")
        return measuresJson(fig, m, unit)
    }

    /**
     * What the person typed (names, notes, answers) leaves without its keys, cards or accounts. Measures and what the app
     * works out are not touched: numbers are what these tools are for.
     */
    internal fun written(text: String) = Secrets.mask(text)
    private val TYPED = setOf(Forms.Type.TEXT, Forms.Type.CHOICE, Forms.Type.MULTI)

    private fun captures(args: JSONObject, data: LevelData): JSONObject {
        val limit = if (!args.has("limit")) 20 else (args.opt("limit") as? Int)?.takeIf { it in 1..100 } ?: fail("limit must be an integer from 1 to 100.")
        val all = data.captures().map { it.copy(title = written(it.title)) }
        val folder = if (!args.has("folder_id")) null else ((args.opt("folder_id") as? Number)?.toLong()
            ?: fail("folder_id must be an integer.")).also { id -> if (all.none { it.id == id && it.isFolder && it.deleted == null }) throw ToolFailure("NOT_FOUND", "No folder $id.") }
        val query = if (!args.has("query")) "" else (args.opt("query") as? String)?.takeIf { it.length <= 60 } ?: fail("query must be text up to 60 letters.")
        val live = all.filter { it.deleted == null }
        val q = query.trim().lowercase()
        val shown = (if (q.isEmpty()) live.filter { it.folder == folder } else live.filter { it.title.lowercase().contains(q) || it.measures.any { m -> m.lowercase().contains(q) } })
            .sortedByDescending { it.created }.sortedBy { !it.isFolder }
        return JSONObject().put("total", shown.size).put("in_bin", all.count { it.deleted != null }).put("items", JSONArray(shown.take(limit).map { e ->
            JSONObject().put("id", e.id).put("type", if (e.isFolder) "folder" else "photo").put("title", e.title)
                .put("folder_id", e.folder ?: JSONObject.NULL).put("measures", JSONArray(e.measures))
                .put("created", Instant.ofEpochMilli(e.created).toString())
        }))
    }

    private fun forms(args: JSONObject, data: LevelData): JSONObject {
        val unit = unit(args, data)
        val all = data.forms()
        if (!args.has("form_id")) return JSONObject().put("total", all.size).put("forms", JSONArray(all.map {
            JSONObject().put("id", it.id).put("name", written(it.name)).put("fields", it.fields.size).put("rows", it.rows.size)
        }))
        val id = (args.opt("form_id") as? Number)?.toLong() ?: fail("form_id must be an integer.")
        val form = all.firstOrNull { it.id == id } ?: throw ToolFailure("NOT_FOUND", "No form $id.")
        return JSONObject().put("id", form.id).put("name", written(form.name))
            .put("cover", written(form.cover)).put("conclusion", written(form.conclusion))
            .put("fields", JSONArray(form.fields.map { f ->
                JSONObject().put("id", written(f.id)).put("label", written(f.label)).put("type", f.type.key).apply {
                    if (f.type == Forms.Type.FORMULA) put("formula", f.formula)
                    if (f.type == Forms.Type.CONVERSION) put("converts", f.formula).put("unit", f.unit.key)
                    if (f.locked) put("locked", true)
                    if (f.note.isNotBlank()) put("instructions", written(f.note))
                }
            }))
            .put("rows", JSONArray(form.rows.map { row ->
                JSONObject().apply { form.fields.forEach { f ->
                    val c = Forms.cell(form, row, f, unit)
                    put(written(f.id), JSONObject().put("text", if (f.type in TYPED) written(c.text) else c.text).apply {
                        c.problem?.let { put("problem", it) }; if (c.outOfTolerance) put("out_of_tolerance", true)
                    })
                } }
            }))
    }

    private fun calc(args: JSONObject, data: LevelData): JSONObject {
        val unit = unit(args, data)
        val text = args.opt("expression") as? String ?: fail("expression must be text.")
        val den = if (!args.has("denominator")) 16 else (args.opt("denominator") as? Int)?.takeIf { it in setOf(2, 4, 8, 16, 32, 64) }
            ?: fail("denominator must be 2, 4, 8, 16, 32 or 64.")
        val decimals = if (!args.has("decimals")) null else (args.opt("decimals") as? Int)?.takeIf { it in 0..6 } ?: fail("decimals must be an integer from 0 to 6.")
        val rounding = Calc.Rounding(decimals, if (decimals == null && args.has("denominator")) den else null)
        val q = try { Calc.evaluate(text) } catch (e: Calc.Error) { throw ToolFailure(if (e.code == "TOO_LONG" || e.code == "TOO_DEEP") "BAD_ARGUMENT" else "BAD_EXPRESSION", "${e.code}: ${e.message}") }
        val kind = listOf("number", "length", "area", "volume")[q.dim]
        return JSONObject().put("kind", kind).put("text", Calc.text(q, unit)).put("rounded", Calc.rounded(q, unit, rounding)).apply {
            when (q.dim) {
                0 -> put("value", q.value).put("fraction", Units.inchFraction(q.value, den))
                1 -> put("metres", q.value).put("value", unit.of(q.value)).put("unit", unit.key).put("feet_inches", Units.feetInches(q.value, den))
                2 -> put("square_metres", q.value).put("value", unit.area(q.value)).put("unit", unit.key + "2")
                else -> put("cubic_metres", q.value).put("value", unit.volume(q.value)).put("unit", unit.key + "3")
            }
        }
    }

    private fun convert(args: JSONObject): JSONObject {
        val cat = Convert.Category.from(args.opt("category") as? String) ?: fail("category must be one of ${Convert.Category.entries.joinToString { it.key }}.")
        val value = (args.opt("value") as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: fail("value must be a number.")
        val from = args.opt("from") as? String ?: fail("from must be a unit key.")
        val to = args.opt("to") as? String ?: fail("to must be a unit key.")
        if (cat.unit(from) == null || cat.unit(to) == null) fail("Units of ${cat.key}: ${cat.units.joinToString { it.key }}.")
        val out = Convert.convert(cat, value, from, to) ?: throw ToolFailure("NOT_A_NUMBER", "That value has no meaning in $to (a slope of 90° or more).")
        return JSONObject().put("value", out).put("text", "${Calc.plain(value)} $from = ${Calc.plain(out)} $to")
    }

    private fun quantity(o: JSONObject, i: Int): Int = if (!o.has("quantity")) 1 else (o.opt("quantity") as? Int)?.takeIf { it in 1..Cuts.MAX_PIECES }
        ?: fail("[$i].quantity must be an integer from 1 to ${Cuts.MAX_PIECES}.")
    private fun label(o: JSONObject, i: Int, default: String): String = if (!o.has("label")) default else (o.opt("label") as? String)?.take(40) ?: fail("[$i].label must be text.")

    private fun boards(args: JSONObject): JSONObject {
        val stockRaw = array(args, "stock_mm", 20)
        val stock = (0 until stockRaw.length()).map { (stockRaw.opt(it) as? Number)?.toDouble()?.takeIf { v -> v.isFinite() && v > 0 && v <= 100_000 } ?: fail("stock_mm[$it] must be a length in mm.") }
        val kerf = if (!args.has("kerf_mm")) 3.0 else number(args, "kerf_mm", max = 50.0, strictMin = false)
        val raw = array(args, "pieces", Cuts.MAX_PIECES)
        val pieces = (0 until raw.length()).flatMap { i ->
            val o = raw.opt(i) as? JSONObject ?: fail("pieces[$i] must be {length_mm, quantity?, label?}.")
            o.keys().forEach { if (it !in setOf("length_mm", "quantity", "label")) fail("pieces[$i]: unknown «$it».") }
            val len = number(o, "length_mm", max = 100_000.0); val lab = label(o, i, "P${i + 1}")
            List(quantity(o, i)) { Cuts.Piece(lab, len) }
        }
        if (pieces.size > Cuts.MAX_PIECES) fail("At most ${Cuts.MAX_PIECES} pieces in all.")
        val plan = Cuts.boards(stock, pieces, kerf)
        return JSONObject().put("boards", JSONArray(plan.boards.map { b ->
            JSONObject().put("stock_mm", b.stock).put("pieces", JSONArray(b.pieces.map { JSONObject().put("label", it.label).put("length_mm", it.length) }))
                .put("leftover_mm", Format.round1(b.leftover))
        })).put("board_count", plan.boards.size).put("waste_percent", Format.round1(plan.waste * 100))
            .put("unplaced", JSONArray(plan.unplaced.map { JSONObject().put("label", it.label).put("length_mm", it.length) }))
            .put("csv", Cuts.csv(plan))
    }

    private fun sheets(args: JSONObject): JSONObject {
        val w = number(args, "sheet_width_mm", max = 100_000.0); val h = number(args, "sheet_height_mm", max = 100_000.0)
        val kerf = if (!args.has("kerf_mm")) 3.0 else number(args, "kerf_mm", max = 50.0, strictMin = false)
        val rotate = if (!args.has("rotate")) true else args.opt("rotate") as? Boolean ?: fail("rotate must be true or false.")
        val way = if (!args.has("direction")) Cuts.Way.SAVE else Cuts.Way.of(args.opt("direction") as? String) ?: fail("direction must be auto, horizontal or vertical.")
        val raw = array(args, "parts", Cuts.MAX_PIECES)
        val parts = (0 until raw.length()).flatMap { i ->
            val o = raw.opt(i) as? JSONObject ?: fail("parts[$i] must be {width_mm, height_mm, quantity?, label?}.")
            o.keys().forEach { if (it !in setOf("width_mm", "height_mm", "quantity", "label")) fail("parts[$i]: unknown «$it».") }
            val pw = number(o, "width_mm", max = 100_000.0); val ph = number(o, "height_mm", max = 100_000.0); val lab = label(o, i, "P${i + 1}")
            List(quantity(o, i)) { Cuts.Part(lab, pw, ph) }
        }
        if (parts.size > Cuts.MAX_PIECES) fail("At most ${Cuts.MAX_PIECES} parts in all.")
        val plan = Cuts.sheets(w, h, parts, kerf, rotate, way)
        return JSONObject().put("sheet_count", plan.sheets.size).put("waste_percent", Format.round1(plan.waste * 100))
            .put("sheets", JSONArray(plan.sheets.map { s -> JSONArray(s.placed.map {
                JSONObject().put("label", it.part.label).put("x_mm", Format.round1(it.x)).put("y_mm", Format.round1(it.y))
                    .put("width_mm", it.width).put("height_mm", it.height).put("rotated", it.rotated)
            }) }))
            .put("unplaced", JSONArray(plan.unplaced.map { JSONObject().put("label", it.label).put("width_mm", it.width).put("height_mm", it.height) }))
            .put("csv", Cuts.csv(plan))
    }

    private fun miter(args: JSONObject): JSONObject {
        if (args.has("corner_degrees") == args.has("sides")) fail("Give exactly one of corner_degrees or sides.")
        val corner = if (args.has("sides")) (args.opt("sides") as? Int)?.let(Miter::polygonCorner) ?: fail("sides must be an integer from 3 to 360.")
            else number(args, "corner_degrees", max = 359.0)
        val cut = Miter.cut(corner) ?: fail("corner_degrees must be between 1 and 359.")
        return JSONObject().put("corner_degrees", Format.round2(corner)).put("edge_angle_degrees", Format.round2(cut.edgeAngle))
            .put("saw_miter_degrees", Format.round2(cut.sawMiter)).apply {
                if (args.has("spring_degrees")) {
                    val spring = number(args, "spring_degrees", max = 89.0)
                    val c = Miter.compound(corner, spring) ?: fail("Crown moulding needs a corner below 180° and a spring angle from 1 to 89.")
                    put("compound", JSONObject().put("miter_degrees", Format.round2(c.miter)).put("bevel_degrees", Format.round2(c.bevel)))
                }
            }.put("text", "Esquina ${Format.angle(corner)}: cada tabla a ${Format.angle(cut.edgeAngle)} del canto; ingleteadora a ${Format.angle(cut.sawMiter)}")
    }

    private fun annotation(args: JSONObject, data: LevelData): JSONObject {
        unit(args, data)
        val sheet = data.annotations() ?: throw ToolFailure("NO_READING", "No photo or PDF is open: open Herramientas › Anotar foto o PDF on the phone.")
        return JSONObject().put("width_px", sheet.width).put("height_px", sheet.height).put("page", sheet.page + 1).put("pages", sheet.pages)
            .put("scaled", sheet.scaled).put("notes", JSONArray(sheet.notes.map { n ->
                JSONObject().put("kind", n.kind).put("text", if (n.kind == "text") written(n.text) else n.text)
                    .put("points", JSONArray(n.points.map { JSONObject().put("x", Format.round1(it.x)).put("y", Format.round1(it.y)) }))
            }))
    }

    private fun savedPlans(args: JSONObject, data: LevelData): JSONObject {
        val kind = if (!args.has("kind")) null else SavedPlans.Kind.from(args.opt("kind") as? String) ?: fail("kind must be boards, sheets or miter.")
        val all = data.plans().filter { kind == null || it.kind == kind }
        if (!args.has("plan_id")) return JSONObject().put("total", all.size).put("plans", JSONArray(all.map {
            JSONObject().put("id", it.id).put("name", written(it.name)).put("kind", it.kind.key).put("updated", Instant.ofEpochMilli(it.updated).toString())
        }))
        val id = (args.opt("plan_id") as? Number)?.toLong() ?: fail("plan_id must be an integer.")
        val e = all.firstOrNull { it.id == id }?.let { it.copy(name = written(it.name), inputs = it.inputs.copy(rows = it.inputs.rows.map { r -> r.copy(label = written(r.label)) })) }
            ?: throw ToolFailure("NOT_FOUND", "No kept plan $id.")
        val out = JSONObject().put("id", e.id).put("name", e.name).put("kind", e.kind.key)
        when (e.kind) {
            SavedPlans.Kind.BOARDS -> SavedPlans.boards(e.inputs)?.let { p -> out.put("board_count", p.boards.size).put("waste_percent", Format.round1(p.waste * 100))
                .put("unplaced", p.unplaced.size).put("csv", Cuts.csv(p)) } ?: out.put("problem", "Nothing to cut: no stock or no pieces.")
            SavedPlans.Kind.SHEETS -> SavedPlans.sheets(e.inputs)?.let { p -> out.put("sheet_count", p.sheets.size).put("waste_percent", Format.round1(p.waste * 100))
                .put("unplaced", p.unplaced.size).put("csv", Cuts.csv(p)) } ?: out.put("problem", "Nothing to cut: no sheet size or no parts.")
            SavedPlans.Kind.MITER -> SavedPlans.miter(e.inputs)?.let { c -> out.put("corner_degrees", Format.round2(c.corner))
                .put("saw_miter_degrees", Format.round2(c.sawMiter)).put("edge_angle_degrees", Format.round2(c.edgeAngle))
                SavedPlans.crown(e.inputs)?.let { k -> out.put("compound", JSONObject().put("miter_degrees", Format.round2(k.miter)).put("bevel_degrees", Format.round2(k.bevel))) }
            } ?: out.put("problem", "The corner angle is not valid.")
        }
        return out
    }

    private fun px(o: Any?, where: String): PhotoScale.Px {
        val j = o as? JSONObject ?: fail("$where must be {x, y}.")
        fun c(k: String) = (j.opt(k) as? Number)?.toDouble()?.takeIf { it.isFinite() && kotlin.math.abs(it) <= 100_000 } ?: fail("$where.$k must be a number of pixels.")
        return PhotoScale.Px(c("x"), c("y"))
    }

    private fun photo(args: JSONObject, data: LevelData): JSONObject {
        val unit = unit(args, data)
        if (args.has("scale") == args.has("perspective")) fail("Give exactly one of scale or perspective.")
        val mapping: PhotoScale.Mapping = if (args.has("scale")) {
            val s = args.opt("scale") as? JSONObject ?: fail("scale must be {a, b, metres}.")
            PhotoScale.Scale.of(px(s.opt("a"), "scale.a"), px(s.opt("b"), "scale.b"), number(s, "metres", max = 10_000.0))
                ?: throw ToolFailure("NOT_A_SHAPE", "The two scale points are the same.")
        } else {
            val p = args.opt("perspective") as? JSONObject ?: fail("perspective must be {corners, width_m, height_m}.")
            val c = p.opt("corners") as? JSONArray ?: fail("perspective.corners must be 4 points.")
            if (c.length() != 4) fail("perspective.corners must be 4 points.")
            PhotoScale.Perspective.of((0 until 4).map { px(c.opt(it), "perspective.corners[$it]") }, number(p, "width_m", max = 10_000.0), number(p, "height_m", max = 10_000.0))
                ?: throw ToolFailure("NOT_A_SHAPE", "Those four corners cannot be a rectangle (three are in a line).")
        }
        val raw = array(args, "points", 50)
        val pts = (0 until raw.length()).map { px(raw.opt(it), "points[$it]") }
        return when (val m = args.opt("measure") ?: "path") {
            "path" -> {
                if (pts.size < 2) fail("A path needs at least 2 points.")
                val segs = pts.zipWithNext { a, b -> PhotoScale.length(mapping, a, b) ?: throw ToolFailure("NOT_A_SHAPE", "A point lies outside the plane.") }
                JSONObject().put("length_m", Format.round2(segs.sum())).put("segments_m", JSONArray(segs.map(Format::round2))).put("text", Units.length(segs.sum(), unit))
            }
            "angle" -> {
                if (pts.size != 3) fail("An angle takes exactly 3 points (vertex in the middle).")
                val a = PhotoScale.angle(mapping, pts[0], pts[1], pts[2]) ?: throw ToolFailure("NOT_A_SHAPE", "An arm of the angle has no length.")
                JSONObject().put("angle_degrees", Format.round2(a)).put("text", Format.angle(a))
            }
            "area" -> {
                val shape = PhotoScale.area(mapping, pts).shape ?: throw ToolFailure("NOT_A_SHAPE", "The points do not enclose an area (at least 3, in order, sides not crossing).")
                JSONObject().put("area_m2", Format.round2(shape.area)).put("perimeter_m", Format.round2(shape.perimeter))
                    .put("text", "${Units.area(shape.area, unit)}, perímetro ${Units.length(shape.perimeter, unit)}")
            }
            else -> fail("measure must be path, angle or area, not «$m».")
        }
    }
}
