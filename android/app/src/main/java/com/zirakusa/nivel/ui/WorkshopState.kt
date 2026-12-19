package com.zirakusa.nivel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.nivel.data.Calc
import com.zirakusa.nivel.data.Convert
import com.zirakusa.nivel.data.Cuts
import com.zirakusa.nivel.data.Miter

/**
 * What the workshop pages hold while open (typed text, choices), and what it gives worked out by `data/`. The pages
 * only paint this. Nothing here is saved: a calculation is redone in a moment.
 */
class WorkshopState {
    // ---- Calculadora ----
    var expression by mutableStateOf("")
    /** The last results, newest first («5' 7" + 32 cm = 2,03 m»). */
    val history = mutableStateListOf<Pair<String, String>>()
    fun calc(): Result<Calc.Quantity> = runCatching { Calc.evaluate(expression) }
    fun keep(text: String) { if (expression.isBlank()) return; history.add(0, expression to text); while (history.size > 20) history.removeAt(history.lastIndex) }
    fun type(piece: String) { if (expression.length + piece.length <= Calc.MAX_LENGTH) expression += piece }
    fun backspace() { expression = expression.dropLast(1) }

    // ---- Conversor ----
    var category by mutableStateOf(Convert.Category.LENGTH)
    var from by mutableStateOf("ft")
    var to by mutableStateOf("m")
    var value by mutableStateOf("1")
    fun pick(c: Convert.Category) { category = c; from = c.units[0].key; to = c.units[minOf(1, c.units.lastIndex)].key }
    fun swap() { val f = from; from = to; to = f }
    val converted: Double? get() = number(value)?.let { Convert.convert(category, it, from, to) }

    // ---- Cortes ----
    class PieceRow(length: String = "", width: String = "", quantity: String = "1", label: String = "") {
        var length by mutableStateOf(length)
        var width by mutableStateOf(width)
        var quantity by mutableStateOf(quantity)
        var label by mutableStateOf(label)
    }
    var stock by mutableStateOf("2440")
    var kerf by mutableStateOf("3")
    val pieces = mutableStateListOf(PieceRow())
    var sheetWidth by mutableStateOf("2440")
    var sheetHeight by mutableStateOf("1220")
    var rotate by mutableStateOf(true)
    var horizontal by mutableStateOf(true)
    val parts = mutableStateListOf(PieceRow())

    private fun count(r: PieceRow) = r.quantity.trim().toIntOrNull()?.coerceIn(1, Cuts.MAX_PIECES) ?: 1
    private fun label(r: PieceRow, i: Int) = r.label.trim().ifEmpty { "P${i + 1}" }

    fun boardPlan(): Cuts.BoardPlan? {
        val lengths = stock.split(';', ' ', '/').mapNotNull { number(it) }.filter { it > 0 }
        if (lengths.isEmpty()) return null
        val list = pieces.withIndex().flatMap { (i, r) -> number(r.length)?.takeIf { it > 0 }?.let { l -> List(count(r)) { Cuts.Piece(label(r, i), l) } } ?: emptyList() }
            .take(Cuts.MAX_PIECES)
        if (list.isEmpty()) return null
        return Cuts.boards(lengths, list, number(kerf)?.coerceIn(0.0, 50.0) ?: 0.0)
    }

    fun sheetPlan(): Cuts.SheetPlan? {
        val w = number(sheetWidth)?.takeIf { it > 0 } ?: return null
        val h = number(sheetHeight)?.takeIf { it > 0 } ?: return null
        val list = parts.withIndex().flatMap { (i, r) ->
            val pw = number(r.width)?.takeIf { it > 0 }; val ph = number(r.length)?.takeIf { it > 0 }
            if (pw == null || ph == null) emptyList() else List(count(r)) { Cuts.Part(label(r, i), pw, ph) }
        }.take(Cuts.MAX_PIECES)
        if (list.isEmpty()) return null
        return Cuts.sheets(w, h, list, number(kerf)?.coerceIn(0.0, 50.0) ?: 0.0, rotate, horizontal)
    }

    // ---- Inglete ----
    var corner by mutableStateOf("90")
    var spring by mutableStateOf("")
    val miter: Miter.Cut? get() = number(corner)?.let(Miter::cut)
    val crown: Miter.Compound? get() = number(spring)?.let { s -> number(corner)?.let { Miter.compound(it, s) } }

    companion object {
        /** A number as people type it: «3,5», «3.5», « 12 ». */
        fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}
