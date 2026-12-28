package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.zirakusa.nivel.R
import com.zirakusa.nivel.lab.ScopeDesk
import com.zirakusa.nivel.ui.theme.LevelColors
import com.zirakusa.stone.phys.Disparo
import com.zirakusa.stone.phys.Onda
import kotlin.math.log10
import kotlin.math.pow

internal const val SCOPE_COLUMNS = 600
/** Seconds per division. */
private val BASES = listOf(1e-4, 2e-4, 5e-4, 1e-3, 2e-3, 5e-3, 1e-2, 2e-2, 5e-2, 1e-1)

data class ScopeSetup(val base: Int = 3, val falling: Boolean = false, val mode: Disparo = Disparo.AUTO, val level: Float = 0f)
/** The generator starts low: there may be headphones on. [pitch] is log10 of the frequency. */
data class ToneSetup(val on: Boolean = false, val wave: Onda = Onda.SENO, val pitch: Float = 3f, val volume: Float = 0.1f) { val hz get() = 10.0.pow(pitch.toDouble()) }
/** What was read of the signal: frequency, distortion (0–1), peak to peak and RMS (1 = the microphone's top). */
data class ScopeReading(val hz: Double? = null, val distortion: Double? = null, val peakToPeak: Double? = null, val rms: Double? = null, val clipped: Boolean = false)

/** «Osciloscopio»: the microphone drawn live, its spectrum and a tone generator. */
@Composable fun ScopeScreen(onBack: () -> Unit) = MicGate(R.string.lab_scope, R.string.lab_scope_mic, onBack) {
    val context = LocalContext.current
    val desk = remember { ScopeDesk(context) }
    DisposableEffect(desk) { onDispose { desk.close() } }
    var failed by remember { mutableStateOf(false) }; var setup by remember { mutableStateOf(ScopeSetup()) }; var tone by remember { mutableStateOf(ToneSetup()) }
    // Leaving the app lets go of the microphone and silences the tone, which does not start again by itself.
    LifecycleStartEffect(desk) { failed = !desk.listen(); onStopOrDispose { desk.stopListening(); desk.sound(false); tone = tone.copy(on = false) } }
    LaunchedEffect(setup) { desk.scope.configurar(BASES[setup.base], setup.falling, setup.mode, setup.level) }
    LaunchedEffect(tone) { desk.generator.configurar(tone.wave, tone.hz, tone.volume.toDouble()) }
    val trace = remember { FloatArray(2 * SCOPE_COLUMNS) }; val curve = remember { FloatArray(SCOPE_COLUMNS) { -110f } }
    var frame by remember { mutableIntStateOf(0) }; var reading by remember { mutableStateOf(ScopeReading()) }
    LaunchedEffect(desk) {
        val sound = FloatArray(desk.spectrum.n); var before = 0L; var i = 0
        while (true) {
            withFrameNanos { }
            val n = desk.scope.trazo(SCOPE_COLUMNS, trace)
            // The spectrum every 4 frames: 15 times a second is enough to read it.
            if (++i % 4 == 0 && desk.last(sound)) {
                desk.spectrum.procesar(sound); desk.spectrum.curva(20.0, 20_000.0, SCOPE_COLUMNS, curve)
                val p = desk.spectrum.pico(); val m = desk.scope.medir()
                if (i % 16 == 0) reading = ScopeReading(p?.frecuencia, p?.distorsion, m?.let { it.maximo - it.minimo }, m?.rms, desk.clipped)
                frame++
            } else if (n != before) frame++
            before = n
        }
    }
    StayAwake()
    ScopeContent(setup, tone, reading, trace, curve, frame, failed, desk.rawInput, onBack, onSetup = { if (it == setup && it.mode == Disparo.UNICO) desk.scope.rearmar() else setup = it }) { t ->
        if (t.on != tone.on) tone = if (desk.sound(t.on)) t else t.copy(on = false) else tone = t
    }
}

