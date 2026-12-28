package com.zirakusa.nivel.data

import org.json.JSONObject
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** «Laboratorio»: plain maths for the tools and the tests. The engines that listen, look and shake are in laboratorio.aar. */
object Lab {
    const val G = 9.80665
    const val MIN_CELSIUS = -40.0
    const val MAX_CELSIUS = 60.0
    /** 1 mg (a thousandth of gravity) in m/s². */
    const val MG = G / 1000

    /** Speed of sound in dry air, m/s: the same formula the sonar uses. */
    fun soundSpeed(celsius: Double) = 331.3 * sqrt(1 + celsius / 273.15)

    /** Seconds and speed after falling [metres] from rest, without air. */
    fun fall(metres: Double): Pair<Double, Double> = sqrt(2 * metres / G) to sqrt(2 * G * metres)

    /** Gravity from a pendulum's [length] (m) and [period] (s), for small swings. */
    fun pendulumGravity(length: Double, period: Double) = 4 * PI * PI * length / (period * period)
    fun pendulumPeriod(length: Double) = 2 * PI * sqrt(length / G)

    /** How big the motor is: its limits between zones A/B, B/C and C/D, in mm/s RMS (ISO 10816-1, as the engine). */
    enum class Power(val key: String, val limits: List<Double>) {
        SMALL("small", listOf(0.71, 1.8, 4.5)), MEDIUM("medium", listOf(1.12, 2.8, 7.1)), LARGE("large", listOf(1.8, 4.5, 11.2));
        fun zone(mms: Double): Char = "ABCD"[limits.count { mms > it }]
        companion object { fun from(key: String?) = entries.firstOrNull { it.key == key } }
    }

    /** A number typed with comma or point, above zero; null otherwise. */
    fun positive(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }

    /** The two ends of the reference are [pixels] apart and measure [metres]: metres per pixel. Null when they touch. */
    fun scale(metres: Double, dx: Double, dy: Double): Double? = hypot(dx, dy).takeIf { it >= 8 }?.let { metres / it }
}

/** What the vibration engine says while it watches (its JSON). */
data class ShakeStatus(val state: String, val hz: Double, val backgroundMg: Double, val ratio: Double, val columnsPerSecond: Double) {
    companion object {
        fun of(json: String?): ShakeStatus? = json?.let { runCatching { JSONObject(it) }.getOrNull() }?.run {
            ShakeStatus(optString("state"), optDouble("input_hz", 0.0), optDouble("background", 0.0) / Lab.MG, optDouble("ratio", 0.0), optDouble("chart_cols_per_s", 0.0))
        }
    }
}

/** A saved vibration, from the header of its .sts file. */
data class ShakeEvent(val name: String, val at: Long, val seconds: Double, val peakMg: Double, val hz: Double, val velocity: Double, val profile: String)

/** «Vibraciones»: the events the watch kept, one file each, newest first. The files never leave the phone unless shared. */
class ShakeEvents(private val dir: File) {
    fun files(): List<File> = dir.listFiles { f -> f.extension == "sts" }.orEmpty().sortedByDescending { it.name }
    fun list(limit: Int = Int.MAX_VALUE): List<ShakeEvent> = files().asSequence().mapNotNull(::read).take(limit).toList()
    val count get() = files().size
    /** Only a name from [list] finds a file: never a path. */
    fun file(name: String): File? = files().firstOrNull { it.nameWithoutExtension == name }
    fun delete(name: String): Boolean = file(name)?.delete() == true

    companion object {
        private const val MAX_HEADER = 64 * 1024

        /** «STSM», version (2 bytes), 2 of nothing, the header's length (4, little endian) and the header in JSON. */
        fun read(file: File): ShakeEvent? = runCatching {
            java.io.DataInputStream(file.inputStream().buffered()).use { input ->
                val head = ByteArray(12).also(input::readFully)
                if (String(head, 0, 4, Charsets.US_ASCII) != "STSM") return null
                val length = (11 downTo 8).fold(0) { n, i -> (n shl 8) or (head[i].toInt() and 0xFF) }
                if (length !in 2..MAX_HEADER) return null
                val o = JSONObject(String(ByteArray(length).also(input::readFully), Charsets.UTF_8))
                ShakeEvent(file.nameWithoutExtension, o.getLong("start_unix_ms"), o.getInt("samples") / o.getDouble("fs"), o.getDouble("peak") / Lab.MG,
                    o.getDouble("dominant_hz"), o.getDouble("peak_velocity_mm_s"), o.optString("profile"))
            }
        }.getOrNull()
    }
}

/** «Revisar un motor»: the engine's report, kept as its own [json] to compare it with a later one. */
class MotorReport private constructor(val json: String, o: JSONObject) {
    val verdict: String = o.getString("verdict")
    val rpm: Double = o.getDouble("rpm")
    val guessed: Boolean = o.getBoolean("rpm_was_guessed")
    val zone: String = o.getString("zone")
    /** The worst of the three axes, mm/s RMS. */
    val velocity: Double = o.getJSONArray("velocity_mm_s").let { a -> (0 until a.length()).maxOf(a::getDouble) }
    val maxHz: Double = o.getJSONArray("band_hz").getDouble(1)
    /** A peak that may be the mains' hum, folded by the sampling. */
    val humHz: Double? = if (o.isNull("mains_alias_hz")) null else o.getDouble("mains_alias_hz")

    companion object { fun of(json: String?): MotorReport? = json?.let { runCatching { MotorReport(it, JSONObject(it)) }.getOrNull() } }
}

/** One moment of the object followed in a video, in metres and seconds, y upwards. [edge]: an end, where the acceleration is only noise. */
data class MotionPoint(val t: Double, val x: Double, val y: Double, val vx: Double, val vy: Double, val ay: Double, val edge: Boolean) {
    val speed get() = hypot(vx, vy)
}

/** «Movimiento en video»: what was measured. [gravity] is the acceleration found and [error] its ± (twice the fit's). */
data class MotionResult(val gravity: Double, val error: Double, val period: Double?, val length: Double?, val points: List<MotionPoint>) {
    /** Within 3 % of the Earth's gravity: a good sign that the reference and the marks are right. */
    val likeEarth get() = abs(gravity - Lab.G) <= 0.03 * Lab.G
    fun csv(): String = points.joinToString("\r\n", prefix = "t_s;x_m;y_m;vx_m_s;vy_m_s;ay_m_s2\r\n", postfix = "\r\n") { p ->
        listOf(p.t, p.x, p.y, p.vx, p.vy, p.ay).joinToString(";") { "%.5f".format(java.util.Locale.ROOT, it) }
    }
}
