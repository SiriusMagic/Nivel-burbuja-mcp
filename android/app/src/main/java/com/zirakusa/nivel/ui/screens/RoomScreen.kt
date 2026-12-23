package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Build
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.Room
import com.zirakusa.nivel.data.Units
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.theme.LevelColors

/** «Habitación a mano»: the walls one by one with the arrows; the last one closes itself and it goes on to the plan. */
@Composable fun RoomScreen(state: LevelState, onBack: () -> Unit) {
    val b = state.build; val unit = state.lengthUnit; val r = b.room; val shape = r.shape
    ToolPage(stringResource(R.string.room_title), onBack) {
        if (b.walls.isEmpty()) item { Box16 { Hint(stringResource(R.string.room_hint)) } }
        else item { Box16 {
            SketchView(sketch(r), Modifier.fillMaxWidth().height(240.dp)) { key -> if (key.startsWith("w")) key.drop(1).toDouble().let { Units.length(it, unit) } else null }
            if (shape != null) {
                Text(Units.area(shape.area, Build.System.of(unit).base), color = LevelColors.AccentText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.room_totals, Units.length(shape.perimeter, unit)), color = LevelColors.Text, fontSize = 15.sp)
                Text(if (r.closing == 0.0) stringResource(R.string.room_closed) else stringResource(R.string.room_closing, Units.length(r.closing, unit)), color = LevelColors.Muted, fontSize = 14.sp)
                b.metres(b.roomHeight, unit)?.let { h -> Text(stringResource(R.string.room_walls, Units.area(Room.wallArea(shape, h), Build.System.of(unit).base), Units.volume(Room.volume(shape, h), Build.System.of(unit).base)), color = LevelColors.Text, fontSize = 15.sp) }
            } else if (b.walls.size >= 3) Text(stringResource(R.string.room_bad), color = LevelColors.Danger, fontSize = 14.sp)
        } }
        item { Box16 {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Emt.Dir.LEFT, Emt.Dir.UP, Emt.Dir.DOWN, Emt.Dir.RIGHT).forEach { d ->
                    val on = b.wallDir == d; val name = stringResource(dirName(d))
                    Box(Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(18.dp)).background(if (on) LevelColors.Accent else LevelColors.Chip).semantics { contentDescription = name }.clickable(onClickLabel = name) { b.wallDir = d },
                        contentAlignment = Alignment.Center) { DirIcon(d, if (on) LevelColors.OnAccent else LevelColors.Text, Modifier.size(38.dp)) }
                }
            }
            LengthInput(b.wallLength, stringResource(R.string.emt_length, unit.symbol), Modifier.fillMaxWidth()) { b.wallLength = it }
            if (Build.System.of(unit).imperial) Fractions(b.wallLength) { b.wallLength = it }
            AccentButton(stringResource(R.string.room_add), Modifier.fillMaxWidth().height(54.dp)) { b.addWall(unit) }
            if (b.walls.size >= Room.MAX_WALLS) FullNote(Room.MAX_WALLS)
        } }
        if (b.walls.isNotEmpty()) item { Box16 {
            b.walls.forEachIndexed { i, w -> Row(verticalAlignment = Alignment.CenterVertically) {
                DirIcon(w.dir, LevelColors.AccentText, Modifier.size(24.dp))
                Text(stringResource(dirName(w.dir)) + " " + Units.length(w.length, unit), Modifier.weight(1f).padding(start = 10.dp), color = LevelColors.Text, fontSize = 16.sp)
                RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete)) { b.walls.removeAt(i) }
            } }
            LengthInput(b.roomHeight, stringResource(R.string.room_height, unit.symbol), Modifier.fillMaxWidth()) { b.roomHeight = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (shape != null) AccentButton(stringResource(R.string.room_to_plan), Modifier.weight(1f)) {
                    state.area.room(r.corners, b.metres(b.roomHeight, unit)); state.page = Page.PLAN }
                OutlinedButton({ b.walls.clear() }, Modifier.weight(1f)) { Text(stringResource(R.string.emt_new), color = LevelColors.Text) }
            }
        } }
        item { Text("", Modifier.padding(bottom = 16.dp)) }
    }
}

/** The room seen from above, up on the page being «arriba»; the wall that closes it is thin. */
private fun sketch(r: Room.Result) = Build.draw {
    val c = r.corners; val k = 100 / maxOf(c.maxOf { it.x } - c.minOf { it.x }, c.maxOf { it.y } - c.minOf { it.y }, 0.01)
    val p = c.map { it.x * k to -it.y * k }
    if (r.shape != null) poly(*p.toTypedArray(), fill = true)
    val n = if (r.closing == 0.0) c.size else c.size - 1
    for (i in 0 until n) { val a = p[i]; val z = p[(i + 1) % p.size]; if (a == z) continue; line(a.first, a.second, z.first, z.second); dim(a.first, a.second, z.first, z.second, "w" + kotlin.math.hypot(c[(i + 1) % c.size].x - c[i].x, c[(i + 1) % c.size].y - c[i].y)) }
    if (r.closing > 0 && c.size > 2) line(p.last().first, p.last().second, p[0].first, p[0].second, soft = true)
    ring(p[0].first, p[0].second, 2.0, fill = true, strong = true)
}
