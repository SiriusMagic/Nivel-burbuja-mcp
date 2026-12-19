package com.zirakusa.nivel.mcp

import com.zirakusa.nivel.data.Area
import com.zirakusa.nivel.data.Plan
import com.zirakusa.nivel.data.Distance
import com.zirakusa.nivel.data.Format
import com.zirakusa.nivel.data.Measurement
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.Reading
import com.zirakusa.nivel.data.SlopeUnit
import com.zirakusa.nivel.data.Tilt
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/** What the tools read; the app gives the live sensor and its settings, tests a fake. Nothing here changes anything. */
interface LevelData {
    /** The latest smoothed reading, before calibration; null when the phone has not measured. */
    fun reading(): Reading?
    fun calibration(): Tilt
    fun unit(): SlopeUnit
    fun measurements(): List<Measurement>
    /** Cámara › Metro: how high the phone is held, in metres. */
    fun phoneHeight(): Double = Distance.DEFAULT_HEIGHT
    /** Cámara › Metro › Techo: how high the ceiling is, in metres. */
    fun ceilingHeight(): Double = Distance.DEFAULT_CEILING
    /** Metro AR: what it sees now, or null when its page is closed. */
    fun arTape(): com.zirakusa.nivel.data.Tape.Live? = null
    fun now(): Long = System.currentTimeMillis()
}

/** An expected failure the AI can read (structuredContent.error.code), never a crash. */
class ToolFailure(val code: String, message: String) : Exception(message)

/**
 * Nivel's MCP tools, all read-only: the live tilt, the calibration and the saved measurements. Arguments are checked
 * one by one; nothing is ever run as code.
 */
object LevelTools {
    class Tool(val name: String, val description: String, val write: Boolean, val schema: JSONObject)

    /** A reading older than this is not live any more (Nivel was closed): the tool answers NO_READING. */
    const val FRESH_MS = 5_000L

    private fun schema(vararg props: Pair<String, JSONObject>) = JSONObject()
        .put("type", "object").put("properties", JSONObject().apply { props.forEach { (k, v) -> put(k, v) } })
        .put("required", JSONArray()).put("additionalProperties", false)

    val tools = listOf(
        Tool("level_reading", "The phone's live tilt: x (left-right) and y (top-bottom) in degrees after calibration, the slope " +
            "in a unit, and is_level (both within ±${Tilt.TOLERANCE}°). Nivel must be open on the phone.", false,
            schema("unit" to JSONObject().put("type", "string").put("enum", JSONArray(SlopeUnit.entries.map { it.key }))
                .put("description", "Slope unit; default the one chosen in Nivel › Ajustes."))),
        Tool("level_calibration", "The zero the user set with «Calibrar»: offsets in degrees (0 and calibrated=false when never set).", false, schema()),
        Tool("level_measurements", "Measurements the user saved (newest first): mode level/plumb/incline with x and y in degrees, " +
            "distance (Cámara › Metro) with distance_m and height_m (0 = not measured), or area (Área por puntos) with area_m2 and perimeter_m; date.", false,
            schema("limit" to JSONObject().put("type", "integer").put("description", "How many, 1–100 (default 20)."))),
        Tool("level_distance", "Laser-free tape measure (Nivel › Cámara › Metro): the distance along the floor to the point under " +
            "the camera's cross, from the camera's tilt and the height the phone is held at, with its ± (sensor error " +
            "±${Distance.SENSOR_ERROR}°). The person must be aiming at the foot of the object with Nivel open.", false,
            schema("height_m" to JSONObject().put("type", "number")
                .put("description", "Phone height in metres, ${Distance.MIN_HEIGHT}–${Distance.MAX_HEIGHT}; default the one set in Metro."),
                "surface" to JSONObject().put("type", "string").put("enum", JSONArray(listOf("floor", "ceiling")))
                    .put("description", "floor (default): aim at the foot of the object. ceiling: aim up at a point of the ceiling; " +
                        "the answer is the distance along the floor to under it."),
                "ceiling_height_m" to JSONObject().put("type", "number")
                    .put("description", "With surface=ceiling: ceiling height in metres, ${Distance.MIN_CEILING}–${Distance.MAX_CEILING}; default the one set in Metro."))),
        Tool("level_area", "Área por puntos: the area in m², perimeter and each side of a shape. Give ONE of: points (corners in order, " +
            "[{x, y}] in metres, 3–${Area.MAX_POINTS}), a, b and c (a triangle by its sides, Heron), or width and length (a rectangle). " +
            "Pure calculation: nothing is read from or saved on the phone.", false,
            schema("points" to JSONObject().put("type", "array").put("description", "Corners in order, each {\"x\": m, \"y\": m}.")
                .put("items", JSONObject().put("type", "object").put("properties", JSONObject()
                    .put("x", JSONObject().put("type", "number")).put("y", JSONObject().put("type", "number")))),
                "a" to side("Triangle side a, metres."), "b" to side("Triangle side b, metres."), "c" to side("Triangle side c, metres."),
                "width" to side("Rectangle width, metres."), "length" to side("Rectangle length, metres."))),
        Tool("level_plan", "Plano: a room plan of a shape, as an SVG page (A4, white): a 1 m grid, the shape, each side's length, the " +
            "corners A, B, C…, a scale bar and the totals. The same shape arguments as level_area (ONE of points, a+b+c, or width+length); " +
            "with ceiling_height_m it also gives the walls' m² (perimeter × height) and the volume. Pure calculation: nothing is read or saved.", false,
            schema("points" to JSONObject().put("type", "array").put("description", "Corners in order, each {\"x\": m, \"y\": m}.")
                .put("items", JSONObject().put("type", "object").put("properties", JSONObject()
                    .put("x", JSONObject().put("type", "number")).put("y", JSONObject().put("type", "number")))),
                "a" to side("Triangle side a, metres."), "b" to side("Triangle side b, metres."), "c" to side("Triangle side c, metres."),
                "width" to side("Rectangle width, metres."), "length" to side("Rectangle length, metres."),
                "ceiling_height_m" to side("Ceiling height, metres (optional): adds walls_m2 and volume_m3."),
                "title" to JSONObject().put("type", "string").put("description", "Title on top of the plan (optional, up to 60 letters)."))),
        Tool("level_ar_tape", "Metro AR (beta, Google's ARCore): the distance from the phone to whatever the cross touches (a wall, the " +
            "ceiling, a roof, the floor) and, when the person marked a point, the tape from it: straight, level and upright metres and the " +
            "slope in degrees (a roof's pitch). Needs Nivel › Cámara › Metro › Metro AR open on the phone; read only.", false, schema()),
    )

