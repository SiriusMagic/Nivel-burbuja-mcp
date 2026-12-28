package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.SharedValues
import com.zirakusa.nivel.lab.SonarActions
import com.zirakusa.nivel.lab.SonarDesk
import com.zirakusa.nivel.lab.SonarMode
import com.zirakusa.nivel.lab.SonarNotice
import com.zirakusa.nivel.lab.SonarUi
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors
import com.zirakusa.sonar.nativo.Material
import com.zirakusa.sonar.nativo.TapResult
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** «Sonar»: asks for the microphone, then the speaker and the engine work only while the page is open and on screen. */
@Composable fun SonarScreen(state: LevelState, toast: (Int) -> Unit, onBack: () -> Unit) = MicGate(R.string.lab_sonar, R.string.lab_sonar_mic, onBack) {
    val context = LocalContext.current; val accent = LevelColors.Accent.toArgb()
    val desk = remember { SonarDesk(context.applicationContext, SharedValues(context), accent) }
    DisposableEffect(desk) { onDispose { desk.close() } }
    LifecycleStartEffect(desk) { desk.resume(); onStopOrDispose { desk.stop() } }
    if (desk.ui.running) StayAwake()
    SonarContent(desk.ui, desk, onBack) { m, spread -> toast(if (state.keep(Mode.SONAR, m, spread) != null) R.string.saved else R.string.lab_full) }
}

@Composable fun SonarContent(ui: SonarUi, actions: SonarActions, onBack: () -> Unit, onSave: (Double, Double) -> Unit) = ToolPage(stringResource(R.string.lab_sonar), onBack) {
    val names = listOf(R.string.lab_sonar_radar, R.string.lab_sonar_measure, R.string.lab_sonar_watch, R.string.lab_sonar_tap)
    item { Segmented(names.map { stringResource(it) }, ui.mode.ordinal, Modifier.fillMaxWidth()) { actions.select(SonarMode.entries[it]) } }
    item { headline(ui).let { (big, small) -> Answer(big, small) } }
    if (ui.mode == SonarMode.TAP) (ui.tap as? TapResult.Heard)?.let { item { Box16 { TapTones(it) } } }
    else item { Box16 { Dial(ui) } }
    item { ui.notice?.let { Warn(notice(it, ui)) } ?: Hint(stringResource(when (ui.mode) { SonarMode.RADAR -> R.string.lab_sonar_radar_hint
        SonarMode.MEASURE -> R.string.lab_sonar_measure_hint; SonarMode.WATCH -> R.string.lab_sonar_watch_hint; SonarMode.TAP -> R.string.lab_sonar_tap_hint })) }
    item { when (ui.mode) {
        SonarMode.MEASURE -> Buttons {
            SoftButton(stringResource(R.string.lab_sonar_calibrate), enabled = !ui.measuring, onClick = actions::calibrate)
            AccentButton(stringResource(R.string.lab_sonar_measure), Modifier.weight(1f)) { if (!ui.measuring) actions.measure() }
            if (ui.running) SoftButton(stringResource(R.string.lab_stop), onClick = actions::toggle)
        }
        SonarMode.TAP -> (ui.tap is TapResult.Heard).let { heard -> Buttons {
            SoftButton(stringResource(R.string.lab_sonar_is_solid, ui.solidRefs), Modifier.weight(1f), heard) { actions.rememberTap(true) }
            SoftButton(stringResource(R.string.lab_sonar_is_hollow, ui.hollowRefs), Modifier.weight(1f), heard) { actions.rememberTap(false) }
        } }
        else -> AccentButton(stringResource(if (ui.running) R.string.lab_stop else R.string.lab_start), Modifier.fillMaxWidth(), actions::toggle)
    } }
    val wall = ui.wall?.distanceM
    if (ui.mode == SonarMode.MEASURE && wall != null) item { SoftButton(stringResource(R.string.save), Modifier.fillMaxWidth()) { onSave(wall.toDouble(), ui.wall.spreadM.toDouble()) } }
    if (ui.mode != SonarMode.TAP) item { Box16 {
        var celsius by remember(ui.celsius) { mutableFloatStateOf(ui.celsius) }
        LabSlider(stringResource(R.string.lab_sonar_celsius, celsius.roundToInt()), celsius, -10f..45f, onDone = { actions.changeCelsius(celsius.roundToInt().toFloat()) }) { celsius = it }
        Hint(stringResource(R.string.lab_sonar_band, ui.lowHz / 1000, ui.highHz / 1000))
        SoftButton(stringResource(R.string.lab_sonar_test), Modifier.fillMaxWidth(), !ui.running, actions::testPhone)
    } }
    item { if (ui.mode == SonarMode.TAP) Text("") else Hint(stringResource(R.string.lab_sonar_note), Modifier.padding(bottom = 16.dp)) }
}

