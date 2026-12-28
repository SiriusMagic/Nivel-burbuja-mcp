package com.zirakusa.nivel.ui.screens

import android.annotation.SuppressLint
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.stone.wind.Banda
import com.stone.wind.Bloqueos
import com.stone.wind.Estado
import com.stone.wind.Modo
import com.stone.wind.Resumen
import com.zirakusa.nivel.R
import com.zirakusa.nivel.lab.AirDesk
import com.zirakusa.nivel.lab.LabEngine
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors

data class AirUi(val view: Modo = Modo.SUPERPUESTO, val band: Banda = Banda.CALOR, val zoom: Int = 1, val reading: Resumen? = null, val locks: Bloqueos? = null, val failed: Boolean = false, val tooSlow: Boolean = false)

/** «Ver el aire»: warm air and tiny vibrations, seen as movements of hundredths of a pixel in front of a wall with texture. */
@SuppressLint("NewApi") // [LabEngine.airOffered] is the check
@Composable fun AirScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    if (!LabEngine.airOffered || !state.cameraAllowed) return ToolPage(stringResource(R.string.lab_air), onBack) { item { Box16 {
        Text(stringResource(if (LabEngine.airOffered) R.string.lab_air_camera else R.string.lab_air_old), fontSize = 16.sp)
        if (LabEngine.airOffered) { AccentButton(stringResource(R.string.camera_allow), Modifier.fillMaxWidth(), actions.askCamera); Hint(stringResource(R.string.camera_settings)) }
    } } }
    val context = LocalContext.current
    val desk = remember { AirDesk(context.applicationContext) }
    DisposableEffect(desk) { onDispose { desk.close() } }
    StayAwake()
    AirContent(AirUi(desk.view, desk.band, desk.zoom, desk.reading, desk.locks, desk.failed, desk.tooSlow), onBack, onView = { desk.view = it }, onBand = desk::changeBand, onZoom = desk::changeZoom, onRetry = desk::reopen) { m ->
        // Leaving the app takes the surface away, and with it the camera.
        AndroidView({ SurfaceView(it).apply { holder.addCallback(desk) } }, m)
    }
}

@Composable fun AirContent(ui: AirUi, onBack: () -> Unit, onView: (Modo) -> Unit, onBand: (Banda) -> Unit, onZoom: (Int) -> Unit, onRetry: () -> Unit, picture: @Composable (Modifier) -> Unit) =
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        picture(Modifier.fillMaxSize())
        Column(Modifier.align(Alignment.TopStart).fillMaxWidth().systemBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onClick = onBack)
            Column(Modifier.clip(RoundedCornerShape(16.dp)).background(LevelColors.Card).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val r = ui.reading
                Text(stringResource(when { ui.failed -> R.string.lab_air_failed; r == null -> R.string.lab_air_measuring; r.estado == Estado.CALIBRANDO -> R.string.lab_air_learning; r.estado == Estado.MOVIDO -> R.string.lab_air_moved
                    r.textura < 0.5f -> R.string.lab_air_texture; else -> R.string.lab_air_ready }), color = if (ui.failed) LevelColors.Danger else LevelColors.Text, fontSize = 16.sp)
                if (r != null && r.estado == Estado.LISTO && r.textura >= 0.5f) Text(stringResource(R.string.lab_air_numbers, r.pisoPx, r.maximoPx, r.fps), color = LevelColors.AccentText, fontSize = 14.sp)
                ui.locks?.let { b -> if (!(b.exposicionManual && b.focoFijo && b.sinOis)) Hint(stringResource(R.string.lab_air_auto)) }
                if (ui.tooSlow) Warn(stringResource(R.string.lab_air_slow))
                if (ui.failed) AccentButton(stringResource(R.string.lab_retry), onClick = onRetry)
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().systemBarsPadding().padding(12.dp).clip(RoundedCornerShape(20.dp)).background(LevelColors.Card).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Segmented(listOf(R.string.lab_air_over, R.string.lab_air_map, R.string.lab_air_big).map { stringResource(it) }, VIEWS.indexOf(ui.view), Modifier.fillMaxWidth()) { onView(VIEWS[it]) }
            Segmented(listOf(stringResource(R.string.lab_air_heat), stringResource(R.string.lab_air_shake)), ui.band.ordinal, Modifier.fillMaxWidth()) { onBand(Banda.entries[it]) }
            Segmented(listOf("1×", "2×", "3×"), ui.zoom - 1, Modifier.fillMaxWidth()) { onZoom(it + 1) }
        }
    }

private val VIEWS = listOf(Modo.SUPERPUESTO, Modo.MAPA, Modo.AMPLIFICADO)
