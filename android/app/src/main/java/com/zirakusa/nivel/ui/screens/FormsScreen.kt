package com.zirakusa.nivel.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Forms
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.WorkshopState
import com.zirakusa.nivel.ui.theme.LevelColors

/**
 * «Formularios de medición»: the person makes the fields (measure, angle, number, text, yes/no, choice, several
 * choices, formula) and fills one row per thing measured. Formulas use other fields by name; a measure out of its
 * tolerance shows in red. CSV and PDF are written where the person chooses.
 */
@Composable fun FormsScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val form = state.formOpen?.let { id -> state.formList.firstOrNull { it.id == id } }
    if (form != null) return FormEditor(state, actions, form) { state.formOpen = null }
    var name by remember { mutableStateOf("") }
    ToolPage(stringResource(R.string.forms_title), onBack) {
        item { Box16 {
            TextInput(name, stringResource(R.string.forms_name), Modifier.fillMaxWidth()) { name = it }
            AccentButton(stringResource(R.string.forms_new)) { if (state.formList.size < 100) { state.newForm(name); name = "" } }
        } }
        if (state.formList.isEmpty()) item { Hint(stringResource(R.string.forms_empty)) }
        items(state.formList, key = { it.id }) { f ->
            Box16(Modifier.clickable { state.formOpen = f.id }) {
                Text(f.name, color = LevelColors.Text, fontWeight = FontWeight.SemiBold)
                Hint(stringResource(R.string.forms_counts, f.fields.size, f.rows.size))
            }
        }
    }
}

@Composable private fun FormEditor(state: LevelState, actions: AppActions, form: Forms.Form, onBack: () -> Unit) {
    val unit = state.lengthUnit
    var editing by remember(form.id) { mutableStateOf(form.fields.isEmpty()) }
    fun save(f: Forms.Form) = state.saveForm(f)
    ToolPage(form.name, onBack, right = {
        RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete)) { state.deleteForm(form.id) }
    }) {
        item { Chips(listOf(stringResource(R.string.forms_fill), stringResource(R.string.forms_fields)), if (editing) 1 else 0) { editing = it == 1 } }
        Forms.problems(form).forEach { (label, why) -> item { Text("«$label»: $why", color = Color(0xFFE0533D), fontSize = 13.sp) } }
        if (editing) {
            form.fields.forEachIndexed { i, f -> item(key = "f${f.id}") { FieldEditor(f, onChange = { nf -> save(form.copy(fields = form.fields.toMutableList().also { it[i] = nf })) },
                onDelete = { save(form.copy(fields = form.fields.filterIndexed { j, _ -> j != i })) }) } }
            item { AccentButton(stringResource(R.string.forms_add_field)) {
                if (form.fields.size < Forms.MAX_FIELDS) {
                    val label = "Campo ${form.fields.size + 1}"
                    save(form.copy(fields = form.fields + Forms.Field(Forms.slug(label, form.fields.map { it.id }.toSet()), label, Forms.Type.MEASURE, unit)))
                }
            } }
            item { Hint(stringResource(R.string.forms_formula_hint)) }
        } else {
            form.rows.forEachIndexed { r, row -> item(key = "r$r") { Box16 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("#${r + 1}", Modifier.weight(1f), color = LevelColors.Muted)
                    RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete)) { save(form.copy(rows = form.rows.filterIndexed { j, _ -> j != r })) }
                }
                form.fields.forEach { f ->
                    val cell = Forms.cell(form, row, f, unit)
                    val set: (String) -> Unit = { v -> save(form.copy(rows = form.rows.toMutableList().also { it[r] = row + (f.id to v) })) }
                    CellEditor(f, row[f.id].orEmpty(), cell, set)
                }
            } } }
            item { AccentButton(stringResource(R.string.forms_add_row)) { if (form.rows.size < Forms.MAX_ROWS) save(form.copy(rows = form.rows + emptyMap())) } }
            item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ actions.saveFile("formulario-{date}.csv", "text/csv") { it.write(Forms.csv(form, unit).toByteArray()) } }) { Text(stringResource(R.string.save_csv), color = LevelColors.Text) }
                OutlinedButton({ actions.saveFile("formulario-{date}.pdf", "application/pdf") { formPdf(form, unit, it) } }) { Text(stringResource(R.string.save_pdf), color = LevelColors.Text) }
            } }
        }
    }
}