@Composable private fun headline(ui: SonarUi): Pair<String, String> {
    val none = "–"; val motion = ui.sonar.motion
    return when (ui.mode) {
        SonarMode.RADAR -> (ui.sonar.echoes.minByOrNull { it.distanceM }?.let { len(it.distanceM.toDouble()) } ?: none) to stringResource(R.string.lab_sonar_nearest)
        SonarMode.MEASURE -> { val m = ui.wall?.distanceM
            if (ui.measuring) "…" to stringResource(R.string.lab_sonar_measuring)
            else if (ui.wall != null && m == null) none to stringResource(R.string.lab_sonar_no_echo)
            else (m?.let { len(it.toDouble()) } ?: none) to stringResource(if (m != null && ui.wall.spreadM > 0.02f) R.string.lab_sonar_moved else R.string.lab_sonar_to_wall) }
        SonarMode.WATCH -> if (!ui.running) none to stringResource(R.string.lab_sonar_watch_off) else if (!motion.ready) "…" to stringResource(R.string.lab_sonar_learning)
            else if (!motion.moving) stringResource(R.string.lab_sonar_still) to stringResource(R.string.lab_sonar_no_motion)
            else len(motion.distanceM.toDouble()) to abs(motion.speedMps).let { v -> if (v < 0.1f) stringResource(R.string.lab_sonar_motion) else stringResource(if (motion.speedMps < 0) R.string.lab_sonar_nearer else R.string.lab_sonar_farther, v) }
        SonarMode.TAP -> when (val t = ui.tap) {
            null -> none to stringResource(R.string.lab_sonar_tap_now)
            TapResult.Problem.SILENCE -> none to stringResource(R.string.lab_sonar_tap_silence)
            TapResult.Problem.WEAK -> none to stringResource(R.string.lab_sonar_tap_weak)
            TapResult.Problem.SHORT -> none to stringResource(R.string.lab_sonar_tap_short)
            TapResult.Problem.CLIPPED -> none to stringResource(R.string.lab_sonar_tap_clipped)
            is TapResult.Heard -> if (ui.solidRefs == 0 || ui.hollowRefs == 0) (t.tones.firstOrNull()?.let { "${it.first.roundToInt()} Hz" } ?: none) to stringResource(R.string.lab_sonar_tone)
                else if (t.material == Material.UNSURE) stringResource(R.string.lab_sonar_unsure) to stringResource(R.string.lab_sonar_both)
                else stringResource(if (t.material == Material.SOLID) R.string.lab_sonar_solid else R.string.lab_sonar_hollow) to stringResource(if (t.confidence > 0.5f) R.string.lab_sonar_sure else R.string.lab_sonar_barely)
        }
    }
}

@Composable private fun notice(n: SonarNotice, ui: SonarUi) = when (n) {
    SonarNotice.CLIPPED -> stringResource(R.string.lab_sonar_clipped); SonarNotice.CALIBRATING -> stringResource(R.string.lab_sonar_calibrating)
    SonarNotice.FILTERED_MIC -> stringResource(R.string.lab_sonar_filtered); SonarNotice.PROBING -> stringResource(R.string.lab_sonar_probing)
    SonarNotice.BAND_SILENT -> stringResource(R.string.lab_sonar_band_silent, ui.lowHz / 1000, ui.highHz / 1000)
    SonarNotice.BAND_AUDIBLE -> stringResource(R.string.lab_sonar_band_audible, ui.lowHz / 1000, ui.highHz / 1000)
    SonarNotice.NO_ULTRASOUND -> stringResource(R.string.lab_sonar_no_ultrasound); SonarNotice.NO_AUDIO -> stringResource(R.string.lab_no_mic)
}

/** The map of echoes round the phone. An arc and not a dot: the phone knows how far an echo is, not its exact angle. */
@Composable private fun Dial(ui: SonarUi) {
    val grid = LevelColors.Chip; val accent = LevelColors.AccentText; val alert = LevelColors.Danger; val ink = rememberInk()
    val edge = len(ui.maxRangeM.toDouble())
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
        val r = size.minDimension / 2
        ui.radar?.let { drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())) }
        for (ring in 1..3) drawCircle(grid, r * ring / 3 - 1, style = Stroke(1.dp.toPx()))
        fun reach(m: Float) = (m / ui.maxRangeM).coerceIn(0f, 1f) * r
        if (ui.running) drawLine(accent.copy(alpha = 0.6f), center, center + Offset(r * sin(ui.heading), -r * cos(ui.heading)), 2.dp.toPx(), StrokeCap.Round)
        fun arc(m: Float, color: Color, width: Float) { val d = reach(m)
            drawArc(color, ui.heading * 180f / PI.toFloat() - 104f, 28f, false, center - Offset(d, d), Size(2 * d, 2 * d), style = Stroke(width, cap = StrokeCap.Round)) }
        when (ui.mode) {
            SonarMode.WATCH -> if (ui.sonar.motion.moving) arc(ui.sonar.motion.distanceM, alert, 8.dp.toPx())
            SonarMode.MEASURE -> ui.wall?.distanceM?.let { arc(it, accent, 6.dp.toPx()) }
            else -> if (ui.running) ui.sonar.echoes.forEach { arc(it.distanceM, accent, 3.dp.toPx()) }
        }
        drawCircle(accent, 4.dp.toPx())
        val label = ink.text.measure(edge, ink.label)
        drawText(label, topLeft = Offset(size.width - label.size.width, size.height - label.size.height))
    }
}

/** One bar per tone, from low to high. */
@Composable private fun TapTones(tap: TapResult.Heard) {
    val bar = LevelColors.Accent
    tap.tones.sortedBy { it.first }.forEach { (hz, db) -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${hz.roundToInt()} Hz", Modifier.weight(0.3f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
        Canvas(Modifier.weight(0.7f).height(14.dp)) { drawLine(bar, Offset(0f, center.y), Offset(size.width * ((db + 30f) / 30f).coerceIn(0.02f, 1f), center.y), 10.dp.toPx(), StrokeCap.Round) }
    } }
}
