package com.zirakusa.nivel.data

import com.zirakusa.nivel.data.Tape.Point3
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.sqrt

/**
 * Metro AR's advice about the surroundings, worked out from what ARCore gives each frame. Pure and tested; the page
 * only shows the advice ([Problem]) as a line of text.
 *
 * - With a surface under the cross: **too close** (under [CLOSE_M]) or **too flat an angle** (the camera's ray meets the
 *   surface at less than [STEEP_DEG]°, so the point slides along it) are said at once.
 * - Without a surface: nothing for the first [WAIT_MS] ms (ARCore is still looking); then, and again every [WAIT_MS]
 *   while it lasts, the most likely cause: what ARCore said (dark, moving too fast, no detail), else too dark by its
 *   light estimate, else moving too fast by the camera's own speed (at least [FAST_SAMPLES] steps at [FAST_SPEED] m/s or
 *   more in the last second), else too close by the last distance known, else not enough detail.
 */
object ArEnvironment {
    enum class Problem { DARK, FAST, FEATURELESS, TOO_CLOSE, STEEP }

    const val WAIT_MS = 5_000L
    const val CLOSE_M = 0.3
    const val STEEP_DEG = 15.0
    const val DARK_LIGHT = 0.15
    const val FAST_SPEED = 0.5
    const val FAST_SAMPLES = 5

    /** The angle (degrees) between the camera's ray [forward] and the surface whose facing is [normal]: 90 = head on. */
    fun grazing(forward: Point3, normal: Point3): Double? {
        val lf = sqrt(forward.x * forward.x + forward.y * forward.y + forward.z * forward.z)
        val ln = sqrt(normal.x * normal.x + normal.y * normal.y + normal.z * normal.z)
        if (lf < 1e-9 || ln < 1e-9) return null
        val dot = abs(forward.x * normal.x + forward.y * normal.y + forward.z * normal.z) / (lf * ln)
        return Math.toDegrees(asin(dot.coerceIn(0.0, 1.0)))
    }

    /** One frame: [failure] is ARCore's reason when it lost tracking; [light] its pixel intensity (0–1) if known. */
    data class Frame(val at: Long, val tracking: Boolean, val surface: Boolean, val distance: Double? = null,
        val grazing: Double? = null, val failure: Problem? = null, val light: Double? = null, val camera: Point3? = null)

    /** Follows the frames and says the advice to show now (null = none). */
    class Watch {
        private var searchingSince: Long? = null
        private var nextAt = 0L
        private var held: Problem? = null
        private var lastDistance: Double? = null
        private val poses = ArrayDeque<Pair<Long, Point3>>()

        fun onFrame(f: Frame): Problem? {
            f.camera?.let { poses.addLast(f.at to it) }
            while (poses.isNotEmpty() && f.at - poses.first().first > 1_000) poses.removeFirst()
            if (f.tracking && f.surface) {
                searchingSince = null; held = null
                f.distance?.let { lastDistance = it }
                return when {
                    f.distance != null && f.distance < CLOSE_M -> Problem.TOO_CLOSE
                    f.grazing != null && f.grazing < STEEP_DEG -> Problem.STEEP
                    else -> null
                }
            }
            val since = searchingSince ?: f.at.also { searchingSince = it; nextAt = it + WAIT_MS }
            if (f.at - since < WAIT_MS) return null
            if (f.at >= nextAt || held == null) { held = classify(f); nextAt = f.at + WAIT_MS }
            return held
        }

        private fun classify(f: Frame): Problem = when {
            f.failure != null -> f.failure
            f.light != null && f.light < DARK_LIGHT -> Problem.DARK
            fastSteps() >= FAST_SAMPLES -> Problem.FAST
            lastDistance?.let { it < CLOSE_M } == true -> Problem.TOO_CLOSE
            else -> Problem.FEATURELESS
        }

        private fun fastSteps(): Int = poses.zipWithNext().count { (a, b) ->
            val dt = (b.first - a.first) / 1000.0
            dt > 0 && Shapes.distance(a.second, b.second) / dt >= FAST_SPEED
        }

        fun reset() { searchingSince = null; held = null; poses.clear() }
    }

    /**
     * The height being raised over a volume's base as the phone turns up. Pointing up more than [MAX_PITCH]° (almost at
     * the ceiling) the ray is nearly parallel to the edge and the height runs away: the first time that line is crossed
     * the height is held at [CROSS_FACTOR] × the last good one (at least [MIN_HEIGHT]), and the box is not drawn while
     * above it; it stays held each time the phone goes back above, until [reset]. The height only counts once it passes [START_HEIGHT].
     */
    class RaiseLimit {
        data class Reading(val height: Double?, val shown: Boolean)

        private var last: Double? = null
        private var held: Double? = null

        fun update(raw: Double?, pitchDegrees: Double): Reading {
            if (pitchDegrees > MAX_PITCH) {
                val h = held ?: ((last ?: raw ?: 0.0) * CROSS_FACTOR).coerceAtLeast(MIN_HEIGHT).also { held = it }
                return Reading(h, false)
            }
            if (raw == null || raw < START_HEIGHT) return Reading(null, true)
            last = raw
            return Reading(raw, true)
        }

        fun reset() { last = null; held = null }

        companion object {
            const val MAX_PITCH = 78.0
            const val CROSS_FACTOR = 0.7
            const val MIN_HEIGHT = 0.02
            const val START_HEIGHT = 0.05
        }
    }

    /** How far up (+) or down (−) the camera looks, in degrees, from the direction it looks. */
    fun pitch(forward: Point3): Double {
        val l = sqrt(forward.x * forward.x + forward.y * forward.y + forward.z * forward.z)
        return if (l < 1e-9) 0.0 else Math.toDegrees(asin((forward.y / l).coerceIn(-1.0, 1.0)))
    }
}
