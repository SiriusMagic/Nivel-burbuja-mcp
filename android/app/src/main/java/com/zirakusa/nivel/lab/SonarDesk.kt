package com.zirakusa.nivel.lab

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.zirakusa.nivel.data.KeyValues
import com.zirakusa.nivel.data.Lab
import com.zirakusa.sonar.audio.AudioLoop
import com.zirakusa.sonar.audio.Heading
import com.zirakusa.sonar.audio.Speaker
import com.zirakusa.sonar.nativo.SAMPLE_RATE
import com.zirakusa.sonar.nativo.Sonar
import com.zirakusa.sonar.nativo.SonarSettings
import com.zirakusa.sonar.nativo.SonarState
import com.zirakusa.sonar.nativo.TapMeter
import com.zirakusa.sonar.nativo.TapResult
import com.zirakusa.sonar.nativo.WallReading
import com.zirakusa.sonar.nativo.probeBand
import kotlin.math.abs

enum class SonarMode { RADAR, MEASURE, WATCH, TAP }

/** What the sonar has to say; the screen has the words. */
enum class SonarNotice { CLIPPED, CALIBRATING, FILTERED_MIC, PROBING, BAND_SILENT, BAND_AUDIBLE, NO_ULTRASOUND, NO_AUDIO }

/** Everything the sonar's screen shows; it keeps nothing of its own. */
data class SonarUi(
    val mode: SonarMode = SonarMode.RADAR, val running: Boolean = false, val sonar: SonarState = SonarState(), val radar: ImageBitmap? = null,
    val heading: Float = 0f, val maxRangeM: Float = 6f, val measuring: Boolean = false, val wall: WallReading? = null,
    val tap: TapResult? = null, val solidRefs: Int = 0, val hollowRefs: Int = 0, val notice: SonarNotice? = null, val celsius: Float = 20f,
    val lowHz: Float = 17_000f, val highHz: Float = 22_000f,
)

interface SonarActions {
    fun select(mode: SonarMode)
    fun toggle()
    fun calibrate()
    fun measure()
    fun rememberTap(solid: Boolean)
    fun testPhone()
    fun changeCelsius(celsius: Float)
}

/**
 * Joins the speaker, the microphone, the gyroscope and the sonar engine while its page is open. Nothing is recorded: each
 * second of sound is replaced by the next. Its public functions run on the main thread; the audio's only computes and
 * leaves the new state in [main]. The band that works on this phone and the air's temperature are remembered in [values].
 */
class SonarDesk(private val context: Context, private val values: KeyValues, private val radarColor: Int) : SonarActions, AutoCloseable {
    private var settings = restore()
    var ui by mutableStateOf(SonarUi(celsius = settings.temperatureC, lowHz = settings.lowHz, highHz = settings.highHz)); private set

    private val main = Handler(Looper.getMainLooper())
    private val speaker = Speaker.BOTTOM
    private var session: Session? = null
    /** [session]'s sonar, when it is not listening for taps nor testing the phone. */
    private var current: Sonar? = null
    private val tap = TapMeter()

    /** What is open now, closed whole and in order. */
    private class Session(private val parts: List<AutoCloseable>) : AutoCloseable { override fun close() = parts.forEach(AutoCloseable::close) }