    private fun side(description: String) = JSONObject().put("type", "number").put("description", description)

    fun available(@Suppress("UNUSED_PARAMETER") access: Access) = tools

    fun call(name: String, args: JSONObject, @Suppress("UNUSED_PARAMETER") access: Access, data: LevelData): JSONObject {
        val tool = tools.firstOrNull { it.name == name } ?: throw ToolFailure("UNKNOWN_TOOL", "No tool called «$name».")
        val allowed = tool.schema.getJSONObject("properties").keys().asSequence().toSet()
        args.keys().forEach { if (it !in allowed) throw ToolFailure("BAD_ARGUMENT", "Unknown argument «$it».") }
        return when (name) {
            "level_reading" -> reading(args, data)
            "level_distance" -> distance(args, data)
            "level_area" -> area(args)
            "level_plan" -> plan(args)
            "level_ar_tape" -> arTape(data)
            "level_calibration" -> data.calibration().let { c ->
                JSONObject().put("calibrated", c != Tilt.ZERO).put("offset_x_degrees", Format.round1(c.x)).put("offset_y_degrees", Format.round1(c.y))
            }
            else -> measurements(args, data)
        }
    }

    private fun reading(args: JSONObject, data: LevelData): JSONObject {
        val unit = if (!args.has("unit")) data.unit() else (args.opt("unit") as? String)?.let(SlopeUnit::from)
            ?: throw ToolFailure("BAD_ARGUMENT", "unit must be one of ${SlopeUnit.entries.joinToString { it.key }}.")
        val reading = data.reading()?.takeIf { data.now() - it.at <= FRESH_MS }
            ?: throw ToolFailure("NO_READING", "No live reading: open Nivel on the phone (it needs an accelerometer).")
        val calibration = data.calibration()
        val tilt = reading.raw - calibration
        return JSONObject().put("x_degrees", Format.round1(tilt.x)).put("y_degrees", Format.round1(tilt.y))
            .put("slope", JSONObject().put("unit", unit.key).put("x", Format.round1(unit.of(tilt.x))).put("y", Format.round1(unit.of(tilt.y)))
                .put("text", "X: ${Format.slope(tilt.x, unit)}  Y: ${Format.slope(tilt.y, unit)}"))
            .put("is_level", tilt.isLevel()).put("tolerance_degrees", Tilt.TOLERANCE).put("calibrated", calibration != Tilt.ZERO)
            .put("age_ms", data.now() - reading.at)
    }

