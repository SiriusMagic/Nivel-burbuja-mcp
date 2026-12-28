package com.zirakusa.nivel.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Lab
import com.zirakusa.nivel.data.ShakeEvent
import com.zirakusa.nivel.data.ShakeEvents
import com.zirakusa.nivel.data.ShakeStatus
import com.zirakusa.nivel.lab.ShakeService
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.theme.LevelColors
import com.zirakusa.seismic.SeismicNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** Fixed thresholds to choose from, in mg; 0 leaves only the automatic one. */
private val THRESHOLDS = listOf(0, 5, 20, 50, 100)

/** What the seismograph's page shows of the watch. */
data class QuakeUi(val running: Boolean = false, val status: ShakeStatus? = null, val failed: Boolean = false, val saved: Int = 0, val profile: Int = 0, val thresholdMg: Int = 0)

/** «Sismógrafo»: watches with the screen off (its own notification) and keeps each shake; here it is seen live, and the kept ones opened. */
@Composable fun QuakeScreen(actions: AppActions, onBack: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val recorder by ShakeService.current.collectAsState(); val failed by ShakeService.failed.collectAsState(); val saved by ShakeService.saved.collectAsState()
    var profile by rememberSaveable { mutableIntStateOf(0) }; var threshold by rememberSaveable { mutableIntStateOf(0) }
    var status by remember { mutableStateOf<ShakeStatus?>(null) }
    LaunchedEffect(recorder) { status = null; val r = recorder ?: return@LaunchedEffect
        while (true) { status = ShakeStatus.of(SeismicNative.status(r.handle)) ?: status; delay(500) } }
    val store = remember { ShakeEvents(ShakeService.dir(context)) }
    var again by remember { mutableIntStateOf(0) }; var events by remember { mutableStateOf<List<ShakeEvent>>(emptyList()) }
    LaunchedEffect(saved, again) { events = withContext(Dispatchers.IO) { store.list() } }
    var open by rememberSaveable { mutableStateOf<String?>(null) }

    val chosen = events.firstOrNull { it.name == open }
    if (chosen != null) {
        BackHandler { open = null }
        var wave by remember(chosen.name) { mutableStateOf<FloatArray?>(null) }
        LaunchedEffect(chosen.name) { wave = withContext(Dispatchers.IO) { store.file(chosen.name)?.let { SeismicNative.eventChart(it.readBytes(), 600) } } }
        return QuakeEvent(chosen, wave, onBack = { open = null }, onDelete = { store.delete(chosen.name); open = null; again++ }) { csv -> scope.launch {
            val bytes = withContext(Dispatchers.IO) { store.file(chosen.name)?.readBytes()?.let { if (csv) SeismicNative.toCsv(it) else SeismicNative.toMiniSeed(it, "STONE") } }
            if (bytes != null) actions.shareFile(chosen.name + if (csv) ".csv" else ".mseed", if (csv) "text/csv" else "application/octet-stream") { it.write(bytes) } else actions.toast(R.string.file_not_saved)
        } }
    }
    fun start() = ShakeService.start(context, profile, threshold * Lab.MG)
    // With or without it the watch works: without it only its notification is missing.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start() }
    val read = remember(recorder) { recorder?.let { r -> { out: FloatArray -> SeismicNative.readChart(r.handle, out) } } }
    QuakeContent(QuakeUi(recorder != null, status, failed, saved, recorder?.profile ?: profile, threshold), read, events, onBack,
        onProfile = { profile = it }, onThreshold = { threshold = it }, onOpen = { open = it }, onStop = { ShakeService.stop(context) }) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else start()
    }
}