    private fun restore(): SonarSettings {
        val band = values.get(BAND)?.split(',')?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 2 && it[0] >= PROBE_LOW && it[1] <= PROBE_HIGH && it[1] - it[0] >= 1_000 }
        val celsius = values.get(CELSIUS)?.toFloatOrNull()?.takeIf { it in Lab.MIN_CELSIUS.toFloat()..Lab.MAX_CELSIUS.toFloat() } ?: 20f
        return SonarSettings(temperatureC = celsius).let { if (band == null) it else it.copy(lowHz = band[0], highHz = band[1]) }
    }

    override fun select(mode: SonarMode) {
        stop()
        ui = ui.copy(mode = mode, sonar = SonarState(), radar = null, heading = 0f, wall = null, tap = null, notice = null)
        if (mode == SonarMode.TAP) listenForTaps()
    }
    override fun toggle() = if (session != null) stop() else startSonar()
    override fun calibrate() = startSonar { it.calibrate() }
    override fun measure() { ui = ui.copy(wall = null); startSonar { it.startMeasure() }; if (session != null) ui = ui.copy(measuring = true) }
    override fun rememberTap(solid: Boolean) {
        val n = tap.remember(solid)
        ui = if (solid) ui.copy(solidRefs = n, tap = null) else ui.copy(hollowRefs = n, tap = null)
    }
    /** The speed of sound changes with it (0,6 m/s per degree); it is used from the next start. */
    override fun changeCelsius(celsius: Float) {
        stop(); settings = settings.copy(temperatureC = celsius); values.put(CELSIUS, celsius.toString()); ui = ui.copy(celsius = celsius)
    }

    /** Back in the app: only listening for taps starts by itself; the rest waits for its button. */
    fun resume() { if (ui.mode == SonarMode.TAP && session == null) listenForTaps() }
    fun stop() { session?.close(); session = null; ui = ui.copy(running = false, measuring = false) }
    override fun close() { stop(); tap.close() }

    /** Already sounding, only [then] is done, so the calibration is not lost. */
    private fun startSonar(then: (Sonar) -> Unit = {}) {
        current?.let { return then(it) }
        val watch = ui.mode == SonarMode.WATCH
        val cfg = if (watch) settings.forWatching() else settings
        val sonar = Sonar(cfg)
        val heading = Heading(context, speaker)
        val pixels = IntArray(RADAR_PX * RADAR_PX)
        var quiet: SonarNotice? = null
        val audio = AudioLoop(context, sonar.period(), speaker, GAIN, onAudio = { block, n ->
            // Watching, the phone lies still: the map must not turn with the gyroscope's drift.
            val angle = if (watch) 0f else heading.radians
            if (sonar.push(block, n, angle) > 0) {
                sonar.radar(RADAR_PX, radarColor, pixels)
                val image = Bitmap.createBitmap(pixels, RADAR_PX, RADAR_PX, Bitmap.Config.ARGB_8888).asImageBitmap()
                val now = sonar.state(); val wall = sonar.takeMeasurement()
                main.post {
                    if (current !== sonar) return@post
                    ui = ui.copy(sonar = now, radar = image, heading = angle, measuring = ui.measuring && wall == null, wall = wall ?: ui.wall,
                        notice = if (now.clipped) SonarNotice.CLIPPED else if (now.calibrating) SonarNotice.CALIBRATING else quiet)
                }
            }
        }, onError = { fail() })
        if (!audio.rawMicrophone) quiet = SonarNotice.FILTERED_MIC
        then(sonar)
        current = sonar
        // The audio stops first; only then goes what it uses.
        session = Session(listOf(audio, heading, sonar, AutoCloseable { current = null }))
        ui = ui.copy(running = true, maxRangeM = cfg.maxRangeM, notice = quiet)
        heading.start(); audio.start()
    }

    /** Listens without a sound and looks at the second around each tap. */
    private fun listenForTaps() {
        val ring = FloatArray(SAMPLE_RATE); var at = 0; var left = -1
        val audio = AudioLoop(context, null, speaker, GAIN, onAudio = { block, n ->
            var level = 0f
            for (i in 0 until n) { ring[at] = block[i]; at = (at + 1) % ring.size; level = maxOf(level, abs(block[i])) }
            if (left > 0) {
                left -= n
                if (left <= 0) {
                    left = -1
                    val found = tap.analyze(FloatArray(ring.size) { ring[(at + it) % ring.size] })
                    main.post { if (ui.mode == SonarMode.TAP) ui = ui.copy(tap = found) }
                }
            } else if (level > TAP_LEVEL) left = SAMPLE_RATE * 7 / 10
        }, onError = { fail() })
        session = Session(listOf(audio)); ui = ui.copy(running = true, notice = null); audio.start()
    }

    /** One second of silence and one with a sweep: the band this phone can really play and hear. */
    override fun testPhone() {
        stop(); ui = ui.copy(running = true, notice = SonarNotice.PROBING)
        val sweep = Sonar(SonarSettings(lowHz = PROBE_LOW, highHz = PROBE_HIGH)).use { it.period() }
        record(null) { silence -> record(sweep) { sound ->
            val best = probeBand(silence, sound, PROBE_LOW, PROBE_HIGH).best
            stop(); ui = ui.copy(notice = if (best == null) SonarNotice.NO_ULTRASOUND else adopt(best))
        } }
    }
    /** Not below 17 kHz unless there is no other way: lower than that it starts to be heard. */
    private fun adopt(best: ClosedFloatingPointRange<Float>): SonarNotice {
        val silent = best.endInclusive - SILENT_HZ >= 2_000f
        settings = settings.copy(lowHz = if (silent) maxOf(best.start, SILENT_HZ) else best.start, highHz = best.endInclusive)
        values.put(BAND, "${settings.lowHz},${settings.highHz}")
        ui = ui.copy(lowHz = settings.lowHz, highHz = settings.highHz)
        return if (silent) SonarNotice.BAND_SILENT else SonarNotice.BAND_AUDIBLE
    }
    private fun record(loop: FloatArray?, done: (FloatArray) -> Unit) {
        session?.close()
        val sound = FloatArray(SAMPLE_RATE); var at = -SAMPLE_RATE * 3 / 10   // the speaker takes a moment to start
        lateinit var mine: Session
        val audio = AudioLoop(context, loop, speaker, GAIN, onAudio = { block, n ->
            for (i in 0 until n) { if (at in sound.indices) sound[at] = block[i]; if (++at == sound.size) main.post { if (session === mine) done(sound) } }
        }, onError = { fail() })
        mine = Session(listOf(audio)); session = mine; audio.start()
    }

    private fun fail() { main.post { stop(); ui = ui.copy(notice = SonarNotice.NO_AUDIO) } }

    private companion object {
        const val RADAR_PX = 360; const val GAIN = 0.8f; const val TAP_LEVEL = 0.03f
        const val PROBE_LOW = 15_000f; const val PROBE_HIGH = 23_000f; const val SILENT_HZ = 17_000f
        const val BAND = "lab_sonar_band"; const val CELSIUS = "lab_celsius"
    }
}
