package com.zirakusa.nivel.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleStartEffect
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Lab
import com.zirakusa.nivel.ui.theme.LevelColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A tool that listens: it says why first, asks for the microphone only when the person taps, and shows [content] once given. */
@Composable internal fun MicGate(title: Int, why: Int, onBack: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    fun given() = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var allowed by remember { mutableStateOf(given()) }
    var refusals by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it; if (!it) refusals++ }
    // Back from the phone's settings it may have changed.
    LifecycleStartEffect(Unit) { allowed = given(); onStopOrDispose { } }
    if (allowed) return content()
    ToolPage(stringResource(title), onBack) { item { Box16 {
        Icon(Icons.Outlined.Mic, null, Modifier.align(Alignment.CenterHorizontally), tint = LevelColors.AccentText)
        Text(stringResource(why), Modifier.fillMaxWidth(), fontSize = 16.sp, textAlign = TextAlign.Center)
        AccentButton(stringResource(R.string.lab_mic_allow), Modifier.fillMaxWidth()) {
            // After two refusals Android stops asking: the app's page in the phone's settings opens.
            if (refusals >= 2) context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
            else ask.launch(Manifest.permission.RECORD_AUDIO)
        }
        if (refusals > 0) Hint(stringResource(R.string.camera_settings))
    } } }
}

@Composable internal fun LabSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onDone: () -> Unit = {}, onChange: (Float) -> Unit) = Column(Modifier.fillMaxWidth()) {
    Text(label, color = LevelColors.Muted, fontSize = 14.sp)
    Slider(value, onChange, Modifier.fillMaxWidth(), valueRange = range, onValueChangeFinished = onDone,
        colors = SliderDefaults.colors(thumbColor = LevelColors.Accent, activeTrackColor = LevelColors.Accent, inactiveTrackColor = LevelColors.Chip))
}

@Composable internal fun Choice(title: Int, options: List<String>, selected: Int, onSelect: (Int) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(stringResource(title), color = LevelColors.Muted, fontSize = 14.sp)
    Chips(options, selected, onSelect = onSelect)
}

@Composable internal fun SoftButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    OutlinedButton(onClick, modifier, enabled) { Text(text, color = if (enabled) LevelColors.Text else LevelColors.Muted, textAlign = TextAlign.Center) }

@Composable internal fun Warn(text: String) = Text(text, color = LevelColors.Danger, fontSize = 14.sp)
@Composable internal fun Head(text: String) = Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
@Composable internal fun Buttons(content: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content)

/** The phone must not sleep in the middle of a measurement. */
@Composable internal fun StayAwake() {
    val view = LocalView.current
    DisposableEffect(view) { val before = view.keepScreenOn; view.keepScreenOn = true; onDispose { view.keepScreenOn = before } }
}

/** What a chart is painted with. */
internal class ChartInk(val text: TextMeasurer, val label: TextStyle, val line: Color, val grid: Color, val limit: Color)
@Composable internal fun rememberInk(): ChartInk {
    val text = rememberTextMeasurer(); val line = LevelColors.AccentText; val grid = LevelColors.Chip; val limit = LevelColors.Danger; val muted = LevelColors.Muted
    return remember(text, line, grid, muted) { ChartInk(text, TextStyle(color = muted, fontSize = 12.sp), line, grid, limit) }
}

/** Numbers per column of the engine's wave: the lowest and highest of X, Y and Z. */
internal const val WAVE_STRIDE = 6
/** Scales in mg: changing in steps keeps the chart from breathing. */
private val SCALES = floatArrayOf(2f, 3f, 5f, 10f, 20f, 30f, 50f, 100f, 200f, 300f, 500f, 1000f, 2000f, 5000f)

