package com.zirakusa.nivel.mcp

import com.zirakusa.nivel.data.Lab
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.ShakeEvent
import com.zirakusa.nivel.mcp.LevelTools.Tool
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import kotlin.math.round

/**
 * «Laboratorio» (1.3.0): what the seismograph kept and is doing, and calculations. No tool opens the microphone, the
 * camera or the watch: that is only the person's, on the phone.
 */
internal object LabTools {
    private fun obj(vararg props: Pair<String, JSONObject>) = JSONObject()
        .put("type", "object").put("properties", JSONObject().apply { props.forEach { (k, v) -> put(k, v) } }).put("required", JSONArray()).put("additionalProperties", false)
    private fun of(type: String, d: String) = JSONObject().put("type", type).put("description", d)
    private fun choice(d: String, values: List<String>) = of("string", d).put("enum", JSONArray(values))
    private fun fail(message: String): Nothing = throw ToolFailure("BAD_ARGUMENT", message)

    private const val MAX_RPM = 60_000.0
    private val ZONES = mapOf('A' to "like new", 'B' to "fine to run without limit", 'C' to "not for long: plan the repair", 'D' to "enough to do damage")
    private val CALCS = listOf("pendulum", "fall", "sound", "echo")

    val tools = listOf(
        Tool("level_lab_status", "Laboratorio: whether the seismograph is watching now, how many shakes it kept in total and since it started, and the last sonar, motor and video " +
            "measurements saved. Nothing is started from here: the person opens each tool on the phone.", false, obj()),
        Tool("level_lab_events", "Laboratorio › Sismógrafo: the shakes the phone kept, newest first: date, seconds, peak in mg (thousandths of gravity) and in mm/s, dominant frequency. " +
            "With event, only that one. A phone measures a strong tremor or a machine, not a faraway earthquake. Read only.", false,
            obj("limit" to of("integer", "How many, 1–100 (default 20)."), "event" to of("string", "One event's name, from the list."))),
        Tool("level_machine_check", "Judges a motor's vibration: the zone A–D for its speed in mm/s RMS and its size (ISO 10816-1 limits), and with rpm the frequencies where unbalance (1×), " +
            "misalignment (2×) and looseness (0.5×, 3× and up) show. A guide, not a diagnosis. Pure calculation.", false,
            obj("velocity_mm_s" to of("number", "RMS vibration speed, 0–1000. Left out: the last motor saved on the phone."), "rpm" to of("number", "Turns a minute, up to ${MAX_RPM.toInt()}."),
                "size" to choice("small: up to 15 kW (default); medium: 15–75 kW; large: bigger, on a rigid base.", Lab.Power.entries.map { it.key }))),
        Tool("level_physics", "Small physics: pendulum (gravity from length_m and period_s, or the period of a length), fall (time and speed after height_m, without air), " +
            "sound (its speed at celsius; with seconds, how far a thunder or a blow is), echo (distance to a wall from the echo's seconds). Pure calculation.", false,
            obj("calculation" to choice("Which one (needed).", CALCS), "length_m" to of("number", "Pendulum: from the pivot to the weight's centre."), "period_s" to of("number", "Pendulum: seconds there and back."),
                "height_m" to of("number", "Fall."), "seconds" to of("number", "Sound or echo."), "celsius" to of("number", "Air, ${Lab.MIN_CELSIUS.toInt()} to ${Lab.MAX_CELSIUS.toInt()}; default 20."))),
    )

    fun call(name: String, a: JSONObject, data: LevelData): JSONObject = when (name) {
        "level_lab_status" -> status(data)
        "level_lab_events" -> events(a, data)
        "level_machine_check" -> machine(a, data)
        else -> physics(a)
    }

    private fun r(v: Double, places: Int = 3): Double { val k = Math.pow(10.0, places.toDouble()); return round(v * k) / k }
    /** Above 0 and up to [max]; null when it was not given. */
    private fun number(a: JSONObject, key: String, max: Double): Double? = if (!a.has(key)) null else
        (a.opt(key) as? Number)?.toDouble()?.takeIf { it.isFinite() && it > 0 && it <= max } ?: fail("$key must be a number above 0 and up to ${if (max % 1 == 0.0) max.toLong().toString() else max.toString()}.")
    private fun needed(a: JSONObject, key: String, max: Double): Double = number(a, key, max) ?: fail("$key is needed.")

