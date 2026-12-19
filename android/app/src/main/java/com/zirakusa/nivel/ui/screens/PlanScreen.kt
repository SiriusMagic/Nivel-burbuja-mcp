package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.PlanExport
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Plan
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors

/**
 * «Plano»: the shape of Área por puntos drawn as a room plan (grid, sides, corners, totals). With the ceiling height it
 * adds the walls' m² and the volume. Saved as an image, a PDF or an SVG wherever the person picks: nothing is sent.
 */
@Composable fun PlanScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val area = state.area
    val words = Plan.Words(stringResource(R.string.plan_perimeter), stringResource(R.string.plan_walls),
        stringResource(R.string.plan_ceiling_at), stringResource(R.string.plan_volume))
    val drawingTitle = area.planTitle.trim().ifEmpty { stringResource(R.string.plan_default_title) }.take(60)
    val drawing = area.plan(drawingTitle, words, state.lengthUnit)
    Column(Modifier.fillMaxSize().topo().systemBarsPadding()) {
        TopRow(stringResource(R.string.plan_title), left = {
            RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onClick = onBack)
        })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Number(area.planTitle, stringResource(R.string.plan_name), Modifier.weight(1.6f), text = true) { area.planTitle = it }
                    Number(area.planHeight, stringResource(R.string.plan_height), Modifier.weight(1f)) { area.planHeight = it }
                }
            }
            item {
                Text(stringResource(R.string.plan_height_hint, com.zirakusa.nivel.data.Units.length(state.ceilingHeight, state.lengthUnit)),
                    color = LevelColors.Muted, fontSize = 13.sp)
            }
            if (drawing == null) item { Text(stringResource(R.string.plan_no_shape), color = LevelColors.Text) }
            else {
                item {
                    Canvas(Modifier.fillMaxWidth().aspectRatio((Plan.WIDTH / Plan.HEIGHT).toFloat()).clip(RoundedCornerShape(12.dp))) {
                        drawIntoCanvas { PlanExport.paint(it.nativeCanvas, drawing, (size.width / Plan.WIDTH).toFloat()) }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlanExport.Kind.entries.forEach { kind ->
                            Button(onClick = { actions.saveFile("plano-{date}.${kind.extension}", kind.mime) { PlanExport.write(kind, drawing, it, area.dxf(drawingTitle)) } },
                                modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LevelColors.Accent, contentColor = LevelColors.OnAccent)) {
                                Text(kind.extension.uppercase())
                            }
                        }
                    }
                }
                item { Text(stringResource(R.string.plan_save_hint), color = LevelColors.Muted, fontSize = 13.sp) }
            }
            item { Box(Modifier.padding(bottom = 24.dp)) { OpeningsEditor(area) } }
        }
    }
}
