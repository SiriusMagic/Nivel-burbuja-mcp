package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.zirakusa.nivel.data.SavedPlans
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Calc
import com.zirakusa.nivel.data.Convert
import com.zirakusa.nivel.data.Cuts
import com.zirakusa.nivel.data.Format
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.Miter
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.WorkshopState
import com.zirakusa.nivel.ui.theme.LevelColors

private fun pct(v: Double) = n1(v * 100) + " %"

@Composable private fun PieceEditor(rows: MutableList<WorkshopState.PieceRow>, twoSides: Boolean) {
    rows.forEachIndexed { i, r ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextInput(r.length, stringResource(if (twoSides) R.string.cut_height else R.string.cut_length), Modifier.weight(1f), max = 10) { r.length = it }
            if (twoSides) TextInput(r.width, stringResource(R.string.cut_width), Modifier.weight(1f), max = 10) { r.width = it }
            TextInput(r.quantity, "×", Modifier.weight(0.6f), max = 3) { r.quantity = it }
            TextInput(r.label, stringResource(R.string.cut_label), Modifier.weight(1f), max = 20) { r.label = it }
            if (rows.size > 1) RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete)) { rows.removeAt(i) }
        }
    }
    OutlinedButton({ if (rows.size < 100) rows.add(WorkshopState.PieceRow()) }) { Text(stringResource(R.string.cut_add), color = LevelColors.Text) }
}

/** «Cortes de listón»: pieces on bars of stock, the cut list and the waste. Lengths in mm. */
@Composable fun BoardsScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val w = state.workshop
    val plan = w.inputs(SavedPlans.Kind.BOARDS).let { remember(it) { SavedPlans.boards(it) } }
    ToolPage(stringResource(R.string.boards_title), onBack) {
        item { Hint(stringResource(R.string.cut_mm_hint)) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextInput(w.stock, stringResource(R.string.boards_stock), Modifier.weight(2f), max = 60) { w.stock = it }
            TextInput(w.kerf, stringResource(R.string.cut_kerf), Modifier.weight(1f), max = 6) { w.kerf = it }
        } }
        item { PieceEditor(w.pieces, false) }
        item { SavedPlansBox(state, SavedPlans.Kind.BOARDS) }
        if (plan != null) {
            item { Answer(stringResource(R.string.boards_count, plan.boards.size), stringResource(R.string.cut_waste, pct(plan.waste))) }
            items(plan.boards.size) { i ->
                val b = plan.boards[i]
                Box16 {
                    Text("${i + 1}. ${n1(b.stock)} mm — " + stringResource(R.string.cut_left, n1(b.leftover)), color = LevelColors.Text)
                    val accent = LevelColors.Accent; val line = LevelColors.Lines
                    Canvas(Modifier.fillMaxWidth().height(28.dp)) {
                        drawRect(line, style = Stroke(1.dp.toPx()))
                        var x = 0.0
                        b.pieces.forEach { p ->
                            val x0 = (x / b.stock * size.width).toFloat(); val wpx = (p.length / b.stock * size.width).toFloat()
                            drawRect(accent.copy(alpha = 0.75f), Offset(x0, 0f), Size(wpx, size.height))
                            drawRect(line, Offset(x0, 0f), Size(wpx, size.height), style = Stroke(1.dp.toPx()))
                            x += p.length + plan.kerf
                        }
                    }
                    Text(b.pieces.joinToString(" · ") { "${it.label} ${n1(it.length)}" }, color = LevelColors.Muted, fontSize = 13.sp)
                }
            }
            if (plan.unplaced.isNotEmpty()) item { Hint(stringResource(R.string.cut_unplaced, plan.unplaced.joinToString { it.label })) }
            item { AccentButton(stringResource(R.string.save_csv)) { actions.saveFile("cortes-{date}.csv", "text/csv") { it.write(Cuts.csv(plan).toByteArray()) } } }
        } else item { Hint(stringResource(R.string.cut_empty)) }
    }
}

