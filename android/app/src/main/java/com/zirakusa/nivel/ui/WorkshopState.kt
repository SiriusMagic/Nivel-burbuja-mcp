package com.zirakusa.nivel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.nivel.data.Calc
import com.zirakusa.nivel.data.Convert
import com.zirakusa.nivel.data.Cuts
import com.zirakusa.nivel.data.Miter
import com.zirakusa.nivel.data.SavedPlans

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
    /** «Redondeo»: null = exact; else decimals or a fraction (1/2 … 1/64). */
    var rounding by mutableStateOf<Calc.Rounding?>(null)
    fun answer(q: Calc.Quantity, unit: com.zirakusa.nivel.data.LengthUnit): String = rounding?.let { Calc.rounded(q, unit, it) } ?: Calc.text(q, unit)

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

    private fun rows(list: List<PieceRow>) = list.map { SavedPlans.Row(it.length, it.width, it.quantity, it.label) }

    /** What a page holds now, to keep it with a name or work it out. */
    fun inputs(kind: SavedPlans.Kind): SavedPlans.Inputs = when (kind) {
        SavedPlans.Kind.BOARDS -> SavedPlans.Inputs(stock = stock, kerf = kerf, rows = rows(pieces))
        SavedPlans.Kind.SHEETS -> SavedPlans.Inputs(kerf = kerf, rows = rows(parts), width = sheetWidth, height = sheetHeight, rotate = rotate, horizontal = horizontal)
        SavedPlans.Kind.MITER -> SavedPlans.Inputs(corner = corner, spring = spring)
    }

    /** Opens a kept plan: its page is filled again with what was typed. */
    fun load(e: SavedPlans.Entry) {
        val i = e.inputs
        fun fill(list: MutableList<PieceRow>) { list.clear(); i.rows.forEach { list.add(PieceRow(it.length, it.width, it.quantity, it.label)) }; if (list.isEmpty()) list.add(PieceRow()) }
        when (e.kind) {
            SavedPlans.Kind.BOARDS -> { stock = i.stock; kerf = i.kerf; fill(pieces) }
            SavedPlans.Kind.SHEETS -> { sheetWidth = i.width; sheetHeight = i.height; kerf = i.kerf; rotate = i.rotate; horizontal = i.horizontal; fill(parts) }
            SavedPlans.Kind.MITER -> { corner = i.corner; spring = i.spring }
        }
    }

    fun boardPlan(): Cuts.BoardPlan? = SavedPlans.boards(inputs(SavedPlans.Kind.BOARDS))
    fun sheetPlan(): Cuts.SheetPlan? = SavedPlans.sheets(inputs(SavedPlans.Kind.SHEETS))

    // ---- Inglete ----
    var corner by mutableStateOf("90")
    var spring by mutableStateOf("")
    val miter: Miter.Cut? get() = SavedPlans.miter(inputs(SavedPlans.Kind.MITER))
    val crown: Miter.Compound? get() = SavedPlans.crown(inputs(SavedPlans.Kind.MITER))

    companion object {
        /** A number as people type it: «3,5», «3.5», « 12 ». */
        fun number(text: String): Double? = SavedPlans.number(text)
    }
}
