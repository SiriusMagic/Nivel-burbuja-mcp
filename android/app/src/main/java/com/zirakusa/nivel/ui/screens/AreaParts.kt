package com.zirakusa.nivel.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.Area
import com.zirakusa.nivel.data.Format
import com.zirakusa.nivel.ui.AreaState
import com.zirakusa.nivel.ui.theme.LevelColors

/** The m² in big letters and the perimeter, or why there is no area yet. */
@Composable fun AreaResult(area: AreaState) {
    val result = area.result
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(LevelColors.Card).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = result.shape
        if (shape != null) {
            Text(sq(shape.area), color = LevelColors.AccentText, fontSize = 44.sp, fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.area_perimeter, len(shape.perimeter)), color = LevelColors.Text, fontSize = 16.sp)
        } else Text(stringResource(when (result.problem) {
            Area.Problem.CROSSING -> R.string.area_crossing
            Area.Problem.NOT_A_TRIANGLE -> R.string.area_not_triangle
            Area.Problem.NOT_POSITIVE -> R.string.area_flat
            else -> if (area.kind == AreaState.Kind.POINTS) R.string.area_need_points else R.string.area_need_sides
        }), color = LevelColors.Muted, fontSize = 16.sp)
    }
}

/** The shape to scale, with its corners named P1, P2… and each side's length. */
@Composable fun ShapeDrawing(points: List<Area.Point>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(color = LevelColors.Text, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    val accent = LevelColors.Accent
    val unit = LocalLengthUnit.current
    Canvas(modifier.aspectRatio(1.4f).clip(RoundedCornerShape(24.dp)).background(LevelColors.Card)) {
        val pad = 34.dp.toPx()
        val minX = points.minOf { it.x }; val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }; val maxY = points.maxOf { it.y }
        val scale = minOf((size.width - 2 * pad) / maxOf(maxX - minX, 1e-6), (size.height - 2 * pad) / maxOf(maxY - minY, 1e-6)).toFloat()
        // y grows upwards, as on paper.
        fun at(p: Area.Point) = Offset(pad + ((p.x - minX) * scale).toFloat(), size.height - pad - ((p.y - minY) * scale).toFloat())
        val corners = points.map(::at)
        val path = Path().apply { corners.forEachIndexed { i, c -> if (i == 0) moveTo(c.x, c.y) else lineTo(c.x, c.y) }; if (corners.size > 2) close() }
        if (corners.size > 2) drawPath(path, accent.copy(alpha = 0.18f))
        drawPath(path, accent, style = Stroke(2.5.dp.toPx()))
        val sides = if (points.size > 2) points.indices else 0 until 1
        sides.forEach { i ->
            val a = corners[i]; val b = corners[(i + 1) % corners.size]
            val label = measurer.measure(com.zirakusa.nivel.data.Units.length(Area.distance(points[i], points[(i + 1) % points.size]), unit), style)
            // Upright sides get their length beside them, the others above, so the line never runs through the text.
            val upright = kotlin.math.abs(b.x - a.x) < kotlin.math.abs(b.y - a.y)
            val mid = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
            drawText(label, topLeft = if (upright) Offset(mid.x + 6.dp.toPx(), mid.y - label.size.height / 2)
                else Offset(mid.x - label.size.width / 2, mid.y - label.size.height - 2))
        }
        corners.forEachIndexed { i, c ->
            drawCircle(accent, 4.dp.toPx(), c)
            drawText(measurer.measure("P${i + 1}", style), topLeft = Offset(c.x + 6, c.y + 4))
        }
    }
}

/** One corner: «P3  x [  ] y [  ]» and a bin (from the fourth corner on). */
@Composable fun PointRow(index: Int, row: AreaState.Row, canRemove: Boolean, onRemove: () -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("P${index + 1}", Modifier.width(34.dp), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
        Number(row.x, "x (m)", Modifier.weight(1f)) { row.x = it }
        Number(row.y, "y (m)", Modifier.weight(1f)) { row.y = it }
        if (canRemove) IconButton(onRemove) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.delete), tint = LevelColors.Muted) }
    }

/** The triangle's three sides; «Metro» fills one with the last distance saved with the metro. */
@Composable fun SideFields(area: AreaState, lastMetro: Double?) =
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("a", "b", "c").forEachIndexed { i, name ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Number(area.sides[i], stringResource(R.string.area_side, name), Modifier.weight(1f)) { area.sides[i] = it }
                if (lastMetro != null) TextButton({ area.sides[i] = Format.round2(lastMetro).toString().replace('.', ',') }) {
                    Text(stringResource(R.string.area_from_metro), color = LevelColors.AccentText)
                }
            }
        }
    }

/** Each side (P1 → P2…, or a, b, c with the angle opposite). */
@Composable fun SidesList(kind: AreaState.Kind, shape: Area.Shape) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LevelColors.Card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.area_sides), fontWeight = FontWeight.SemiBold)
        shape.sides.forEachIndexed { i, side ->
            val name = if (kind == AreaState.Kind.TRIANGLE) "abc"[i].toString() else "P${i + 1} → P${(i + 1) % shape.sides.size + 1}"
            val angle = shape.angles.getOrNull(i)?.let { "   ∠ ${Format.angle(it)}" }.orEmpty()
            Text("$name   ${len(side)}$angle", fontFamily = FontFamily.Monospace, fontSize = 15.sp, color = LevelColors.Text)
        }
    }

@Composable internal fun Number(value: String, label: String, modifier: Modifier, text: Boolean = false, onChange: (String) -> Unit) =
    OutlinedTextField(value, { onChange(if (text) it.take(60) else it.filter { c -> c.isDigit() || c == ',' || c == '.' || c == '-' }.take(9)) }, modifier,
        label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (text) KeyboardType.Text else KeyboardType.Decimal),
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = LevelColors.Text, unfocusedTextColor = LevelColors.Text,
            focusedBorderColor = LevelColors.Accent, unfocusedBorderColor = LevelColors.Muted, focusedLabelColor = LevelColors.AccentText,
            unfocusedLabelColor = LevelColors.Muted, cursorColor = LevelColors.Accent))
