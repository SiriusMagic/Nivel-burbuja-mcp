package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.MaterialStore
import com.zirakusa.nivel.data.ProjectStore
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.Page
import com.zirakusa.nivel.ui.theme.LevelColors

@Composable private fun Tick(on: Boolean, onChange: () -> Unit) = Checkbox(on, { onChange() }, colors = CheckboxDefaults.colors(checkedColor = LevelColors.Accent, checkmarkColor = LevelColors.OnAccent, uncheckedColor = LevelColors.Muted))

/** «Lista de materiales»: typed here or sent by a calculator, ticked as it is bought, shared as a CSV. */
@Composable fun MaterialsScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val b = state.build
    var name by remember { mutableStateOf("") }; var quantity by remember { mutableStateOf("") }
    val head = listOf("✓", stringResource(R.string.materials_name), stringResource(R.string.materials_qty), stringResource(R.string.materials_from))
    ToolPage(stringResource(R.string.materials_title), onBack, right = {
        if (b.materials.isNotEmpty()) RoundButton(Icons.Outlined.Share, stringResource(R.string.materials_share)) { actions.shareFile("materiales-{date}.csv", "text/csv") { it.write(("\uFEFF" + MaterialStore.csv(b.materials, head)).toByteArray()) } }
    }) {
        item { Box16 {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextInput(name, stringResource(R.string.materials_name), Modifier.weight(2f), max = 80) { name = it }
                TextInput(quantity, stringResource(R.string.materials_qty), Modifier.weight(1f), max = 40) { quantity = it }
            }
            AccentButton(stringResource(R.string.materials_add), Modifier.fillMaxWidth()) { if (b.addMaterial(name, quantity)) { name = ""; quantity = "" } }
            if (b.materialsFull) FullNote(MaterialStore.MAX)
        } }
        if (b.materials.isEmpty()) item { Hint(stringResource(R.string.materials_empty)) }
        items(b.materials, key = { it.id }) { m ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(LevelColors.Card).clickable { b.toggleMaterial(m.id) }.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Tick(m.done) { b.toggleMaterial(m.id) }
                Column(Modifier.weight(1f)) {
                    Text(m.name, color = if (m.done) LevelColors.Muted else LevelColors.Text, fontSize = 16.sp, textDecoration = if (m.done) TextDecoration.LineThrough else null)
                    if (m.from.isNotEmpty()) Text(m.from, color = LevelColors.Muted, fontSize = 12.sp)
                }
                Text(m.quantity, color = LevelColors.AccentText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                RoundButton(Icons.Outlined.Delete, stringResource(R.string.delete)) { b.deleteMaterial(m.id) }
            }
        }
        if (b.materials.any { it.done }) item { OutlinedButton({ b.clearMaterials() }) { Text(stringResource(R.string.materials_clear), color = LevelColors.Text) } }
        item { Text("", Modifier.padding(bottom = 16.dp)) }
    }
}

/** Something saved, as a project shows it. */
private class Thing(val ref: ProjectStore.Ref, val name: String, val open: () -> Unit)

