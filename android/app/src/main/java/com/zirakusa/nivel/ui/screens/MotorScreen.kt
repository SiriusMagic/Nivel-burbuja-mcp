package com.zirakusa.nivel.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Mode
import com.zirakusa.nivel.data.MotorReport
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors
import com.zirakusa.seismic.SeismicNative
import com.zirakusa.seismic.SeismicRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal const val MOTOR_SECONDS = 60

/** What the person says of the motor: RPM of its plate (empty = guess), size, side of the phone along the shaft and mains. */
data class MotorForm(val rpm: String = "", val size: Int = 0, val shaft: Int = 0, val mains50: Boolean = false)
/** Against the one kept as «before»: how much more or less it shakes, and whether it turned at another speed. */
data class MotorChange(val percent: Double, val otherSpeed: Boolean)

/** «Revisar un motor»: 60 seconds against it, at the sensor's full speed, and what its vibration looks like. */
@Composable fun MotorScreen(state: LevelState, toast: (Int) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var form by remember { mutableStateOf(MotorForm()) }
    var measuring by remember { mutableStateOf(false) }; var elapsed by remember { mutableIntStateOf(0) }; var failed by remember { mutableStateOf(false) }
    var last by rememberSaveable { mutableStateOf<String?>(null) }; var before by rememberSaveable { mutableStateOf<String?>(null) }
    var spectrum by remember { mutableStateOf<FloatArray?>(null) }
    if (measuring) {
        StayAwake()
        // Android stops the sensor of an app that is not on screen: half a measurement would look like a calm motor.
        LifecycleStartEffect(Unit) { onStopOrDispose { measuring = false } }
        LaunchedEffect(Unit) {
            val out = measure(context, form) { elapsed = it }
            failed = out == null; last = out?.first; spectrum = out?.second; measuring = false
        }
    }
    val report = remember(last) { MotorReport.of(last) }
    val change = remember(before, last) { val b = before; val n = last
        if (b == null || n == null || b == n) null else SeismicNative.compare(b, n)?.let { JSONObject(it) }?.let { MotorChange(it.getDouble("total_percent"), it.getBoolean("different_speed")) } }
    MotorContent(form, if (measuring) elapsed else null, failed, report, spectrum, change, last != null && last != before, onBack, onForm = { form = it },
        onKeep = { before = last }, onSave = { report?.let { toast(if (state.keep(Mode.MOTOR, it.velocity, it.rpm) != null) R.string.saved else R.string.lab_full) } }) {
        if (measuring) measuring = false else { elapsed = 0; failed = false; measuring = true }
    }
}

/** With its own recorder, keeping nothing. The first seconds are left out: the tap on the screen is in them. */
private suspend fun measure(context: Context, form: MotorForm, onSecond: (Int) -> Unit): Pair<String, FloatArray?>? {
    val r = SeismicRecorder(context.applicationContext, SeismicNative.PROFILE_MACHINE, null)
    try {
        if (!r.start()) return null
        for (s in 1..MOTOR_SECONDS) { delay(1000); onSecond(s) }
        return withContext(Dispatchers.Default) {
            val seconds = MOTOR_SECONDS - 5.0
            val json = SeismicNative.machine(r.handle, seconds, form.rpm.toDoubleOrNull() ?: 0.0, form.size, form.shaft - 1, if (form.mains50) 50.0 else 60.0)
            val report = MotorReport.of(json)
            if (json == null || report == null) return@withContext null
            val points = FloatArray(300)
            json to points.takeIf { SeismicNative.spectrum(r.handle, seconds, report.maxHz, points) }
        }
    } finally { r.close() }
}

