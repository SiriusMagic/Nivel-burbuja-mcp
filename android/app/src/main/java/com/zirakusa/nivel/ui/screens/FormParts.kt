package com.zirakusa.nivel.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Calc
import com.zirakusa.nivel.data.Forms
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.WorkshopState
import com.zirakusa.nivel.ui.theme.LevelColors

/** A field's type and what goes with it: unit, formula or source, options, target and tolerance, instructions. */
@Composable internal fun FieldOptions(form: Forms.Form, f: Forms.Field, types: List<Forms.Type>, names: List<Int>, onChange: (Forms.Field) -> Unit) {
    Chips(names.map { stringResource(it) }, types.indexOf(f.type)) { onChange(f.copy(type = types[it])) }
    when (f.type) {
        Forms.Type.MEASURE -> Chips(LengthUnit.entries.map { it.symbol }, LengthUnit.entries.indexOf(f.unit)) { onChange(f.copy(unit = LengthUnit.entries[it])) }
        Forms.Type.FORMULA -> TextInput(f.formula, stringResource(R.string.forms_formula), Modifier.fillMaxWidth(), max = 200) { onChange(f.copy(formula = it)) }
        Forms.Type.CONVERSION -> {
            val sources = form.fields.filter { it.id != f.id && it.type != Forms.Type.TEXT && it.type != Forms.Type.CHOICE && it.type != Forms.Type.MULTI }
            Hint(stringResource(R.string.forms_conversion_from))
            Chips(sources.map { it.label }, sources.indexOfFirst { it.id == f.formula }) { onChange(f.copy(formula = sources[it].id)) }
            Hint(stringResource(R.string.forms_conversion_to))
            Chips(LengthUnit.entries.map { it.symbol }, LengthUnit.entries.indexOf(f.unit)) { onChange(f.copy(unit = LengthUnit.entries[it])) }
        }
        Forms.Type.CHOICE, Forms.Type.MULTI -> TextInput(f.options.joinToString(", "), stringResource(R.string.forms_options), Modifier.fillMaxWidth(), max = 300) {
            onChange(f.copy(options = it.split(',').map(String::trim).filter(String::isNotEmpty).distinct().take(30)))
        }
        else -> Unit
    }
    if (f.type == Forms.Type.MEASURE || f.type == Forms.Type.ANGLE || f.type == Forms.Type.NUMBER || f.type == Forms.Type.FORMULA) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val k = if (f.type == Forms.Type.MEASURE) f.unit.perMetre else 1.0
        var target by remember(f.id) { mutableStateOf(f.target?.let { Calc.plain(it * k) }.orEmpty()) }
        var tol by remember(f.id) { mutableStateOf(f.tolerance?.let { Calc.plain(it * k) }.orEmpty()) }
        TextInput(target, stringResource(R.string.forms_target), Modifier.weight(1f), max = 12) { target = it; onChange(f.copy(target = WorkshopState.number(it)?.div(k))) }
        TextInput(tol, stringResource(R.string.forms_tolerance), Modifier.weight(1f), max = 12) { tol = it; onChange(f.copy(tolerance = WorkshopState.number(it)?.div(k)?.let(Math::abs))) }
    }
    TextInput(f.note, stringResource(R.string.forms_note), Modifier.fillMaxWidth(), max = 200) { onChange(f.copy(note = it)) }
}

/** «Informe»: optional cover and conclusion texts, then the PDF. */
@Composable internal fun FormReport(state: LevelState, actions: AppActions, form: Forms.Form) = Box16 {
    var cover by remember(form.id) { mutableStateOf(form.cover) }
    var end by remember(form.id) { mutableStateOf(form.conclusion) }
    Hint(stringResource(R.string.forms_report_hint))
    TextInput(cover, stringResource(R.string.forms_cover), Modifier.fillMaxWidth(), max = 600) { cover = it; state.saveForm(form.copy(cover = it)) }
    TextInput(end, stringResource(R.string.forms_conclusion), Modifier.fillMaxWidth(), max = 600) { end = it; state.saveForm(form.copy(conclusion = it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AccentButton(stringResource(R.string.save_pdf)) { val u = state.lengthUnit; actions.saveFile("informe-{date}.pdf", "application/pdf") { formPdf(form, u, it) } }
        OutlinedButton({ actions.saveFile("formulario-{date}.csv", "text/csv") { it.write(Forms.csv(form, state.lengthUnit).toByteArray()) } }) {
            Text(stringResource(R.string.save_csv), color = LevelColors.Text) }
    }
}

private const val ROWS_PER_PAGE = 28

/** The report on A4 pages (landscape): cover, the table (header on each page), conclusion; plain text. */
private fun formPdf(form: Forms.Form, unit: LengthUnit, out: java.io.OutputStream) {
    val doc = android.graphics.pdf.PdfDocument()
    try {
        val w = 842; val h = 595; val margin = 36f; val lineH = 16f
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 18f; isFakeBoldText = true }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f }
        val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f }
        val bold = Paint(text).apply { isFakeBoldText = true }
        val red = Paint(text).apply { color = 0xFFC0392B.toInt() }
        val colW = (w - 2 * margin) / form.fields.size.coerceAtLeast(1)
        fun clip(s: String, p: Paint, max: Float = colW - 4): String { var t = s; while (t.isNotEmpty() && p.measureText(t) > max) t = t.dropLast(1); return t }
        fun paragraph(c: android.graphics.Canvas, body: String, top: Float) {
            var y = top
            body.split('\n').forEach { para ->
                var line = ""
                para.split(' ').forEach { word -> val next = if (line.isEmpty()) word else "$line $word"
                    if (big.measureText(next) > w - 2 * margin && line.isNotEmpty()) { c.drawText(line, margin, y, big); y += 18f; line = word } else line = next }
                c.drawText(clip(line, big, w - 2 * margin), margin, y, big); y += 22f
            }
        }
        Forms.reportPages(form, ROWS_PER_PAGE).forEachIndexed { n, p ->
            val page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(w, h, n + 1).create())
            val c = page.canvas
            c.drawText(form.name, margin, margin + 16, title)
            when (p) {
                Forms.Page.Cover -> paragraph(c, form.cover, margin + 56)
                Forms.Page.Conclusion -> paragraph(c, form.conclusion, margin + 56)
                is Forms.Page.Table -> {
                    var y = margin + 46
                    form.fields.forEachIndexed { i, f -> c.drawText(clip(f.label, bold), margin + i * colW, y, bold) }; y += lineH
                    (p.from until p.to).forEach { r ->
                        val row = form.rows[r]
                        form.fields.forEachIndexed { i, f -> val cell = Forms.cell(form, row, f, unit)
                            c.drawText(clip(cell.text, text), margin + i * colW, y, if (cell.outOfTolerance || cell.problem != null) red else text) }
                        y += lineH
                    }
                }
            }
            c.drawText("Herramientas · ${n + 1}", margin, h - 18f, text)
            doc.finishPage(page)
        }
        doc.writeTo(out)
    } finally { doc.close() }
}