    private fun distance(args: JSONObject, data: LevelData): JSONObject {
        val height = if (!args.has("height_m")) data.phoneHeight() else (args.opt("height_m") as? Number)?.toDouble()
            ?.takeIf { it.isFinite() && it in Distance.MIN_HEIGHT..Distance.MAX_HEIGHT }
            ?: throw ToolFailure("BAD_ARGUMENT", "height_m must be a number from ${Distance.MIN_HEIGHT} to ${Distance.MAX_HEIGHT}.")
        val reading = data.reading()?.takeIf { data.now() - it.at <= FRESH_MS }
            ?: throw ToolFailure("NO_READING", "No live reading: open Nivel › Cámara › Metro on the phone.")
        val ceiling = when (val surface = args.opt("surface")) {
            null, "floor" -> null
            "ceiling" -> if (!args.has("ceiling_height_m")) data.ceilingHeight() else (args.opt("ceiling_height_m") as? Number)?.toDouble()
                ?.takeIf { it.isFinite() && it in Distance.MIN_CEILING..Distance.MAX_CEILING }
                ?: throw ToolFailure("BAD_ARGUMENT", "ceiling_height_m must be a number from ${Distance.MIN_CEILING} to ${Distance.MAX_CEILING}.")
            else -> throw ToolFailure("BAD_ARGUMENT", "surface must be floor or ceiling, not «$surface».")
        }
        if (ceiling == null && args.has("ceiling_height_m")) throw ToolFailure("BAD_ARGUMENT", "ceiling_height_m goes with surface=ceiling.")
        val metres = (if (ceiling != null) Distance.toCeilingPoint(ceiling, height, reading.pitch) else Distance.toBase(height, reading.pitch))
            ?: throw ToolFailure("NO_TARGET", if (ceiling != null) "Aim the cross up at a point of the ceiling (above the horizon), lower than the ceiling height given." else
                "The camera points at or above the horizon (or farther than ${Distance.MAX_METRES.toInt()} m): aim the cross at the floor, at the foot of the object.")
        val spread = if (ceiling != null) Distance.ceilingUncertainty(ceiling, height, reading.pitch) else Distance.uncertainty(height, reading.pitch)
        return JSONObject().put("distance_m", Format.round2(metres)).put("text", Format.metres(metres))
            .put("uncertainty_m", spread?.let(Format::round2) ?: JSONObject.NULL).put("phone_height_m", Format.round2(height))
            .put("pitch_degrees", Format.round1(reading.pitch)).put("age_ms", data.now() - reading.at)
            .put("surface", if (ceiling != null) "ceiling" else "floor").apply { ceiling?.let { put("ceiling_height_m", Format.round2(it)) } }
    }

    private fun area(args: JSONObject): JSONObject {
        val (_, shape) = shapeOf(args)
        return JSONObject().put("area_m2", Format.round2(shape.area)).put("perimeter_m", Format.round2(shape.perimeter))
            .put("sides_m", JSONArray(shape.sides.map(Format::round2))).put("angles_degrees", JSONArray(shape.angles.map(Format::round1)))
            .put("text", "${Format.squareMetres(shape.area)}, perímetro ${Format.metres(shape.perimeter)}")
    }

    private fun arTape(data: LevelData): JSONObject {
        val live = data.arTape()?.takeIf { data.now() - it.at <= FRESH_MS }
            ?: throw ToolFailure("NO_READING", "Metro AR is not measuring: open Nivel › Cámara › Metro › Metro AR and aim the cross at a surface.")
        return JSONObject().put("distance_m", Format.round2(live.distance)).put("text", Format.metres(live.distance))
            .put("depth", live.depth).put("age_ms", data.now() - live.at)
            .put("tape", live.span?.let {
                JSONObject().put("straight_m", Format.round2(it.straight)).put("level_m", Format.round2(it.level))
                    .put("upright_m", Format.round2(it.upright)).put("slope_degrees", Format.round1(it.slopeDegrees))
            } ?: JSONObject.NULL)
    }

