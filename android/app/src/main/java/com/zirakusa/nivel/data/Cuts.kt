package com.zirakusa.nivel.data

/**
 * «Cortes de tabla» and «Cortes de plancha»: how to cut the pieces you need from boards or sheets with the least waste.
 * Boards (one dimension) use «first fit decreasing» over the stock lengths you have and, when that may be improved, fill
 * each board as well as its pieces can ([Fill]); sheets (two dimensions) are cut in strips or, with [Way.SAVE], piece by
 * piece when that saves a whole sheet ([Guillotine]). Every cut goes right across, with the pieces turned when allowed.
 * Each cut eats [kerf] (the saw blade). Heuristics, not the proven best: good and quick for a workshop list, always the
 * same plan for the same list, never more material than the simple way. Millimetres everywhere.
 */
object Cuts {
    const val MAX_PIECES = 500

    // ---- Boards ----

    data class Piece(val label: String, val length: Double)
    data class Board(val stock: Double, val pieces: List<Piece>, val used: Double) {
        val leftover: Double get() = stock - used
    }
    data class BoardPlan(val boards: List<Board>, val unplaced: List<Piece>, val kerf: Double) {
        val stockTotal: Double get() = boards.sumOf { it.stock }
        val piecesTotal: Double get() = boards.sumOf { b -> b.pieces.sumOf { it.length } }
        /** Waste: what is not a piece (saw cuts and offcuts), as a share of the stock used (0–1). */
        val waste: Double get() = if (stockTotal <= 0) 0.0 else 1 - piecesTotal / stockTotal
    }

    /**
     * Puts each piece (longest first) in the first board where it fits; a new board is the shortest stock that takes
     * it. At the end each board is swapped for the shortest stock that still holds its pieces. A piece longer than any
     * stock is [BoardPlan.unplaced].
     */
    fun boards(stock: List<Double>, pieces: List<Piece>, kerf: Double): BoardPlan {
        val lengths = stock.filter { it > 0 && it.isFinite() }.distinct().sorted()
        require(lengths.isNotEmpty()) { "No stock length" }
        val open = mutableListOf<Pair<Double, MutableList<Piece>>>()
        val unplaced = mutableListOf<Piece>()
        fun used(list: List<Piece>) = list.sumOf { it.length } + kerf * (list.size - 1).coerceAtLeast(0)
        fun fits(capacity: Double, list: List<Piece>, p: Piece) = used(list + p) <= capacity + 1e-9
        for (p in pieces.sortedByDescending { it.length }) {
            val board = open.firstOrNull { (cap, list) -> fits(cap, list, p) }
            if (board != null) { board.second += p; continue }
            val cap = lengths.firstOrNull { it + 1e-9 >= p.length }
            if (cap == null) unplaced += p else open += lengths.last() to mutableListOf(p)
        }
        fun plan(lists: List<List<Piece>>) = BoardPlan(lists.map { list ->
            val u = used(list)
            Board(lengths.first { it + 1e-9 >= u }, list, u)
        }, unplaced, kerf)
        val simple = plan(open.map { it.second.toList() })
        val better = Fill.boards(lengths, simple.boards.flatMap { it.pieces }, kerf, simple.stockTotal)?.let(::plan)
        return if (better != null && better.stockTotal < simple.stockTotal - 1e-6) better else simple
    }

