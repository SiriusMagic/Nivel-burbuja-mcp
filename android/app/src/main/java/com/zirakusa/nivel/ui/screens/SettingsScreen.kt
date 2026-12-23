package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import com.zirakusa.familia.hub.HubIpc
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.SlopeUnit
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.theme.LevelColors
import androidx.compose.runtime.saveable.rememberSaveable
import com.zirakusa.familia.ui.FamiliaPage
import com.zirakusa.familia.ui.FamiliaPageScreen
import com.zirakusa.familia.ui.FamiliaSettingsRows
import com.zirakusa.familia.ui.FamiliaMcp

/**
 * «Ajustes»: calibration, screen, unit, sound and saved measurements, then the family's settings from Stone (module
 * `familia`): Temas y personalización, Pantalla inmersiva, Idioma, Modo MCP (opens Arka), Opiniones y sugerencias and
 * Sobre Nivel.
 */
@Composable fun SettingsScreen(state: LevelState, actions: AppActions) {
    var page by rememberSaveable { mutableStateOf<FamiliaPage?>(null) }
    // Arka asked for the connection: its page, where only the person turns it on.
    androidx.compose.runtime.LaunchedEffect(state.openHub) { if (state.openHub) { page = FamiliaPage.HUB; state.openHub = false } }
    page?.let { shown ->
        FamiliaPageScreen(shown, { page = it }) { AppLook(state.themeMode, state.accent, state::changeTheme, state::changeAccent) }
        return
    }
    Column(Modifier.fillMaxSize().background(LevelColors.Background).statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.settings), Modifier.padding(start = 4.dp, top = 8.dp), fontSize = 28.sp)
        Group {
            Item(stringResource(R.string.reset_calibration), stringResource(R.string.reset_calibration_hint)) {
                state.resetCalibration(); actions.toast(R.string.reset_done)
            }
            HorizontalDivider(color = LevelColors.Chip)
            SwitchItem(stringResource(R.string.keep_screen_on), stringResource(R.string.keep_screen_on_hint), state.keepScreenOn, state::changeKeepScreenOn)
            HorizontalDivider(color = LevelColors.Chip)
            SwitchItem(stringResource(R.string.sound), stringResource(R.string.sound_hint), state.sound, state::changeSound)
        }
        Group {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.slope_unit), fontSize = 17.sp)
                Segmented(listOf(R.string.unit_degrees, R.string.unit_percent, R.string.unit_mm).map { stringResource(it) }, state.unit.ordinal,
                    Modifier.fillMaxWidth()) { state.changeUnit(SlopeUnit.entries[it]) }
                Text(stringResource(R.string.length_unit), fontSize = 17.sp)
                val units = com.zirakusa.nivel.data.LengthUnit.entries
                Chips(units.map { it.symbol }, units.indexOf(state.lengthUnit)) { state.changeLengthUnit(units[it]) }
            }
        }
        Group { Item(stringResource(R.string.measurements), state.measurements.size.toString()) { state.page = Page.MEASUREMENTS } }
        val status = stringResource(if (HubIpc.enabled) com.zirakusa.familia.R.string.familia_hub_status_on else R.string.mcp_status_off)
        FamiliaSettingsRows({ page = it }, FamiliaMcp(HubIpc.enabled, status, ipc = true) { page = FamiliaPage.HUB })
    }
}