@Composable private fun CellEditor(f: Forms.Field, raw: String, cell: Forms.Cell, set: (String) -> Unit) {
    val bad = cell.problem != null || cell.outOfTolerance
    when (f.type) {
        Forms.Type.FORMULA -> Text("${f.label}: " + (cell.problem ?: cell.text), color = if (bad) Color(0xFFE0533D) else LevelColors.AccentText, fontWeight = FontWeight.SemiBold)
        Forms.Type.YESNO -> { Hint(f.label); Chips(listOf(stringResource(R.string.yes), stringResource(R.string.no)), when (raw) { "1" -> 0; "0" -> 1; else -> -1 }) { set(if (it == 0) "1" else "0") } }
        Forms.Type.CHOICE -> { Hint(f.label); Chips(f.options, f.options.indexOf(raw)) { set(f.options[it]) } }
        Forms.Type.MULTI -> { Hint(f.label + ": " + cell.text); val chosen = raw.split('|').filter { it.isNotBlank() }
            Chips(f.options, -1) { i -> val o = f.options[i]; set((if (o in chosen) chosen - o else chosen + o).joinToString("|")) } }
        else -> {
            val suffix = if (f.type == Forms.Type.MEASURE) " (${f.unit.symbol})" else if (f.type == Forms.Type.ANGLE) " (°)" else ""
            TextInput(raw, f.label + suffix, Modifier.fillMaxWidth(), max = 200, onChange = set)
            if (bad || (cell.text.isNotEmpty() && cell.text != raw)) Text(cell.problem ?: (cell.text + if (cell.outOfTolerance) " ⚠" else ""),
                color = if (bad) Color(0xFFE0533D) else LevelColors.Muted, fontSize = 13.sp)
        }
    }
}

@Composable private fun FieldEditor(f: Forms.Field, onChange: (Forms.Field) -> Unit, onDelete: () -> Unit) = Box16 {
    val types = Forms.Type.entries
    val names = listOf(R.string.ft_measure, R.string.ft_angle, R.string.ft_number, R.string.ft_text, R.string.ft_yesno, R.string.ft_choice, R.string.ft_multi, R.string.ft_formula)
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextInput(f.label, stringResource(R.string.forms_label), Modifier.weight(1f)) { onChange(f.copy(label = it)) }
        RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete), onClick = onDelete)
    }
    Hint(stringResource(R.string.forms_id, f.id))
    Chips(names.map { stringResource(it) }, types.indexOf(f.type)) { onChange(f.copy(type = types[it])) }
    when (f.type) {
        Forms.Type.MEASURE -> Chips(LengthUnit.entries.map { it.symbol }, LengthUnit.entries.indexOf(f.unit)) { onChange(f.copy(unit = LengthUnit.entries[it])) }
        Forms.Type.FORMULA -> TextInput(f.formula, stringResource(R.string.forms_formula), Modifier.fillMaxWidth(), max = 200) { onChange(f.copy(formula = it)) }
        Forms.Type.CHOICE, Forms.Type.MULTI -> TextInput(f.options.joinToString(", "), stringResource(R.string.forms_options), Modifier.fillMaxWidth(), max = 300) {
            onChange(f.copy(options = it.split(',').map(String::trim).filter(String::isNotEmpty).distinct().take(30)))
        }
        else -> Unit
    }
    if (f.type == Forms.Type.MEASURE || f.type == Forms.Type.ANGLE || f.type == Forms.Type.NUMBER || f.type == Forms.Type.FORMULA) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val k = if (f.type == Forms.Type.MEASURE) f.unit.perMetre else 1.0
        var target by remember(f.id) { mutableStateOf(f.target?.let { com.zirakusa.nivel.data.Calc.plain(it * k) }.orEmpty()) }
        var tol by remember(f.id) { mutableStateOf(f.tolerance?.let { com.zirakusa.nivel.data.Calc.plain(it * k) }.orEmpty()) }
        TextInput(target, stringResource(R.string.forms_target), Modifier.weight(1f), max = 12) { target = it; onChange(f.copy(target = WorkshopState.number(it)?.div(k))) }
        TextInput(tol, stringResource(R.string.forms_tolerance), Modifier.weight(1f), max = 12) { tol = it; onChange(f.copy(tolerance = WorkshopState.number(it)?.div(k)?.let(Math::abs))) }
    }
}

/** The form as a table on A4 pages (landscape), drawn with plain text. */
private fun formPdf(form: Forms.Form, unit: LengthUnit, out: java.io.OutputStream) {
    val doc = android.graphics.pdf.PdfDocument()
    try {
        val w = 842; val h = 595; val margin = 36f; val lineH = 16f
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f; isFakeBoldText = true }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f }
        val bold = Paint(text).apply { isFakeBoldText = true }
        val red = Paint(text).apply { color = 0xFFC0392B.toInt() }
        val colW = (w - 2 * margin) / form.fields.size.coerceAtLeast(1)
        fun clip(s: String, p: Paint): String { var t = s; while (t.isNotEmpty() && p.measureText(t) > colW - 4) t = t.dropLast(1); return t }
        var n = 1; var page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(w, h, n).create()); var y = margin + 16
        fun header() { form.fields.forEachIndexed { i, f -> page.canvas.drawText(clip(f.label, bold), margin + i * colW, y, bold) }; y += lineH }
        page.canvas.drawText(form.name, margin, y, title); y += 24; header()
        form.rows.forEach { row ->
            if (y > h - margin) { doc.finishPage(page); n++; page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(w, h, n).create()); y = margin + 16; header() }
            form.fields.forEachIndexed { i, f -> val c = Forms.cell(form, row, f, unit)
                page.canvas.drawText(clip(c.text, text), margin + i * colW, y, if (c.outOfTolerance || c.problem != null) red else text) }
            y += lineH
        }
        doc.finishPage(page)
        doc.writeTo(out)
    } finally { doc.close() }
}
