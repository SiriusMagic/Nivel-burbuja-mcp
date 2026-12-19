package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Plan
import com.zirakusa.nivel.ui.AreaState
import com.zirakusa.nivel.ui.theme.LevelColors

/** «Plano» › Puertas y ventanas: the walls' thickness, then each opening by its side, kind, distance and width. */
@Composable fun OpeningsEditor(area: AreaState) {
    val corners = area.corners ?: return
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LevelColors.Card).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.plan_openings), fontSize = 17.sp)
        Number(area.wall, stringResource(R.string.plan_wall), Modifier.fillMaxWidth()) { area.wall = it }
        // Sides as «A–B», «B–C»…
        Chips(corners.indices.map { "${Plan.letter(it)}–${Plan.letter((it + 1) % corners.size)}" }, area.openingSide.coerceAtMost(corners.lastIndex)) { area.openingSide = it }
        Segmented(listOf(stringResource(R.string.plan_door), stringResource(R.string.plan_window)), area.openingKind.ordinal, Modifier.fillMaxWidth()) {
            area.openingKind = Plan.OpeningKind.entries[it]
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Number(area.openingOffset, stringResource(R.string.plan_offset), Modifier.weight(1f)) { area.openingOffset = it }
            Number(area.openingWidth, stringResource(R.string.plan_opening_width), Modifier.weight(1f)) { area.openingWidth = it }
        }
        OutlinedButton({ if (!area.addOpening()) android.widget.Toast.makeText(context, R.string.plan_opening_no_fit, android.widget.Toast.LENGTH_SHORT).show() },
            Modifier.fillMaxWidth()) { Text(stringResource(R.string.plan_add_opening), color = LevelColors.Text) }
        area.openings.forEachIndexed { i, o ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(if (o.kind == Plan.OpeningKind.DOOR) R.string.plan_door else R.string.plan_window) +
                    " · ${Plan.letter(o.side)}–${Plan.letter((o.side + 1) % corners.size)} · ${com.zirakusa.nivel.data.Format.metres(o.offset)} + ${com.zirakusa.nivel.data.Format.metres(o.width)}",
                    Modifier.weight(1f), color = LevelColors.Text, fontSize = 14.sp)
                IconButton({ area.openings.removeAt(i) }) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.delete), tint = LevelColors.Muted) }
            }
        }
        Text(stringResource(R.string.plan_openings_hint), color = LevelColors.Muted, fontSize = 13.sp)
    }
}