@Composable private fun things(state: LevelState): List<Thing> {
    val modes = listOf(R.string.mode_level, R.string.mode_plumb, R.string.mode_incline, R.string.mode_distance, R.string.mode_area, R.string.lab_sonar, R.string.lab_motor, R.string.lab_motion).map { stringResource(it) }
    val b = state.build
    fun ref(k: ProjectStore.Kind, id: Long) = ProjectStore.Ref(k, id)
    return state.emt.saved.map { e -> Thing(ref(ProjectStore.Kind.EMT, e.id), "${e.name} · ${e.job.size.label}″") { state.emt.load(e); state.page = Page.EMT } } +
        state.planList.map { p -> Thing(ref(ProjectStore.Kind.PLAN, p.id), p.name) { state.workshop.load(p); state.page = when (p.kind) { com.zirakusa.nivel.data.SavedPlans.Kind.BOARDS -> Page.BOARDS; com.zirakusa.nivel.data.SavedPlans.Kind.SHEETS -> Page.SHEETS; else -> Page.MITER } } } +
        state.formList.map { f -> Thing(ref(ProjectStore.Kind.FORM, f.id), f.name) { state.formOpen = f.id; state.page = Page.FORMS } } +
        state.measurements.map { m -> Thing(ref(ProjectStore.Kind.MEASUREMENT, m.id), modes[when (m.mode) { com.zirakusa.nivel.data.Mode.LEVEL -> 0; com.zirakusa.nivel.data.Mode.PLUMB -> 1; com.zirakusa.nivel.data.Mode.INCLINE -> 2; com.zirakusa.nivel.data.Mode.DISTANCE -> 3; com.zirakusa.nivel.data.Mode.AREA -> 4
            com.zirakusa.nivel.data.Mode.SONAR -> 5; com.zirakusa.nivel.data.Mode.MOTOR -> 6; com.zirakusa.nivel.data.Mode.MOTION -> 7 }] + " · " +
            java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(m.at))) { state.page = Page.MEASUREMENTS } } +
        state.captureList.filter { !it.isFolder && it.deleted == null }.map { c -> Thing(ref(ProjectStore.Kind.CAPTURE, c.id), c.title) { state.captureFolder = c.folder; state.captureOpen = c.id; state.page = Page.CAPTURES } } +
        b.materials.map { m -> Thing(ref(ProjectStore.Kind.MATERIAL, m.id), "${m.name} ${m.quantity}".trim()) { state.page = Page.MATERIALS } }
}
private fun kindName(k: ProjectStore.Kind) = when (k) { ProjectStore.Kind.EMT -> R.string.kind_emt; ProjectStore.Kind.PLAN -> R.string.kind_plan; ProjectStore.Kind.FORM -> R.string.kind_form
    ProjectStore.Kind.MEASUREMENT -> R.string.kind_measurement; ProjectStore.Kind.CAPTURE -> R.string.kind_capture; ProjectStore.Kind.MATERIAL -> R.string.kind_material }

/** «Proyectos»: a name over what is already saved; tapping a thing opens it in its own page. */
@Composable fun ProjectsScreen(state: LevelState, onBack: () -> Unit) {
    val b = state.build; val open = b.projects.firstOrNull { it.id == b.projectOpen }
    val things = things(state)
    var name by remember(open?.id) { mutableStateOf(open?.name.orEmpty()) }
    if (open == null) return ToolPage(stringResource(R.string.projects_title), onBack) {
        item { Box16 { Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextInput(name, stringResource(R.string.projects_name), Modifier.weight(1f)) { name = it }
            AccentButton(stringResource(R.string.projects_new)) { b.addProject(name) }
        }
            if (b.projectsFull) FullNote(ProjectStore.MAX)
        } }
        if (b.projects.isEmpty()) item { Hint(stringResource(R.string.projects_empty)) }
        items(b.projects, key = { it.id }) { p -> Box16 { NamedRow(p.name + " · " + stringResource(R.string.projects_count, things.count { it.ref in p.refs }), onOpen = { b.projectOpen = p.id; b.projectEditing = false }, onDelete = { b.deleteProject(p.id) }) } }
        if (b.projects.isNotEmpty()) item { Hint(stringResource(R.string.projects_delete_hint)) }
    }
    ToolPage(open.name, onBack) {
        val shown = if (b.projectEditing) things else things.filter { it.ref in open.refs }
        if (b.projectEditing) item { Box16 { Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextInput(name, stringResource(R.string.projects_name), Modifier.weight(1f)) { name = it }
            OutlinedButton({ b.renameProject(open.id, name) }) { Text(stringResource(R.string.projects_rename), color = LevelColors.Text) }
        } } }
        if (shown.isEmpty()) item { Hint(stringResource(if (b.projectEditing) R.string.projects_nothing else R.string.projects_empty)) }
        shown.groupBy { it.ref.kind }.forEach { (kind, list) -> item(key = kind.key) { Box16 {
            Text(stringResource(kindName(kind)), color = LevelColors.Muted, fontSize = 14.sp)
            list.forEach { t -> Row(Modifier.fillMaxWidth().clickable { if (b.projectEditing) b.toggleRef(open.id, t.ref) else t.open() }, verticalAlignment = Alignment.CenterVertically) {
                if (b.projectEditing) Tick(t.ref in open.refs) { b.toggleRef(open.id, t.ref) }
                Text(t.name, Modifier.weight(1f).padding(vertical = 10.dp), color = if (b.projectEditing) LevelColors.Text else LevelColors.AccentText, fontSize = 16.sp)
            } }
        } } }
        item { AccentButton(stringResource(if (b.projectEditing) R.string.projects_done else R.string.projects_add_things), Modifier.fillMaxWidth()) { b.projectEditing = !b.projectEditing } }
        item { Text("", Modifier.padding(bottom = 16.dp)) }
    }
}