@Composable fun MotorContent(form: MotorForm, elapsed: Int?, failed: Boolean, report: MotorReport?, spectrum: FloatArray?, change: MotorChange?, canKeep: Boolean, onBack: () -> Unit,
    onForm: (MotorForm) -> Unit, onKeep: () -> Unit, onSave: () -> Unit, onMeasure: () -> Unit) = ToolPage(stringResource(R.string.lab_motor), onBack) {
    if (elapsed != null) {
        item { Answer((MOTOR_SECONDS - elapsed).toString() + " s", stringResource(R.string.lab_motor_measuring)) }
        item { LinearProgressIndicator({ elapsed / MOTOR_SECONDS.toFloat() }, Modifier.fillMaxWidth(), color = LevelColors.Accent, trackColor = LevelColors.Chip) }
        item { SoftButton(stringResource(R.string.lab_cancel), Modifier.fillMaxWidth(), onClick = onMeasure) }
        return@ToolPage
    }
    if (failed) item { Warn(stringResource(R.string.lab_no_sensor)) }
    if (report == null) item { Hint(stringResource(R.string.lab_motor_how)) }
    else {
        item { Answer(stringResource(R.string.lab_motor_mms, report.velocity), stringResource(R.string.lab_motor_zone, report.zone, stringResource(zoneText(report.zone)))) }
        item { Box16 {
            Text(stringResource(verdictText(report.verdict)), fontSize = 16.sp)
            if (report.rpm > 0) Hint(stringResource(if (report.guessed) R.string.lab_motor_guessed else R.string.lab_motor_turns, report.rpm))
            change?.let { Text(stringResource(if (it.otherSpeed) R.string.lab_motor_change_unfair else R.string.lab_motor_change, it.percent), color = LevelColors.AccentText, fontSize = 15.sp) }
            if (spectrum != null) SpectrumChart(spectrum, report.maxHz.toFloat(), Modifier.fillMaxWidth().height(170.dp))
            report.humHz?.let { Hint(stringResource(R.string.lab_motor_hum, it, if (form.mains50) 100 else 120)) }
            Hint(stringResource(R.string.lab_motor_guide))
        } }
        item { Buttons { SoftButton(stringResource(R.string.save), Modifier.weight(1f), onClick = onSave); SoftButton(stringResource(R.string.lab_motor_keep), Modifier.weight(1f), canKeep, onKeep) } }
    }
    item { Box16 {
        TextInput(form.rpm, stringResource(R.string.lab_motor_rpm), Modifier.fillMaxWidth(), max = 5) { t -> onForm(form.copy(rpm = t.filter(Char::isDigit))) }
        Hint(stringResource(R.string.lab_motor_rpm_help))
        Choice(R.string.lab_motor_size, listOf(R.string.lab_motor_small, R.string.lab_motor_medium, R.string.lab_motor_large).map { stringResource(it) }, form.size) { onForm(form.copy(size = it)) }
        Choice(R.string.lab_motor_shaft, listOf(stringResource(R.string.lab_motor_unknown), "X", "Y", "Z"), form.shaft) { onForm(form.copy(shaft = it)) }
        Hint(stringResource(R.string.lab_motor_shaft_help))
        Choice(R.string.lab_motor_mains, listOf("60 Hz", "50 Hz"), if (form.mains50) 1 else 0) { onForm(form.copy(mains50 = it == 1)) }
    } }
    item { AccentButton(stringResource(R.string.lab_motor_measure, MOTOR_SECONDS), Modifier.fillMaxWidth().padding(bottom = 16.dp), onMeasure) }
}

private fun zoneText(zone: String) = when (zone) { "A" -> R.string.lab_zone_a; "B" -> R.string.lab_zone_b; "C" -> R.string.lab_zone_c; else -> R.string.lab_zone_d }

/** The engine only gives a code, so it can be said in each language. */
private fun verdictText(v: String) = when (v) {
    "no_signal" -> R.string.lab_verdict_none; "not_at_running_speed" -> R.string.lab_verdict_speed; "low" -> R.string.lab_verdict_low
    "unbalance_hint" -> R.string.lab_verdict_unbalance; "unbalance_hint_unconfirmed" -> R.string.lab_verdict_unbalance_maybe
    "misalignment_hint" -> R.string.lab_verdict_misaligned; "looseness_hint" -> R.string.lab_verdict_loose; else -> R.string.lab_verdict_unclear
}