    /** How the first cuts of a sheet go: strips along its width, down its height, or whatever uses fewer sheets. */
    enum class Way(val key: String) { SAVE("auto"), ACROSS("horizontal"), DOWN("vertical");
        companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } } }

    /** [Way.SAVE]: strips one way or the other (easier to follow at the saw) unless cutting piece by piece saves a sheet. */
    fun sheets(width: Double, height: Double, parts: List<Part>, kerf: Double, rotate: Boolean, way: Way): SheetPlan {
        if (way != Way.SAVE) return sheets(width, height, parts, kerf, rotate, way == Way.ACROSS)
        val across = sheets(width, height, parts, kerf, rotate, true)
        val down = sheets(width, height, parts, kerf, rotate, false)
        val strips = if (down.sheets.size < across.sheets.size) down else across
        val better = Guillotine.sheets(width, height, strips.sheets.flatMap { s -> s.placed.map { it.part } }, kerf, rotate, strips.sheets.size)
        return if (better == null) strips else SheetPlan(width, height, better, strips.unplaced)
    }

    // ---- Sheets ----

    data class Part(val label: String, val width: Double, val height: Double)
    /** A part on a sheet: top-left corner ([x], [y]) and its size as laid ([rotated] = turned 90°). */
    data class Placed(val part: Part, val x: Double, val y: Double, val width: Double, val height: Double, val rotated: Boolean)
    data class Sheet(val placed: List<Placed>)
    data class SheetPlan(val width: Double, val height: Double, val sheets: List<Sheet>, val unplaced: List<Part>) {
        val waste: Double get() = if (sheets.isEmpty()) 0.0 else
            1 - sheets.sumOf { s -> s.placed.sumOf { it.width * it.height } } / (sheets.size * width * height)
    }

    /**
     * Strips across the sheet: [horizontal] = strips run along the width (first cuts horizontal), else down the height.
     * Parts go tallest first; each strip is as tall as its first part, and parts are placed side by side along it.
     */
    fun sheets(width: Double, height: Double, parts: List<Part>, kerf: Double, rotate: Boolean, horizontal: Boolean = true): SheetPlan {
        // Work as if strips were horizontal; for vertical strips swap the axes and swap back at the end.
        val w = if (horizontal) width else height; val h = if (horizontal) height else width
        fun oriented(p: Part): Pair<Double, Double> = if (horizontal) p.width to p.height else p.height to p.width
        /** The way to lay a part: (along the strip, across it, turned?); flat (shorter across) when it may turn. */
        fun lay(p: Part): Triple<Double, Double, Boolean>? {
            val (a, b) = oriented(p)
            val options = listOfNotNull(Triple(a, b, false).takeIf { a <= w + 1e-9 && b <= h + 1e-9 },
                if (rotate) Triple(b, a, true).takeIf { b <= w + 1e-9 && a <= h + 1e-9 } else null)
            return options.minByOrNull { it.second }
        }
        val unplaced = mutableListOf<Part>()
        val todo = parts.mapNotNull { p -> lay(p)?.let { p to it } ?: run { unplaced += p; null } }
            .sortedWith(compareByDescending<Pair<Part, Triple<Double, Double, Boolean>>> { it.second.second }.thenByDescending { it.second.first })
        class Strip(val y: Double, val tall: Double) { var x = 0.0; val items = mutableListOf<Placed>() }
        class Board { val strips = mutableListOf<Strip>(); var nextY = 0.0 }
        val boards = mutableListOf<Board>()
        for ((part, l) in todo) {
            val (along, across, turned) = l
            fun place(s: Strip): Boolean {
                val x = if (s.items.isEmpty()) 0.0 else s.x + kerf
                if (x + along > w + 1e-9 || across > s.tall + 1e-9) return false
                s.items += Placed(part, x, s.y, along, across, turned); s.x = x + along; return true
            }
            if (boards.any { b -> b.strips.any(::place) }) continue
            val board = boards.firstOrNull { b -> (if (b.strips.isEmpty()) 0.0 else b.nextY + kerf) + across <= h + 1e-9 }
                ?: Board().also { boards += it }
            val y = if (board.strips.isEmpty()) 0.0 else board.nextY + kerf
            val strip = Strip(y, across); board.strips += strip; board.nextY = y + across
            place(strip)
        }
        val sheets = boards.map { b ->
            Sheet(b.strips.flatMap { it.items }.map {
                if (horizontal) it else Placed(it.part, it.y, it.x, it.height, it.width, it.rotated)
            })
        }
        return SheetPlan(width, height, sheets, unplaced)
    }

    // ---- CSV (opens in any spreadsheet) ----

    private fun cell(text: String) = if (text.any { it == ';' || it == '"' || it == '\n' || it == ',' }) "\"" + text.replace("\"", "\"\"") + "\"" else text
    private fun n(v: Double) = Calc.plain(Format.round1(v))
    /** Formula-looking cells are written as text, so a spreadsheet never runs them. */
    fun safe(text: String) = if (text.firstOrNull() in setOf('=', '+', '-', '@')) "'$text" else text

    fun csv(plan: BoardPlan): String = buildString {
        append("tabla;largo_mm;pieza;largo_pieza_mm;sobrante_mm\n")
        plan.boards.forEachIndexed { i, b ->
            b.pieces.forEach { append("${i + 1};${n(b.stock)};${cell(safe(it.label))};${n(it.length)};${n(b.leftover)}\n") }
        }
        plan.unplaced.forEach { append("sin_tabla;;${cell(safe(it.label))};${n(it.length)};\n") }
    }

    fun csv(plan: SheetPlan): String = buildString {
        append("plancha;pieza;x_mm;y_mm;ancho_mm;alto_mm;girada\n")
        plan.sheets.forEachIndexed { i, s ->
            s.placed.forEach { append("${i + 1};${cell(safe(it.part.label))};${n(it.x)};${n(it.y)};${n(it.width)};${n(it.height)};${if (it.rotated) "sí" else "no"}\n") }
        }
        plan.unplaced.forEach { append("sin_plancha;${cell(safe(it.label))};;;${n(it.width)};${n(it.height)};\n") }
    }
}