@Composable fun QuakeContent(ui: QuakeUi, read: ((FloatArray) -> Int)?, events: List<ShakeEvent>, onBack: () -> Unit, onProfile: (Int) -> Unit, onThreshold: (Int) -> Unit,
    onOpen: (String) -> Unit, onStop: () -> Unit, onStart: () -> Unit) = ToolPage(stringResource(R.string.lab_quake), onBack) {
    item { Box16 {
        if (ui.failed) Warn(stringResource(R.string.lab_no_sensor))
        Head(stringResource(when { !ui.running -> R.string.lab_quake_stopped; ui.status?.state == "warming_up" -> R.string.lab_quake_warming; ui.status?.state == "watching" -> R.string.lab_quake_watching
            ui.status?.state == "recording" -> R.string.lab_quake_recording; else -> R.string.lab_quake_calibrating }))
        if (read != null) LiveWave(read, Modifier.fillMaxWidth().height(260.dp), (ui.thresholdMg * Lab.MG).toFloat(), ui.status?.columnsPerSecond?.toFloat()?.takeIf { it > 0 } ?: 50f)
        else Hint(stringResource(R.string.lab_quake_how))
        if (ui.running) {
            ui.status?.let { Hint(stringResource(R.string.lab_quake_numbers, it.hz, it.backgroundMg, it.ratio)) }
            Hint(pluralStringResource(R.plurals.lab_quake_saved, ui.saved, ui.saved))
            AccentButton(stringResource(R.string.lab_stop), Modifier.fillMaxWidth(), onStop)
        } else {
            Choice(R.string.lab_quake_what, listOf(R.string.lab_quake_quakes, R.string.lab_quake_building, R.string.lab_quake_machine).map { stringResource(it) }, ui.profile, onProfile)
            Choice(R.string.lab_quake_threshold, THRESHOLDS.map { if (it == 0) stringResource(R.string.lab_quake_auto) else "$it mg" }, THRESHOLDS.indexOf(ui.thresholdMg)) { onThreshold(THRESHOLDS[it]) }
            AccentButton(stringResource(R.string.lab_quake_start), Modifier.fillMaxWidth(), onStart)
        }
    } }
    item { Head(stringResource(R.string.lab_quake_events)) }
    if (events.isEmpty()) item { Hint(stringResource(R.string.lab_quake_empty)) }
    items(events, key = { it.name }) { e -> Box16(Modifier.clickable { onOpen(e.name) }) { Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(date(e.at), fontSize = 16.sp); Hint(stringResource(R.string.lab_quake_summary, e.seconds, e.hz)) }
        Text(stringResource(R.string.lab_quake_peak, e.peakMg), color = LevelColors.AccentText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    } } }
    item { Hint(stringResource(R.string.lab_quake_note), Modifier.padding(bottom = 16.dp)) }
}

private fun date(ms: Long) = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM).format(Date(ms))

@Composable fun QuakeEvent(e: ShakeEvent, wave: FloatArray?, onBack: () -> Unit, onDelete: () -> Unit, onShare: (csv: Boolean) -> Unit) {
    var sure by remember { mutableStateOf(false) }
    ToolPage(stringResource(R.string.lab_quake), onBack) {
        item { Answer(stringResource(R.string.lab_quake_peak, e.peakMg), date(e.at)) }
        item { Box16 { Text(stringResource(R.string.lab_quake_detail, e.velocity, e.hz, e.seconds), fontSize = 15.sp)
            if (wave != null && wave.size >= WAVE_STRIDE) StillWave(wave, (wave.size / WAVE_STRIDE / e.seconds).toFloat(), Modifier.fillMaxWidth().height(300.dp)) } }
        item { Buttons { SoftButton("CSV", Modifier.weight(1f)) { onShare(true) }; SoftButton("miniSEED", Modifier.weight(1f)) { onShare(false) }
            TextButton({ sure = true }) { Text(stringResource(R.string.delete), color = LevelColors.Danger) } } }
        item { Hint(stringResource(R.string.lab_quake_share), Modifier.padding(bottom = 16.dp)) }
    }
    if (sure) AlertDialog({ sure = false }, containerColor = LevelColors.Card, title = { Text(stringResource(R.string.lab_quake_delete)) }, text = { Text(stringResource(R.string.lab_quake_delete_text)) },
        confirmButton = { TextButton({ sure = false; onDelete() }) { Text(stringResource(R.string.delete), color = LevelColors.Danger) } },
        dismissButton = { TextButton({ sure = false }) { Text(stringResource(R.string.lab_cancel), color = LevelColors.Text) } })
}
