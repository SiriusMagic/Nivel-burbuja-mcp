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
import com.zirakusa.nivel.data.FormReport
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

/** The report drawn on PDF pages, as [FormReport] lays it out. */
private fun formPdf(form: Forms.Form, unit: LengthUnit, out: java.io.OutputStream) {
    val paints = FormReport.Style.entries.associateWith { st ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = when (st) { FormReport.Style.TITLE -> 18f; FormReport.Style.BODY -> 12f; else -> 10f }
            isFakeBoldText = st == FormReport.Style.TITLE || st == FormReport.Style.HEADER
            if (st == FormReport.Style.WARN) color = 0xFFC0392B.toInt()
        }
    }
    val doc = android.graphics.pdf.PdfDocument()
    try {
        FormReport.pages(form, unit) { t, st -> paints.getValue(st).measureText(t) }.forEachIndexed { n, p ->
            val page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(FormReport.WIDTH, FormReport.HEIGHT, n + 1).create())
            p.items.forEach { page.canvas.drawText(it.text, it.x, it.y, paints.getValue(it.style)) }
            doc.finishPage(page)
        }
        doc.writeTo(out)
    } finally { doc.close() }
}