/** «Cortes de tablero»: rectangles on sheets (strips), drawn, with the waste. Sizes in mm. */
@Composable fun SheetsScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val w = state.workshop
    val plan = w.inputs(SavedPlans.Kind.SHEETS).let { remember(it) { SavedPlans.sheets(it) } }
    ToolPage(stringResource(R.string.sheets_title), onBack) {
        item { Hint(stringResource(R.string.cut_mm_hint)) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextInput(w.sheetWidth, stringResource(R.string.cut_width), Modifier.weight(1f), max = 8) { w.sheetWidth = it }
            TextInput(w.sheetHeight, stringResource(R.string.cut_height), Modifier.weight(1f), max = 8) { w.sheetHeight = it }
            TextInput(w.kerf, stringResource(R.string.cut_kerf), Modifier.weight(1f), max = 6) { w.kerf = it }
        } }
        item {
            Chips(listOf(stringResource(R.string.sheets_rotate), stringResource(R.string.sheets_grain)), if (w.rotate) 0 else 1) { w.rotate = it == 0 }
            Chips(listOf(stringResource(R.string.sheets_save), stringResource(R.string.sheets_horizontal), stringResource(R.string.sheets_vertical)), w.way.ordinal) { w.way = Cuts.Way.entries[it] }
        }
        item { PieceEditor(w.parts, true) }
        item { SavedPlansBox(state, SavedPlans.Kind.SHEETS) }
        if (plan != null) {
            item { Answer(stringResource(R.string.sheets_count, plan.sheets.size), stringResource(R.string.cut_waste, pct(plan.waste))) }
            items(plan.sheets.size) { i ->
                val s = plan.sheets[i]
                Box16 {
                    Text("${i + 1}. ${n1(plan.width)} × ${n1(plan.height)} mm", color = LevelColors.Text)
                    val accent = LevelColors.Accent; val line = LevelColors.Lines
                    Canvas(Modifier.fillMaxWidth().aspectRatio((plan.width / plan.height).toFloat().coerceIn(0.3f, 4f))) {
                        val k = size.width / plan.width.toFloat()
                        drawRect(line, style = Stroke(1.dp.toPx()))
                        s.placed.forEach { p ->
                            val o = Offset(p.x.toFloat() * k, p.y.toFloat() * k); val z = Size(p.width.toFloat() * k, p.height.toFloat() * k)
                            drawRect(accent.copy(alpha = 0.7f), o, z); drawRect(line, o, z, style = Stroke(1.dp.toPx()))
                        }
                    }
                    Text(s.placed.joinToString(" · ") { "${it.part.label}${if (it.rotated) "↻" else ""}" }, color = LevelColors.Muted, fontSize = 13.sp)
                }
            }
            if (plan.unplaced.isNotEmpty()) item { Hint(stringResource(R.string.cut_unplaced, plan.unplaced.joinToString { it.label })) }
            item { AccentButton(stringResource(R.string.save_csv)) { actions.saveFile("tableros-{date}.csv", "text/csv") { it.write(Cuts.csv(plan).toByteArray()) } } }
        } else item { Hint(stringResource(R.string.cut_empty)) }
    }
}

/** «Guardar con nombre»: keeps what the page holds; the plans of this kind below, to open again or delete. */
@Composable internal fun SavedPlansBox(state: LevelState, kind: SavedPlans.Kind) = Box16 {
    var name by remember { mutableStateOf("") }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        TextInput(name, stringResource(R.string.plans_name), Modifier.weight(1f)) { name = it }
        OutlinedButton({ if (state.savePlan(name, kind)) name = "" }) { Text(stringResource(R.string.plans_save), color = LevelColors.Text) }
    }
    // The three pages share the limit, so the one to delete may be in another.
    if (state.plansFull) { FullNote(SavedPlans.MAX); Hint(stringResource(R.string.plans_shared)) }
    state.planList.filter { it.kind == kind }.forEach { e ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(e.name, Modifier.weight(1f).clickable { state.workshop.load(e) }.padding(vertical = 8.dp), color = LevelColors.AccentText)
            RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete)) { state.deletePlan(e.id) }
        }
    }
}
