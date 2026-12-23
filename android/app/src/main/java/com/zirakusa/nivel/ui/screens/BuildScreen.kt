package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Build
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.theme.LevelColors

/** «Calculadoras de obra»: a group's list, or the calculator open. */
@Composable fun BuildScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val open = Build.find(state.build.open)
    if (open != null) return CalculatorPage(state, actions, open, onBack)
    val group = state.build.group
    val system = Build.System.of(state.lengthUnit)
    ToolPage(stringResource(buildGroups.getValue(group.key)), onBack) {
        items(Build.all.filter { it.group == group }, key = { it.id }) { d ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LevelColors.Card).clickable { state.build.open = d.id }.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                CalcGlyph(d, system, Modifier.size(64.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(buildTitles.getValue(d.id)), color = LevelColors.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(buildFormulas.getValue(d.id)), color = LevelColors.Muted, fontSize = 13.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
        if (group == Build.Group.FLOORS || group == Build.Group.AREAS) item { LinkTo(R.string.area_title) { state.page = com.zirakusa.nivel.ui.Page.AREA } }
        if (group == Build.Group.AREAS || group == Build.Group.ROOF || group == Build.Group.WALLS) item { LinkTo(R.string.build_height) { state.page = com.zirakusa.nivel.ui.Page.MAIN; state.open(com.zirakusa.nivel.ui.Tool.METRO) } }
        if (group == Build.Group.ELECTRIC) item { LinkTo(R.string.emt_title) { state.page = com.zirakusa.nivel.ui.Page.EMT } }
        if (group == Build.Group.WALLS) item { LinkTo(R.string.boards_title) { state.page = com.zirakusa.nivel.ui.Page.BOARDS } }
    }
}

/** What the app already does elsewhere is linked, not repeated. */
@Composable private fun LinkTo(title: Int, onClick: () -> Unit) = Text(stringResource(title) + "  →", Modifier.clickable(onClick = onClick).padding(12.dp), color = LevelColors.AccentText, fontSize = 16.sp)

/** A calculator's own drawing, small, with its starting values. */
@Composable fun CalcGlyph(d: Build.Def, system: Build.System, modifier: Modifier) = SketchView(d.sketch(Build.values(d, emptyMap(), system)), modifier)

/** The one page every calculator uses: drawing with its measures, answers, fields and how it is worked out. */
@Composable private fun CalculatorPage(state: LevelState, actions: AppActions, d: Build.Def, onBack: () -> Unit) {
    val b = state.build; val system = Build.System.of(state.lengthUnit); val texts = b.texts(d)
    val title = stringResource(buildTitles.getValue(d.id))
    val read = runCatching { Build.values(d, texts, system) }
    val wrong = (read.exceptionOrNull() as? Build.BadInput)?.key
    val outs = read.getOrNull()?.let(d.formula)
    val asked = Build.asked(d, texts)
    fun shown(key: String): String? = asked.firstOrNull { it.key == key }?.let { (texts[key] ?: Build.start(it, system)).trim().ifEmpty { null }?.let { t -> if (t.last().isDigit()) t + suffix(it, system) else t } }
        ?: outs?.firstOrNull { it.key == key }?.let { Build.text(it, system) }
    ToolPage(title, onBack, right = { RoundButton(Icons.Outlined.RestartAlt, stringResource(R.string.build_reset)) { b.reset(d) } }) {
        if (read.isSuccess) item { Box16 { SketchView(d.sketch(read.getOrThrow()), Modifier.fillMaxWidth().height(190.dp), ::shown) } }
        item { Box16 {
            if (outs == null) Text(stringResource(R.string.build_no), color = LevelColors.Danger, fontSize = 15.sp)
            else outs.forEachIndexed { i, o -> ResultRow(o, system, i == 0) }
        } }
        val buy = outs?.filter { it.buy }.orEmpty()
        if (buy.isNotEmpty()) item {
            val names = buy.map { stringResource(buildLabels.getValue(it.key)) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentButton(stringResource(R.string.build_to_list), Modifier.weight(1f)) { actions.toast(if (b.addMaterials(buy.mapIndexed { i, o -> names[i] to Build.text(o, system) }, title)) R.string.build_added else R.string.build_full) }
                RoundButton(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.materials_title)) { state.page = com.zirakusa.nivel.ui.Page.MATERIALS }
            }
        }
        item { Box16 {
            asked.forEach { i ->
                val label = stringResource(buildLabels.getValue(i.key)); val text = texts[i.key] ?: Build.start(i, system)
                if (i.kind == Build.Kind.CHOICE) {
                    Text(label, color = LevelColors.Muted, fontSize = 13.sp)
                    Chips(i.options.map { o -> buildOptions[o]?.let { stringResource(it) } ?: o }, i.options.indexOf(text)) { b.type(d, i.key, i.options[it]) }
                } else {
                    val unit = suffix(i, system).trim()
                    LengthInput(text, label + (if (unit.isEmpty()) "" else " ($unit)") + if (i.optional) " · " + stringResource(R.string.build_optional) else "", Modifier.fillMaxWidth()) { b.type(d, i.key, it) }
                    i.typical?.takeIf { text == Build.start(i, system) }?.let { Hint(stringResource(typicalText(it))) }
                    if (i.key == wrong) Text(stringResource(R.string.build_check), color = LevelColors.Danger, fontSize = 13.sp)
                    if (system.small == com.zirakusa.nivel.data.LengthUnit.IN && i.kind == Build.Kind.SMALL && texts[i.key] != null) Fractions(text) { b.type(d, i.key, it) }
                }
            }
        } }
        item { Box16 {
            Text(stringResource(R.string.build_formula), color = LevelColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Hint(stringResource(buildFormulas.getValue(d.id)))
            if (d.code) Hint(stringResource(R.string.build_code))
        } }
        item { Text("", Modifier.padding(bottom = 16.dp)) }
    }
}

/** Under a field that still holds a value that is only the usual one. */
internal fun typicalText(t: Build.Typical) = when (t) { Build.Typical.PRODUCT -> R.string.build_typical_product; Build.Typical.PRACTICE -> R.string.build_typical_practice }

/** The unit a plain number is read in: « cm», « ft²»… */
private fun suffix(i: Build.Input, s: Build.System) = when (i.kind) {
    Build.Kind.LENGTH -> " " + s.big.symbol; Build.Kind.SMALL -> " " + s.small.symbol; Build.Kind.AREA -> " ${s.base.symbol}²"; Build.Kind.VOLUME -> " ${s.base.symbol}³"
    Build.Kind.COVERAGE -> if (s.imperial) " ft²/gal" else " m²/L"; Build.Kind.ANGLE -> "°"; else -> ""
}

@Composable private fun ResultRow(o: Build.Out, s: Build.System, first: Boolean) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(buildLabels.getValue(o.key)), Modifier.weight(1f).padding(end = 8.dp), color = LevelColors.Muted, fontSize = 15.sp)
        val verdict = o.show == Build.Show.VERDICT
        Text(if (verdict) stringResource(buildVerdicts.getValue("${o.key}_${o.value.toInt()}")) else Build.text(o, s), color = if (verdict && o.value == 0.0) LevelColors.Danger else LevelColors.AccentText,
            fontSize = if (first) 24.sp else 18.sp, fontWeight = FontWeight.Bold)
    }