    private fun status(data: LevelData): JSONObject {
        val saved = data.measurements()
        fun last(mode: Mode, x: String, y: String) = saved.firstOrNull { it.mode == mode }?.let { JSONObject().put(x, it.x).put(y, it.y).put("at", Instant.ofEpochMilli(it.at).toString()) } ?: JSONObject.NULL
        val watch = data.shakeWatch()
        return JSONObject().put("seismograph_watching", watch != null).apply { if (watch != null) put("kept_since_start", watch) }.put("events_kept", data.shakes().count)
            .put("last_sonar", last(Mode.SONAR, "distance_m", "spread_m")).put("last_motor", last(Mode.MOTOR, "velocity_mm_s", "rpm")).put("last_motion", last(Mode.MOTION, "acceleration_m_s2", "error_m_s2"))
    }

    private fun event(e: ShakeEvent) = JSONObject().put("event", e.name).put("at", Instant.ofEpochMilli(e.at).toString()).put("seconds", r(e.seconds, 1)).put("peak_mg", r(e.peakMg, 2))
        .put("peak_velocity_mm_s", r(e.velocity)).put("dominant_hz", r(e.hz, 2)).put("watching_for", e.profile)

    private fun events(a: JSONObject, data: LevelData): JSONObject {
        val store = data.shakes()
        if (a.has("event")) {
            val name = a.opt("event") as? String ?: fail("event must be a name from the list.")
            return event(store.file(name)?.let { com.zirakusa.nivel.data.ShakeEvents.read(it) } ?: throw ToolFailure("NOT_FOUND", "There is no event with that name: call level_lab_events without event."))
        }
        val limit = if (!a.has("limit")) 20 else (a.opt("limit") as? Int)?.takeIf { it in 1..100 } ?: fail("limit must be an integer from 1 to 100.")
        return JSONObject().put("total", store.count).put("events", JSONArray(store.list(limit).map(::event)))
    }

    private fun machine(a: JSONObject, data: LevelData): JSONObject {
        val size = if (!a.has("size")) Lab.Power.SMALL else Lab.Power.from(a.opt("size") as? String) ?: fail("size must be small, medium or large.")
        // The last motor saved gives both numbers; a speed typed here has only the rpm typed with it.
        val kept = if (a.has("velocity_mm_s")) null else data.measurements().firstOrNull { it.mode == Mode.MOTOR } ?: throw ToolFailure("NOTHING_SAVED", "Give velocity_mm_s, or save a motor in Laboratorio › Revisar un motor.")
        val speed = kept?.x ?: needed(a, "velocity_mm_s", 1000.0)
        val rpm = number(a, "rpm", MAX_RPM) ?: kept?.y?.takeIf { it > 0 }
        val zone = size.zone(speed)
        return JSONObject().put("velocity_mm_s", speed).put("size", size.key).put("zone", zone.toString()).put("meaning", ZONES.getValue(zone))
            .put("limits_mm_s", JSONObject().put("a_b", size.limits[0]).put("b_c", size.limits[1]).put("c_d", size.limits[2])).put("from_phone", kept != null)
            .apply { if (rpm != null) put("rpm", rpm).put("look_at_hz", JSONObject().put("looseness_half", r(rpm / 120, 2)).put("unbalance_1x", r(rpm / 60, 2)).put("misalignment_2x", r(rpm / 30, 2)).put("looseness_3x", r(rpm / 20, 2))) }
    }

    private fun physics(a: JSONObject): JSONObject {
        val which = a.opt("calculation") as? String
        val out = JSONObject().put("calculation", which)
        fun sound(): Double {
            val c = if (!a.has("celsius")) 20.0 else (a.opt("celsius") as? Number)?.toDouble()?.takeIf { it in Lab.MIN_CELSIUS..Lab.MAX_CELSIUS } ?: fail("celsius must be from ${Lab.MIN_CELSIUS.toInt()} to ${Lab.MAX_CELSIUS.toInt()}.")
            out.put("celsius", c); return Lab.soundSpeed(c).also { out.put("sound_m_s", r(it, 1)) }
        }
        when (which) {
            "pendulum" -> { val l = needed(a, "length_m", 1000.0); val t = number(a, "period_s", 1000.0)
                out.put("length_m", l); if (t != null) out.put("period_s", t).put("gravity_m_s2", r(Lab.pendulumGravity(l, t))) else out.put("period_s", r(Lab.pendulumPeriod(l))) }
            "fall" -> Lab.fall(needed(a, "height_m", 10_000.0)).let { (t, v) -> out.put("seconds", r(t)).put("speed_m_s", r(v)).put("speed_km_h", r(v * 3.6, 1)) }
            "sound" -> sound().let { v -> number(a, "seconds", 3600.0)?.let { out.put("distance_m", r(v * it, 1)) } }
            "echo" -> needed(a, "seconds", 60.0).let { t -> out.put("distance_m", r(sound() * t / 2)) }
            else -> fail("calculation must be one of ${CALCS.joinToString()}.")
        }
        return out
    }
}