@Composable fun ScopeContent(setup: ScopeSetup, tone: ToneSetup, reading: ScopeReading, trace: FloatArray, curve: FloatArray, frame: Int, failed: Boolean, raw: Boolean, onBack: () -> Unit,
    onSetup: (ScopeSetup) -> Unit, onTone: (ToneSetup) -> Unit) = ToolPage(stringResource(R.string.lab_scope), onBack) {
    item {
        val parts = listOfNotNull(reading.distortion?.let { stringResource(R.string.lab_scope_distortion, it * 100) }, reading.peakToPeak?.let { stringResource(R.string.lab_scope_vpp, it) }, reading.rms?.let { stringResource(R.string.lab_scope_rms, it) })
        Answer(reading.hz?.let { "%.1f Hz".format(it) } ?: "–", parts.joinToString("   "))
    }
    if (failed) item { Warn(stringResource(R.string.lab_no_mic)) } else if (reading.clipped) item { Warn(stringResource(R.string.lab_scope_clipped)) }
    if (!raw) item { Hint(stringResource(R.string.lab_scope_filtered)) }
    item { Box16 { Trace(trace, setup.level, frame); Spectrum(curve, frame) } }
    item { Box16 {
        Choice(R.string.lab_scope_time, BASES.map { if (it < 1e-3) "%.0f µs".format(it * 1e6) else "%.0f ms".format(it * 1e3) }, setup.base) { onSetup(setup.copy(base = it)) }
        Choice(R.string.lab_scope_trigger, listOf(R.string.lab_scope_auto, R.string.lab_scope_normal, R.string.lab_scope_single).map { stringResource(it) }, setup.mode.ordinal) { onSetup(setup.copy(mode = Disparo.entries[it])) }
        Choice(R.string.lab_scope_edge, listOf(stringResource(R.string.lab_scope_rising), stringResource(R.string.lab_scope_falling)), if (setup.falling) 1 else 0) { onSetup(setup.copy(falling = it == 1)) }
        LabSlider(stringResource(R.string.lab_scope_level, setup.level), setup.level, -1f..1f) { onSetup(setup.copy(level = it)) }
    } }
    item { Box16 {
        Row(verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.lab_scope_generator), Modifier.weight(1f))
            Switch(tone.on, { onTone(tone.copy(on = it)) }, colors = SwitchDefaults.colors(checkedTrackColor = LevelColors.Accent, checkedThumbColor = LevelColors.OnAccent)) }
        Chips(listOf(R.string.lab_scope_sine, R.string.lab_scope_square, R.string.lab_scope_triangle).map { stringResource(it) }, tone.wave.ordinal) { onTone(tone.copy(wave = Onda.entries[it])) }
        LabSlider("%.0f Hz".format(tone.hz), tone.pitch, log10(20f)..log10(20_000f)) { onTone(tone.copy(pitch = it)) }
        LabSlider(stringResource(R.string.lab_scope_volume, tone.volume * 100), tone.volume, 0f..1f) { onTone(tone.copy(volume = it)) }
    } }
    item { Hint(stringResource(R.string.lab_scope_note), Modifier.padding(bottom = 16.dp)) }
}

/** Ten by eight squares, the signal (lowest and highest of each column) and the trigger's level. */
@Composable private fun Trace(trace: FloatArray, level: Float, frame: Int) {
    val ink = rememberInk(); val path = remember { Path() }; val mark = LevelColors.Muted
    Canvas(Modifier.fillMaxWidth().height(210.dp)) {
        if (frame < 0) return@Canvas   // reading [frame] is what repaints it
        for (d in 0..10) (size.width * d / 10).let { drawLine(ink.grid, Offset(it, 0f), Offset(it, size.height)) }
        for (d in 0..8) (size.height * d / 8).let { drawLine(ink.grid, Offset(0f, it), Offset(size.width, it)) }
        fun y(v: Float) = size.height * (0.5f - 0.5f * v.coerceIn(-1f, 1f))
        path.rewind()
        for (c in 0 until SCOPE_COLUMNS) { val x = size.width * c / SCOPE_COLUMNS; if (c == 0) path.moveTo(x, y(trace[0])) else path.lineTo(x, y(trace[2 * c])); path.lineTo(x, y(trace[2 * c + 1])) }
        drawPath(path, ink.line, style = Stroke(1.6.dp.toPx()))
        drawLine(mark, Offset(0f, y(level)), Offset(size.width, y(level)), 1.dp.toPx())
    }
}

/** From 20 Hz to 20 kHz (each tenfold takes the same room), 0 to −110 dB. */
@Composable private fun Spectrum(curve: FloatArray, frame: Int) {
    val ink = rememberInk(); val path = remember { Path() }
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        if (frame < 0) return@Canvas
        val base = size.height - 18.dp.toPx()
        listOf(100 to "100 Hz", 1_000 to "1 kHz", 10_000 to "10 kHz").forEach { (hz, name) -> val x = size.width * (log10(hz / 20f) / 3f)
            drawLine(ink.grid, Offset(x, 0f), Offset(x, base)); val label = ink.text.measure(name, ink.label)
            drawText(label, topLeft = Offset((x + 2.dp.toPx()).coerceAtMost(size.width - label.size.width), base)) }
        fun y(db: Float) = base * (-db / 110f).coerceIn(0f, 1f)
        path.rewind(); path.moveTo(0f, y(curve[0]))
        for (c in 1 until SCOPE_COLUMNS) path.lineTo(size.width * c / SCOPE_COLUMNS, y(curve[c]))
        drawPath(path, ink.line, style = Stroke(1.6.dp.toPx()))
    }
}