    private fun plan(args: JSONObject): JSONObject {
        val (corners, shape) = shapeOf(args)
        val height = if (!args.has("ceiling_height_m")) null else (args.opt("ceiling_height_m") as? Number)?.toDouble()
            ?.takeIf { it.isFinite() && it > 0 && it <= Distance.MAX_CEILING }
            ?: throw ToolFailure("BAD_ARGUMENT", "ceiling_height_m must be a number of metres above 0 and up to ${Distance.MAX_CEILING}.")
        val title = if (!args.has("title")) "Plano" else (args.opt("title") as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 60 }
            ?: throw ToolFailure("BAD_ARGUMENT", "title must be text of 1 to 60 letters.")
        val room = Plan.room(shape, height)
        return JSONObject().put("svg", Plan.svg(Plan.drawing(corners, shape, title, height)))
            .put("area_m2", Format.round2(shape.area)).put("perimeter_m", Format.round2(shape.perimeter))
            .put("corners", JSONArray(corners.mapIndexed { i, p ->
                JSONObject().put("name", Plan.letter(i)).put("x", Format.round2(p.x)).put("y", Format.round2(p.y))
            }))
            .apply { room?.let { put("walls_m2", Format.round2(it.walls)).put("volume_m3", Format.round2(it.volume)).put("ceiling_height_m", Format.round2(height!!)) } }
            .put("text", "Plano de ${Format.squareMetres(shape.area)}, perímetro ${Format.metres(shape.perimeter)}" +
                (room?.let { ", paredes ${Format.squareMetres(it.walls)}, volumen ${Format.cubicMetres(it.volume)}" } ?: ""))
    }

    /** The shape the arguments give (points, triangle or rectangle) and its corners to draw. */
    private fun shapeOf(args: JSONObject): Pair<List<Area.Point>, Area.Shape> {
        fun metres(key: String): Double = (args.opt(key) as? Number)?.toDouble()?.takeIf { it.isFinite() && it > 0 && it <= Area.MAX_METRES }
            ?: throw ToolFailure("BAD_ARGUMENT", "$key must be a number of metres above 0 and up to ${Area.MAX_METRES.toInt()}.")
        val given = listOf(args.has("points"), listOf("a", "b", "c").any(args::has), listOf("width", "length").any(args::has)).count { it }
        if (given != 1) throw ToolFailure("BAD_ARGUMENT", "Give exactly one of: points, or a, b and c, or width and length.")
        var corners: List<Area.Point> = emptyList()
        val result = when {
            args.has("points") -> {
                val array = args.opt("points") as? JSONArray ?: throw ToolFailure("BAD_ARGUMENT", "points must be an array of {x, y}.")
                if (array.length() > Area.MAX_POINTS) throw ToolFailure("BAD_ARGUMENT", "At most ${Area.MAX_POINTS} points.")
                Area.polygon((0 until array.length()).map { i ->
                    val o = array.opt(i) as? JSONObject ?: throw ToolFailure("BAD_ARGUMENT", "points[$i] must be {x, y}.")
                    fun coord(k: String) = (o.opt(k) as? Number)?.toDouble()?.takeIf { it.isFinite() && kotlin.math.abs(it) <= Area.MAX_METRES }
                        ?: throw ToolFailure("BAD_ARGUMENT", "points[$i].$k must be a number of metres.")
                    Area.Point(coord("x"), coord("y"))
                }.also { corners = it })
            }
            args.has("width") || args.has("length") -> metres("width").let { w -> metres("length").let { l ->
                corners = listOf(Area.Point(0.0, 0.0), Area.Point(w, 0.0), Area.Point(w, l), Area.Point(0.0, l)); Area.rectangle(w, l) } }
            else -> listOf(metres("a"), metres("b"), metres("c")).let { (a, b, c) -> corners = Plan.triangleCorners(a, b, c).orEmpty(); Area.triangle(a, b, c) }
        }
        val shape = result.shape ?: throw ToolFailure("NOT_A_SHAPE", when (result.problem) {
            Area.Problem.CROSSING -> "The sides cross: give the corners in order, going round the shape."
            Area.Problem.NOT_A_TRIANGLE -> "Those sides do not close a triangle (each must be shorter than the other two together)."
            Area.Problem.NOT_POSITIVE -> "The points are in a line: they enclose no area."
            else -> "At least 3 different points are needed."
        })
        return corners to shape
    }

    private fun measurements(args: JSONObject, data: LevelData): JSONObject {
        val limit = if (!args.has("limit")) 20 else (args.opt("limit") as? Int)?.takeIf { it in 1..100 }
            ?: throw ToolFailure("BAD_ARGUMENT", "limit must be an integer from 1 to 100.")
        val all = data.measurements()
        return JSONObject().put("total", all.size).put("measurements", JSONArray(all.take(limit).map {
            JSONObject().put("id", it.id).put("mode", it.mode.key).apply {
                when (it.mode) {
                    Mode.DISTANCE -> put("distance_m", it.x).put("height_m", it.y)
                    Mode.AREA -> put("area_m2", it.x).put("perimeter_m", it.y)
                    else -> put("x_degrees", it.x).put("y_degrees", it.y)
                }
            }.put("at", Instant.ofEpochMilli(it.at).toString())
        }))
    }
}
