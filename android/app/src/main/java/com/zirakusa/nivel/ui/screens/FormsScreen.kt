package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors

/**
 * «Formularios de medición»: the person makes the fields (measure, angle, number, text, yes/no, choice, several
 * choices, formula, conversion) and fills one row per thing measured. Formulas use other fields by name; a measure out
 * of its tolerance shows in red; a locked field cannot be changed. Rows and fields can be duplicated, copied and pasted.
 * CSV and a PDF report (with optional cover and conclusion) are written where the person chooses.
 */
@Composable fun FormsScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val form = state.formOpen?.let { id -> state.formList.firstOrNull { it.id == id } }
    if (form != null) return FormEditor(state, actions, form) { state.formOpen = null }
    var name by remember { mutableStateOf("") }
    ToolPage(stringResource(R.string.forms_title), onBack) {
        item { Box16 {
            TextInput(name, stringResource(R.string.forms_name), Modifier.fillMaxWidth()) { name = it }
            AccentButton(stringResource(R.string.forms_new)) { if (state.newForm(name) != null) name = "" }
            if (state.formsFull) FullNote(com.zirakusa.nivel.data.FormStore.MAX)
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

private val RED = Color(0xFFE0533D)

@Composable private fun FormEditor(state: LevelState, actions: AppActions, form: Forms.Form, onBack: () -> Unit) {
    val unit = state.lengthUnit
    var tab by remember(form.id) { mutableIntStateOf(if (form.fields.isEmpty()) 1 else 0) }
    fun save(f: Forms.Form) = state.saveForm(f)
    ToolPage(form.name, onBack, right = {
        RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete)) { state.deleteForm(form.id) }
    }) {
        item { Chips(listOf(R.string.forms_fill, R.string.forms_fields, R.string.forms_report).map { stringResource(it) }, tab) { tab = it } }
        Forms.problems(form).forEach { (label, why) -> item { Text("«$label»: $why", color = RED, fontSize = 13.sp) } }
        when (tab) {
            1 -> {
                form.fields.forEachIndexed { i, f -> item(key = "f${f.id}") { FieldEditor(form, f,
                    onChange = { nf -> save(form.copy(fields = form.fields.toMutableList().also { it[i] = nf })) },
                    onDelete = { save(form.copy(fields = form.fields.filterIndexed { j, _ -> j != i })) },
                    onDuplicate = { save(Forms.duplicateField(form, f)) },
                    onCopy = { state.copiedField = f; actions.toast(R.string.copied) }) } }
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentButton(stringResource(R.string.forms_add_field)) {
                        if (form.fields.size < Forms.MAX_FIELDS) {
                            val label = "Campo ${form.fields.size + 1}"
                            save(form.copy(fields = form.fields + Forms.Field(Forms.slug(label, form.fields.map { it.id }.toSet()), label, Forms.Type.MEASURE, unit)))
                        }
                    }
                    state.copiedField?.let { c -> OutlinedButton({ save(Forms.pasteField(form, c)) }) {
                        Text(stringResource(R.string.forms_paste_field), color = LevelColors.Text) } }
                } }
                item { Hint(stringResource(R.string.forms_formula_hint)) }
            }
            2 -> item { FormReport(state, actions, form) }
            else -> {
                form.rows.forEachIndexed { r, row -> item(key = "r$r") { Box16 {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("#${r + 1}", Modifier.weight(1f), color = LevelColors.Muted)
                        RoundButton(Icons.Outlined.FileCopy, stringResource(R.string.forms_duplicate)) { save(Forms.duplicateRow(form, r)) }
                        RoundButton(Icons.Outlined.ContentCopy, stringResource(R.string.copy)) { state.copiedRow = row; actions.toast(R.string.copied) }
                        state.copiedRow?.let { c -> RoundButton(Icons.Outlined.ContentPaste, stringResource(R.string.forms_paste)) { save(Forms.pasteRow(form, r, c)) } }
                        RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete)) { save(form.copy(rows = form.rows.filterIndexed { j, _ -> j != r })) }
                    }
                    form.fields.forEach { f ->
                        val cell = Forms.cell(form, row, f, unit)
                        val set: (String) -> Unit = { v -> if (!f.locked) save(form.copy(rows = form.rows.toMutableList().also { it[r] = row + (f.id to v) })) }
                        CellEditor(f, row[f.id].orEmpty(), cell, set)
                    }
                } } }
                item { AccentButton(stringResource(R.string.forms_add_row)) { if (form.rows.size < Forms.MAX_ROWS) save(form.copy(rows = form.rows + emptyMap())) } }
                item { OutlinedButton({ actions.saveFile("formulario-{date}.csv", "text/csv") { it.write(Forms.csv(form, unit).toByteArray()) } }) {
                    Text(stringResource(R.string.save_csv), color = LevelColors.Text) } }
            }
        }
    }
}

