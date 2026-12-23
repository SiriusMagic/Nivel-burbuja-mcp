package com.zirakusa.nivel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.EmtAssist
import com.zirakusa.nivel.data.EmtShape
import com.zirakusa.nivel.data.EmtStore
import com.zirakusa.nivel.data.LengthUnit

/**
 * «Doblado EMT»: the route being drawn (kept as it changes, so closing the app loses nothing), what is typed and how it
 * is looked at. All the numbers come from [Emt]; the screens only paint [route].
 */
class EmtState(private val store: EmtStore, private val now: () -> Long) {
    enum class View { FRONT, SPACE, BEND }

    var job by mutableStateOf(store.draft); private set
    var unit by mutableStateOf(store.unit); private set
    var bender by mutableStateOf(store.bender(job.size)); private set
    private var past by mutableStateOf(emptyList<EmtStore.Job>())
    val canUndo get() = past.isNotEmpty()
    val steps get() = job.steps
    val route: Emt.Route? get() = Emt.solve(job.steps, bender, job.reference, job.fromEnd)

    private fun change(next: EmtStore.Job) {
        if (next == job) return
        past = (past + job).takeLast(50); job = next; store.draft = next
        bender = store.bender(next.size); done = null
    }
    fun undo() { val last = past.lastOrNull() ?: return; past = past.dropLast(1); job = last; store.draft = last; bender = store.bender(last.size); editing = null; done = null }

    fun size(s: Emt.Size) = change(job.copy(size = s))
    fun reference(r: Emt.Reference) = change(job.copy(reference = r))
    fun fromEnd(on: Boolean) = change(job.copy(fromEnd = on))
    fun unit(u: LengthUnit) { unit = u; store.unit = u }

    // ---- The pad ----
    var dir by mutableStateOf(Emt.Dir.RIGHT)
    var length by mutableStateOf("")
    /** Null = 90° (until it points that way); else the degrees typed or chosen. */
    var turn by mutableStateOf<String?>(null)
    var editing by mutableStateOf<Int?>(null); private set

    /** The leg as typed, or null while the length or the angle is missing. */
    val typed: Emt.Step? get() {
        val l = Emt.parse(length, unit) ?: return null
        val t = turn ?: return Emt.Step(dir, l)
        return Emt.Step(dir, l, WorkshopState.number(t)?.takeIf { it > 0 && it <= 170 } ?: return null)
    }
    /** Whether the arrow [d] can follow what is before the leg being typed (not straight back). */
    fun allowed(d: Emt.Dir): Boolean {
        var h: com.zirakusa.nivel.data.Vec? = null
        steps.take(editing ?: steps.size).forEach { h = Emt.heading(h, it) ?: return true }
        return Emt.heading(h, Emt.Step(d, 1.0)) != null
    }
    fun add(): Boolean {
        val s = typed ?: return false
        if (!allowed(s.dir)) return false
        val e = editing
        if (e == null && steps.size >= Emt.MAX_STEPS) return false
        change(job.copy(steps = if (e == null) steps + s else steps.toMutableList().also { it[e] = s }))
        stopEditing(); return true
    }
    fun edit(i: Int) { val s = steps[i]; editing = i; dir = s.dir; length = plain(s.length); turn = s.turn?.let { com.zirakusa.nivel.data.Calc.plain(it) } }
    fun stopEditing() { editing = null; length = ""; turn = null }
    fun remove(i: Int) { change(job.copy(steps = steps.filterIndexed { k, _ -> k != i })); stopEditing() }
    fun move(i: Int, by: Int) { val to = i + by; if (to !in steps.indices) return
        change(job.copy(steps = steps.toMutableList().also { it.add(to, it.removeAt(i)) })); stopEditing() }
    fun clear() { change(job.copy(steps = emptyList())); stopEditing() }
    /** A length to put back in a field: «12 3/8», or centimetres or millimetres. */
    fun plain(inches: Double) = Emt.text(inches, unit).removeSuffix("″").removeSuffix(" cm").removeSuffix(" mm")

    // ---- The view and the animation ----
    var view by mutableStateOf(View.FRONT)
    var camera by mutableStateOf(EmtShape.Camera.CORNER)
    /** Bends made in «Doblar» (1.5 = the second half way); null = the finished tube. */
    var done by mutableStateOf<Double?>(null)
    var playing by mutableStateOf(false)
    /** The marks show the bender's arrow (hand) or the start of the bend. */
    var arrowMarks by mutableStateOf(true)

    // ---- Ready-made bends ----
    var assist by mutableStateOf<EmtAssist.Kind?>(null)
    var aHeight by mutableStateOf("")
    var aDistance by mutableStateOf("")
    var aWidth by mutableStateOf("")
    var aAfter by mutableStateOf("")
    var aAngle by mutableStateOf("30")
    fun assist(k: EmtAssist.Kind?) { assist = k; aAngle = if (k == EmtAssist.Kind.SADDLE_3) "45" else "30" }
    val assisted: List<Emt.Step>? get() {
        val k = assist ?: return null
        val h = Emt.parse(aHeight, unit) ?: return null
        val d = Emt.parse(aDistance, unit) ?: return null
        return EmtAssist.steps(EmtAssist.Ask(k, h, d, Emt.parse(aWidth, unit) ?: 0.0, WorkshopState.number(aAngle) ?: return null, Emt.parse(aAfter, unit) ?: 12.0))
    }
    val assistFilled get() = aHeight.isNotBlank() && aDistance.isNotBlank() && (assist?.wide != true || aWidth.isNotBlank())
    fun putAssisted() { change(job.copy(steps = assisted ?: return)); assist = null; stopEditing() }

    // ---- «Mi dobladora» ----
    var benderOpen by mutableStateOf(false)
    val own get() = bender != Emt.Bender.of(job.size)
    fun saveBender(b: Emt.Bender?): Boolean {
        if (b != null && !b.valid) return false
        store.setBender(job.size, b); bender = store.bender(job.size); return true
    }

    var saved by mutableStateOf(store.list()); private set
    val savedFull get() = saved.size >= EmtStore.MAX
    /** Null when there is no room: nothing is saved nor lost. */
    fun save(name: String): Long? { val id = store.save(name, job, now()); saved = store.list(); return id }
    fun delete(id: Long) { store.delete(id); saved = store.list() }
    fun load(s: EmtStore.Saved) { change(s.job); stopEditing() }
}