/** The three axes live, one lane each and the same scale. [read] fills the array and says how many columns there are. */
@Composable internal fun LiveWave(read: (FloatArray) -> Int, modifier: Modifier, threshold: Float, columnsPerSecond: Float) {
    val buffer = remember { FloatArray(500 * WAVE_STRIDE) }
    var filled by remember { mutableIntStateOf(0) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(read) { while (true) withFrameNanos { filled = read(buffer); frame = it } }
    val ink = rememberInk()
    // Reading [frame] here repeats only the drawing, not the page.
    Canvas(modifier) { if (frame >= 0) wave(ink, buffer, filled, 500, threshold, columnsPerSecond) }
}

/** A saved event, whole. */
@Composable internal fun StillWave(data: FloatArray, columnsPerSecond: Float, modifier: Modifier) {
    val ink = rememberInk(); val columns = data.size / WAVE_STRIDE
    Canvas(modifier) { wave(ink, data, columns, max(1, columns), 0f, columnsPerSecond) }
}

private fun DrawScope.wave(ink: ChartInk, data: FloatArray, filled: Int, columns: Int, threshold: Float, perSecond: Float) {
    var peak = threshold
    for (i in 0 until filled * WAVE_STRIDE) peak = max(peak, abs(data[i]))
    val mg = 1f / Lab.MG.toFloat()
    val scale = SCALES.firstOrNull { it >= peak * mg * 1.1f } ?: SCALES.last()
    val lane = size.height / 3; val unit = lane * 0.46f * mg / scale; val step = size.width / columns
    val thin = 1.2.dp.toPx(); val hair = 1.dp.toPx(); val five = 5 * perSecond * step
    var mark = size.width - five
    while (five > 1 && mark > 0) { drawLine(ink.grid, Offset(mark, 0f), Offset(mark, size.height), hair); mark -= five }
    for (axis in 0 until 3) {
        val top = lane * axis; val bottom = top + lane; val mid = lane * (axis + 0.5f)
        drawLine(ink.grid, Offset(0f, mid), Offset(size.width, mid), hair)
        if (threshold > 0f) for (sign in -1..1 step 2) (mid + sign * threshold * unit).let { drawLine(ink.limit, Offset(0f, it), Offset(size.width, it), hair) }
        val left = size.width - filled * step
        for (c in 0 until filled) {
            val k = c * WAVE_STRIDE + 2 * axis
            var low = data[k]; var high = data[k + 1]
            if (c > 0) { low = min(low, data[k - WAVE_STRIDE + 1]); high = max(high, data[k - WAVE_STRIDE]) }   // reaches the column before: no gaps
            val x = left + (c + 0.5f) * step
            drawLine(ink.line, Offset(x, (mid - high * unit).coerceIn(top, bottom) - thin / 2), Offset(x, (mid - low * unit).coerceIn(top, bottom) + thin / 2), max(step, thin))
        }
        drawText(ink.text, "XYZ"[axis].toString(), Offset(4.dp.toPx(), top + 4.dp.toPx()), ink.label)
    }
    val label = ink.text.measure("±${scale.toInt()} mg", ink.label)
    drawText(label, topLeft = Offset(size.width - label.size.width - 4.dp.toPx(), 4.dp.toPx()))
}

/** How much there is of each frequency, from 0 to [maxHz]. */
@Composable internal fun SpectrumChart(data: FloatArray, maxHz: Float, modifier: Modifier) {
    val ink = rememberInk()
    Canvas(modifier) {
        val base = size.height - 20.dp.toPx(); val top = data.maxOrNull()?.takeIf { it > 0f } ?: return@Canvas
        for (hz in 0..maxHz.toInt() step (if (maxHz <= 120) 20 else 50)) {
            val x = hz / maxHz * size.width
            drawLine(ink.grid, Offset(x, 0f), Offset(x, base), 1.dp.toPx())
            val label = ink.text.measure(if (hz == 0) "0 Hz" else "$hz", ink.label)
            drawText(label, topLeft = Offset((x - label.size.width / 2).coerceIn(0f, size.width - label.size.width), base + 2.dp.toPx()))
        }
        val step = size.width / data.size
        for (i in 1 until data.size) drawLine(ink.line, Offset((i - 0.5f) * step, base * (1 - 0.95f * data[i - 1] / top)), Offset((i + 0.5f) * step, base * (1 - 0.95f * data[i] / top)), 1.6.dp.toPx())
    }
}

/** One quantity along the video, with what it goes from and to. */
@Composable internal fun TimeChart(title: String, times: List<Double>, values: List<Double>) {
    if (values.size < 2) return
    val ink = rememberInk(); val low = values.min(); val high = values.max()
    Text(stringResource(R.string.lab_motion_range, title, low, high), color = LevelColors.Muted, fontSize = 14.sp)
    Canvas(Modifier.fillMaxWidth().height(110.dp).padding(vertical = 4.dp)) {
        val long = (times.last() - times.first()).coerceAtLeast(1e-9); val tall = (high - low).coerceAtLeast(1e-9)
        fun at(i: Int) = Offset(((times[i] - times[0]) / long * size.width).toFloat(), ((high - values[i]) / tall * size.height).toFloat())
        if (low < 0 && high > 0) (high / tall * size.height).toFloat().let { drawLine(ink.grid, Offset(0f, it), Offset(size.width, it), 1.dp.toPx()) }
        for (i in 1 until values.size) drawLine(ink.line, at(i - 1), at(i), 2.dp.toPx(), StrokeCap.Round)
    }
}