@Composable private fun CellEditor(f: Forms.Field, raw: String, cell: Forms.Cell, set: (String) -> Unit) {
    val bad = cell.problem != null || cell.outOfTolerance
    val lock = if (f.locked) " 🔒" else ""
    when (f.type) {
        Forms.Type.FORMULA, Forms.Type.CONVERSION -> Text("${f.label}: " + (cell.problem ?: cell.text), color = if (bad) RED else LevelColors.AccentText, fontWeight = FontWeight.SemiBold)
        Forms.Type.YESNO -> { Hint(f.label + lock); Chips(listOf(stringResource(R.string.yes), stringResource(R.string.no)), when (raw) { "1" -> 0; "0" -> 1; else -> -1 }) { set(if (it == 0) "1" else "0") } }
        Forms.Type.CHOICE -> { Hint(f.label + lock); Chips(f.options, f.options.indexOf(raw)) { set(f.options[it]) } }
        Forms.Type.MULTI -> { Hint(f.label + lock + ": " + cell.text); val chosen = raw.split('|').filter { it.isNotBlank() }
            Chips(f.options, -1) { i -> val o = f.options[i]; set((if (o in chosen) chosen - o else chosen + o).joinToString("|")) } }
        else -> {
            val suffix = if (f.type == Forms.Type.MEASURE) " (${f.unit.symbol})" else if (f.type == Forms.Type.ANGLE) " (°)" else ""
            if (f.locked) Text("${f.label}$suffix$lock: ${cell.text}", color = LevelColors.Text)
            else TextInput(raw, f.label + suffix, Modifier.fillMaxWidth(), max = 200, onChange = set)
            if (f.note.isNotBlank()) Hint(f.note)
            if (bad || (!f.locked && cell.text.isNotEmpty() && cell.text != raw)) Text(cell.problem ?: (cell.text + if (cell.outOfTolerance) " ⚠" else ""),
                color = if (bad) RED else LevelColors.Muted, fontSize = 13.sp)
        }
    }
}

@Composable private fun FieldEditor(form: Forms.Form, f: Forms.Field, onChange: (Forms.Field) -> Unit, onDelete: () -> Unit, onDuplicate: () -> Unit, onCopy: () -> Unit) = Box16 {
    val types = Forms.Type.entries
    val names = listOf(R.string.ft_measure, R.string.ft_angle, R.string.ft_number, R.string.ft_text, R.string.ft_yesno, R.string.ft_choice,
        R.string.ft_multi, R.string.ft_formula, R.string.ft_conversion)
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (f.locked) Text(f.label, Modifier.weight(1f), color = LevelColors.Text, fontWeight = FontWeight.SemiBold)
        else TextInput(f.label, stringResource(R.string.forms_label), Modifier.weight(1f)) { onChange(f.copy(label = it)) }
        RoundButton(if (f.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen, stringResource(R.string.forms_lock), on = f.locked) { onChange(f.copy(locked = !f.locked)) }
        RoundButton(Icons.Outlined.FileCopy, stringResource(R.string.forms_duplicate), onClick = onDuplicate)
        RoundButton(Icons.Outlined.ContentCopy, stringResource(R.string.copy), onClick = onCopy)
        if (!f.locked) RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete), onClick = onDelete)
    }
    Hint(stringResource(R.string.forms_id, f.id))
    if (f.locked) { Hint(stringResource(R.string.forms_locked_hint)); return@Box16 }
    FieldOptions(form, f, types, names, onChange)
}
