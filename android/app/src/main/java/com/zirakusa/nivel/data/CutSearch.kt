package com.zirakusa.nivel.data

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Boards filled one by one: the longest piece left and, with it, the pieces that fill the rest best (every sum they can
 * make is worked out, as in the knapsack problem). A few rounds with small changes; the one that uses least stock wins.
 */
internal object Fill {
    private const val ROUNDS = 16
    /** Steps allowed in all, so a long list never holds the screen. */
    private const val STEPS = 60_000_000L

    /** Lists of pieces per board, or null when nothing uses less than [simple] (mm of stock). */
    fun boards(lengths: List<Double>, pieces: List<Cuts.Piece>, kerf: Double, simple: Double): List<List<Cuts.Piece>>? {
        if (pieces.size < 2) return null
        // Each piece takes its length and a cut; a board has room for one cut more than it needs. With one length, that says the fewest boards possible.
        if (lengths.size == 1 && ceil(pieces.sumOf { it.length + kerf } / (lengths[0] + kerf) - 1e-9) * lengths[0] >= simple - 1e-6) return null
        val scale = if ((lengths + kerf + pieces.map { it.length }).all { it == floor(it) }) 1.0 else 10.0
        // Rounded against us (a tenth at most): what fits here fits at the saw.
        fun size(p: Cuts.Piece) = ceil((p.length + kerf) * scale - 1e-6).toInt()
        val rooms = lengths.map { it to floor((it + kerf) * scale + 1e-6).toInt() }
        val groups = pieces.groupBy(::size).toSortedMap(reverseOrder())
        val sizes = groups.keys.toIntArray(); val counts = IntArray(sizes.size) { groups.getValue(sizes[it]).size }
        val round = simple / lengths.last() * rooms.sumOf { it.second.toLong() } * sizes.size
        val rounds = min(ROUNDS.toLong(), (STEPS / max(1.0, round)).toLong()).toInt()
        var best: List<IntArray>? = null; var bestStock = simple
        val random = Random(7)
        repeat(rounds) { n ->
            val left = counts.copyOf(); val out = ArrayList<IntArray>(); var stock = 0.0
            while (stock < bestStock) {
                val big = left.indexOfFirst { it > 0 }
                if (big < 0) break
                left[big]--
                var pick: IntArray? = null; var pickLength = 0.0; var pickLoss = Double.MAX_VALUE
                for ((length, room) in rooms) {
                    if (sizes[big] > room) continue
                    val fill = fill(room - sizes[big], sizes, left, if (n == 0) null else random)
                    var used = sizes[big]; for (i in fill.indices) used += fill[i] * sizes[i]
                    val loss = (room - used).toDouble() / room + if (n == 0) 0.0 else random.nextDouble() * 0.03
                    if (loss < pickLoss) { pick = fill; pickLength = length; pickLoss = loss }
                }
                val fill = pick ?: return null
                for (i in fill.indices) left[i] -= fill[i]
                fill[big]++; out += fill; stock += pickLength
            }
            if (left.all { it == 0 } && stock < bestStock - 1e-6) { best = out; bestStock = stock }
        }
        val queues = sizes.map { ArrayDeque(groups.getValue(it)) }
        return best?.map { b -> b.indices.flatMap { i -> List(b[i]) { queues[i].removeFirst() } } }
    }

    /** How many of each size fill [room] best, with at most [left] of each. */
    private fun fill(room: Int, sizes: IntArray, left: IntArray, random: Random?): IntArray {
        val last = IntArray(room + 1) { -1 }; val used = IntArray(room + 1)
        val order = sizes.indices.filter { left[it] > 0 && sizes[it] <= room }.let { if (random == null) it else it.shuffled(random) }
        for (i in order) {
            val size = sizes[i]; val many = left[i]
            used.fill(0)
            for (s in size..room) if (last[s] < 0 && (s == size || last[s - size] >= 0) && used[s - size] < many) { last[s] = i; used[s] = used[s - size] + 1 }
            if (last[room] >= 0) break
        }
        val out = IntArray(sizes.size)
        var s = room; while (s > 0 && last[s] < 0) s--
        while (s > 0) { out[last[s]]++; s -= sizes[last[s]] }
        return out
    }
}

/**
 * Sheets cut piece by piece: each part goes to the free rectangle it fits best and the rest is split in two by a cut that
 * goes right across it, so a table saw can follow the plan. Several orders are tried.
 */
internal object Guillotine {
    private const val STEPS = 3_000_000L
    private class Free(val x: Double, val y: Double, val w: Double, val h: Double)

    /** Fewer sheets than [simple], or null. */
    fun sheets(width: Double, height: Double, parts: List<Cuts.Part>, kerf: Double, rotate: Boolean, simple: Int): List<Cuts.Sheet>? {
        val least = max(1, ceil(parts.sumOf { it.width * it.height } / (width * height) - 1e-9).toInt())
        if (simple <= least) return null
        val by = listOf<(Cuts.Part) -> Double>({ it.width * it.height }, { max(it.width, it.height) }, { it.width + it.height }, { min(it.width, it.height) })
        val random = Random(7)
        var best: List<List<Cuts.Placed>>? = null; var steps = 0L; var n = 0
        while (n < 80 && steps < STEPS) {
            val key = by[n % by.size]
            val sorted = parts.map { it to key(it) * if (n < by.size) 1.0 else 1 + random.nextDouble(-0.25, 0.25) }.sortedByDescending { it.second }.map { it.first }
            val tight = n / by.size % 2 == 1
            val limit = (best?.size ?: simple) - 1
            val free = ArrayList<MutableList<Free>>(); val laid = ArrayList<MutableList<Cuts.Placed>>()
            var fits = true
            for (p in sorted) {
                var score = Double.MAX_VALUE; var sheet = -1; var hole = -1; var turned = false
                fun look(f: Free, s: Int, i: Int, turn: Boolean) {
                    val w = if (turn) p.height else p.width; val h = if (turn) p.width else p.height
                    if (w > f.w + 1e-9 || h > f.h + 1e-9) return
                    val v = if (tight) min(f.w - w, f.h - h) else f.w * f.h - w * h
                    if (v < score) { score = v; sheet = s; hole = i; turned = turn }
                }
                for (s in free.indices) { steps += free[s].size; for (i in free[s].indices) { look(free[s][i], s, i, false); if (rotate) look(free[s][i], s, i, true) } }
                if (sheet < 0) {
                    if (free.size == limit) { fits = false; break }
                    free += mutableListOf(Free(0.0, 0.0, width, height)); laid += mutableListOf<Cuts.Placed>()
                    look(free.last()[0], free.lastIndex, 0, false); if (rotate) look(free.last()[0], free.lastIndex, 0, true)
                }
                val f = free[sheet].removeAt(hole)
                val w = if (turned) p.height else p.width; val h = if (turned) p.width else p.height
                laid[sheet] += Cuts.Placed(p, f.x, f.y, w, h, turned)
                val right = f.w - w - kerf; val below = f.h - h - kerf
                // The first cut goes where the bigger offcut stays whole.
                val down = max(right, 0.0) * f.h > max(below, 0.0) * f.w
                if (right > 1e-9) free[sheet] += Free(f.x + w + kerf, f.y, right, if (down) f.h else h)
                if (below > 1e-9) free[sheet] += Free(f.x, f.y + h + kerf, if (down) w else f.w, below)
            }
            if (fits) { best = laid; if (laid.size <= least) break }
            n++
        }
        return best?.map { Cuts.Sheet(it) }
    }
}
