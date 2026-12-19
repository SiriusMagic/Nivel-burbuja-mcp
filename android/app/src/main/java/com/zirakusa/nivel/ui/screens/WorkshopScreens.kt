package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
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

internal fun n1(v: Double) = Calc.plain(Format.round1(v))
private fun r6(v: Double) = Calc.plain(v)

@Composable private fun UnitChips(state: LevelState) {
    val units = LengthUnit.entries
    Chips(units.map { it.symbol }, units.indexOf(state.lengthUnit)) { state.changeLengthUnit(units[it]) }
}

/** «Calculadora de obra»: lengths with units, fractions and feet-inches; the answer in the unit chosen. */
@Composable fun CalcScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val w = state.workshop
    val result = if (w.expression.isBlank()) null else w.calc()
    val answer = result?.getOrNull()?.let { w.answer(it, state.lengthUnit) }
    ToolPage(stringResource(R.string.calc_title), onBack) {
        item { UnitChips(state) }
        item {
            val options = listOf<Calc.Rounding?>(null) + (0..3).map { Calc.Rounding(decimals = it) } + listOf(2, 4, 8, 16, 32, 64).map { Calc.Rounding(denominator = it) }
            val labels = listOf(stringResource(R.string.calc_exact)) + (0..3).map { stringResource(R.string.calc_decimals, it) } + listOf(2, 4, 8, 16, 32, 64).map { "1/$it" }
            Hint(stringResource(R.string.calc_rounding))
            Chips(labels, options.indexOf(w.rounding)) { w.rounding = options[it] }
        }
        item { TextInput(w.expression, stringResource(R.string.calc_expression), Modifier.fillMaxWidth(), max = Calc.MAX_LENGTH) { w.expression = it } }
        item {
            when {
                answer != null -> Answer(answer, result.getOrNull()?.takeIf { it.dim == 1 }?.let { com.zirakusa.nivel.data.Units.feetInches(it.value) }.orEmpty())
                result != null -> Answer("—", result.exceptionOrNull()?.message.orEmpty())
                else -> Hint(stringResource(R.string.calc_hint))
            }
        }
        item {
            listOf(listOf("7", "8", "9", "/", "("), listOf("4", "5", "6", "*", ")"), listOf("1", "2", "3", "-", "'"),
                listOf("0", ",", " ", "+", "\""), listOf("m", "cm", "mm", "in", "ft")).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { k -> Key(if (k == " ") "␣" else k, Modifier.weight(1f)) { w.type(if (k == ",") "." else k) } }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Key("⌫", Modifier.weight(1f)) { w.backspace() }
                Key("C", Modifier.weight(1f)) { w.expression = "" }
                AccentButton("=", Modifier.weight(2f)) { if (answer != null) w.keep(answer) }
            }
        }
        if (answer != null) item { OutlinedButton({ actions.copy(answer) }) { Text(stringResource(R.string.copy), color = LevelColors.Text) } }
        items(w.history) { (e, a) ->
            Text("$e = $a", Modifier.fillMaxWidth().clickable { w.expression = e }.padding(vertical = 4.dp), color = LevelColors.Muted, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
        }
    }
}

@Composable private fun Key(label: String, modifier: Modifier, onClick: () -> Unit) =
    Button(onClick, modifier.height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(LevelColors.Chip, LevelColors.Text)) {
        Text(label, fontSize = 17.sp, maxLines = 1)
    }

/** «Conversor»: eleven kinds of units, both ways. */
@Composable fun ConvertScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val w = state.workshop
    val cats = Convert.Category.entries
    val units = w.category.units.map { it.key }
    ToolPage(stringResource(R.string.convert_title), onBack) {
        item { Chips(cats.map { it.key }, cats.indexOf(w.category)) { w.pick(cats[it]) } }
        item { TextInput(w.value, stringResource(R.string.convert_value), Modifier.fillMaxWidth(), max = 30) { w.value = it } }
        item { Hint(stringResource(R.string.convert_from)); Chips(units, units.indexOf(w.from)) { w.from = units[it] } }
        item { Hint(stringResource(R.string.convert_to)); Chips(units, units.indexOf(w.to)) { w.to = units[it] } }
        item { OutlinedButton(w::swap) { Text("⇄", color = LevelColors.Text) } }
        item {
            val v = w.converted
            Answer(v?.let { (r6(it)) + " " + w.to } ?: "—", "${w.value} ${w.from}")
            if (v != null) OutlinedButton({ actions.copy((r6(v))) }) { Text(stringResource(R.string.copy), color = LevelColors.Text) }
        }
    }
}

/** «Ingletes»: the cut for a corner, the crown moulding (spring angle) and the corner from the inclinometer. */
@Composable fun MiterScreen(state: LevelState, onBack: () -> Unit) {
    val w = state.workshop
    ToolPage(stringResource(R.string.miter_title), onBack) {
        item { TextInput(w.corner, stringResource(R.string.miter_corner), Modifier.fillMaxWidth(), max = 10) { w.corner = it } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ Miter.cornerFromIncline(state.incline.y)?.let { w.corner = n1(it) } }) { Text(stringResource(R.string.miter_from_incline), color = LevelColors.Text) }
                listOf(4, 6, 8).forEach { s -> OutlinedButton({ Miter.polygonCorner(s)?.let { w.corner = n1(it) } }) { Text("$s ⬡", color = LevelColors.Text) } }
            }
            Hint(stringResource(R.string.miter_incline_hint))
        }
        item {
            val c = w.miter
            if (c == null) Answer("—", stringResource(R.string.miter_bad)) else
                Answer(n1(c.sawMiter) + "°", stringResource(R.string.miter_result, n1(c.edgeAngle), n1(c.corner)))
        }
        item { TextInput(w.spring, stringResource(R.string.miter_spring), Modifier.fillMaxWidth(), max = 10) { w.spring = it } }
        w.crown?.let { k -> item { Answer(stringResource(R.string.miter_crown, n1(k.miter), n1(k.bevel))) } }
        item { SavedPlansBox(state, com.zirakusa.nivel.data.SavedPlans.Kind.MITER) }
    }
}
