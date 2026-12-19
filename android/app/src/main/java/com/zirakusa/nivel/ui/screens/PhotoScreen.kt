package com.zirakusa.nivel.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zirakusa.nivel.R
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.PhotoScale.Px
import com.zirakusa.nivel.ui.AppActions
import com.zirakusa.nivel.ui.LevelState
import com.zirakusa.nivel.ui.PhotoState
import com.zirakusa.nivel.ui.theme.LevelColors

/**
 * «Anotar foto o PDF»: a picture from the phone (or a PDF page), the scale or the perspective, then lines, angles and
 * areas with their real measure. The picture is read in memory only; «Guardar» writes a PNG or a PDF where the person
 * chooses.
 */
@Composable fun PhotoScreen(state: LevelState, actions: AppActions, onBack: () -> Unit) {
    val p = state.photo
    val unit = state.lengthUnit
    val tools = PhotoState.Tool.entries
    val accent = LevelColors.Accent.toArgb()
    p.unit = unit
    ToolPage(stringResource(R.string.photo_title), onBack) {
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton(stringResource(R.string.photo_pick)) { actions.pickPicture() }
            OutlinedButton(actions.pickPdf) { Text(stringResource(R.string.photo_pdf), color = LevelColors.Text) }
        } }
        val pic = p.picture
        if (pic == null) { item { Hint(stringResource(R.string.photo_hint)) }; return@ToolPage }
        if (p.pageCount > 1) item { Chips((1..p.pageCount).map { "$it" }, p.page) { actions.pdfPage(it) } }
        item { Chips(listOf(R.string.photo_scale, R.string.photo_perspective, R.string.photo_line, R.string.photo_angle, R.string.photo_area,
            R.string.photo_arrow, R.string.photo_text).map { stringResource(it) }, tools.indexOf(p.tool)) { p.tool = tools[it]; p.pending.clear() } }
        item { TraceOptions(p) }
        item {
            when (p.tool) {
                PhotoState.Tool.SCALE -> TextInput(p.scaleLength, stringResource(R.string.photo_scale_length, unitName(LengthUnit.M)), Modifier.fillMaxWidth(), max = 12) { p.scaleLength = it }
                PhotoState.Tool.PERSPECTIVE -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextInput(p.realWidth, stringResource(R.string.photo_real_width), Modifier.weight(1f), max = 12) { p.realWidth = it }
                    TextInput(p.realHeight, stringResource(R.string.photo_real_height), Modifier.weight(1f), max = 12) { p.realHeight = it }
                }
                PhotoState.Tool.TEXT -> TextInput(p.note, stringResource(R.string.photo_text_value), Modifier.fillMaxWidth(), max = 80) { p.note = it }
                else -> Unit
            }
            Hint(stringResource(if (p.mapping == null) R.string.photo_need_scale else R.string.photo_tap))
        }
        item {
            val marks = p.marks.toList(); val pending = p.pending.toList()
            Canvas(Modifier.fillMaxWidth().aspectRatio(pic.width.toFloat() / pic.height).pointerInput(pic) {
                detectTapGestures { at -> val k = pic.width.toFloat() / size.width; p.tap(Px(at.x * k.toDouble(), at.y * k.toDouble())) }
            }) {
                drawImage(pic.asImageBitmap(), dstSize = IntSize(size.width.toInt(), size.height.toInt()), dstOffset = IntOffset.Zero)
                val k = size.width / pic.width
                drawIntoCanvas { c -> paintMarks(c.nativeCanvas, p, marks, pending, unit, k, density, accent) }
            }
        }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(p::undo) { Text(stringResource(R.string.ar_undo), color = LevelColors.Text) }
            OutlinedButton(p::rotate) { Text(stringResource(R.string.photo_rotate), color = LevelColors.Text) }
            if (p.tool == PhotoState.Tool.AREA) OutlinedButton({ p.finish() }) { Text(stringResource(R.string.ar_done), color = LevelColors.Text) }
        } }
        p.marks.forEachIndexed { i, m -> item { Text("${i + 1}. " + p.describe(m, unit), color = LevelColors.Text) } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton(stringResource(R.string.save_png)) {
                val out = annotated(p, unit, accent)
                actions.saveFile("foto-{date}.png", "image/png") { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            OutlinedButton({
                val out = annotated(p, unit, accent)
                actions.saveFile("foto-{date}.pdf", "application/pdf") { s -> pdf(out, s) }
            }) { Text(stringResource(R.string.save_pdf), color = LevelColors.Text) }
        } }
        item { Hint(stringResource(R.string.photo_privacy)) }
    }
}

private fun unitName(u: LengthUnit) = u.symbol

