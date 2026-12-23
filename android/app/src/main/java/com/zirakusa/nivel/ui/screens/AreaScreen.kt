package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.AreaState
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors

/**
 * «Área por puntos», a page of its own: the corners of a shape (x, y in metres, as measured with a tape or the metro) or
 * a triangle by its three sides; the m², the perimeter, each side and a drawing. «Guardar» keeps it in Mediciones.
 */
@Composable fun AreaScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val area = state.area
    Column(Modifier.fillMaxSize().topo().systemBarsPadding()) {
        TopRow(stringResource(R.string.area_title), left = {
            RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onClick = onBack)
        }, right = {
            RoundButton(Icons.Outlined.Map, stringResource(R.string.plan_title)) {
                if (area.result.shape != null) state.page = com.zirakusa.nivel.ui.Page.PLAN else actions.toast(R.string.plan_no_shape)
            }
            RoundButton(Icons.Outlined.RestartAlt, stringResource(R.string.area_clear), onClick = area::clear)
            RoundButton(Icons.Outlined.BookmarkAdd, stringResource(R.string.save)) {
                actions.toast(if (state.saveArea() != null) R.string.saved else if (state.measurementsFull) R.string.measurements_full else R.string.area_nothing)
            }
        })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Segmented(listOf(stringResource(R.string.area_points), stringResource(R.string.area_triangle)),
                    if (area.kind == AreaState.Kind.POINTS) 0 else 1, Modifier.fillMaxWidth()) {
                    area.kind = if (it == 0) AreaState.Kind.POINTS else AreaState.Kind.TRIANGLE
                }
            }
            item { AreaResult(area) }
            if (area.kind == AreaState.Kind.POINTS) {
                item { if (area.parsed.size >= 2) ShapeDrawing(area.parsed, Modifier.fillMaxWidth().padding(vertical = 4.dp)) }
                item { Text(stringResource(R.string.area_points_hint) + "\n" + stringResource(R.string.area_metro_points_hint),
                    color = LevelColors.Muted, fontSize = 14.sp) }
                itemsIndexed(area.points) { i, row -> PointRow(i, row, canRemove = area.points.size > 3) { area.removePoint(i) } }
                item {
                    OutlinedButton(area::addPoint, Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Add, null, tint = LevelColors.AccentText)
                        Text(stringResource(R.string.area_add_point), color = LevelColors.Text, modifier = Modifier.padding(start = 6.dp))
                    }
                }
            } else {
                item { Text(stringResource(R.string.area_triangle_hint), color = LevelColors.Muted, fontSize = 14.sp) }
                item { SideFields(area, state.lastMetro) }
            }
            item { area.result.shape?.let { SidesList(area.kind, it) } }
            item { Text(stringResource(R.string.area_metro_hint), color = LevelColors.Muted, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 24.dp)) }
        }
    }
}
