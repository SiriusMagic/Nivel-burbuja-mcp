package com.zirakusa.nivel

import com.zirakusa.nivel.data.Emt
import com.zirakusa.nivel.data.Emt.Bender
import com.zirakusa.nivel.data.Emt.Dir
import com.zirakusa.nivel.data.Emt.Problem
import com.zirakusa.nivel.data.Emt.Reference
import com.zirakusa.nivel.data.Emt.Size
import com.zirakusa.nivel.data.Emt.Step
import com.zirakusa.nivel.data.EmtAssist
import com.zirakusa.nivel.data.EmtShape
import com.zirakusa.nivel.data.EmtStore
import com.zirakusa.nivel.data.LengthUnit
import com.zirakusa.nivel.data.MapValues
import com.zirakusa.nivel.data.Vec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

/** «Doblado EMT»: known bends worked out by hand, and the bent tube against the route drawn. */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class EmtTest {
    private val half = Bender.of(Size.HALF) // 1/2: OD 0.706, R 4, take-up 5
    private fun solve(vararg s: Step, b: Bender = half, ref: Reference = Reference.BACK, end: Boolean = false) = Emt.solve(s.toList(), b, ref, end)!!
    private fun problems(r: Emt.Route) = r.notices.map { it.problem }

    /** The bent tube, made only from the sheet's marks, must touch every leg where the drawn route says, within 1/16 in. */
    private fun assertBendsBack(r: Emt.Route, tolerance: Double = 1.0 / 16) {
        val shape = EmtShape.bent(r)
        assertEquals(r.cut, shape.last().s, 1e-9)
        assertEquals(0.0, (shape.last().at - r.legs.last().to).length, tolerance)
        r.marks.forEachIndexed { i, m ->
            val t = r.bender.radius * tan(Math.toRadians(m.angle) / 2)
            val corner = r.legs[i].to
            assertEquals(0.0, (EmtShape.along(shape, m.start) - (corner - r.legs[i].heading * t)).length, tolerance)
            assertEquals(0.0, (EmtShape.along(shape, m.end) - (corner + r.legs[i + 1].heading * t)).length, tolerance)
        }
        // The axis never stretches.
        assertEquals(r.cut, shape.zipWithNext { a, b -> (b.at - a.at).length }.sum(), r.cut * 0.005)
    }

    /** The owner's hand benders: a 12 in stub-up marks at 7 (1/2), 6 (3/4) and 4 in (1). */
    @Test fun stubUpWithTheOwnersTakeUp() {
        listOf(Size.HALF to 7.0, Size.THREE_QUARTERS to 6.0, Size.ONE to 4.0).forEach { (size, mark) ->
            val r = solve(Step(Dir.DOWN, 12.0), Step(Dir.RIGHT, 40.0), b = Bender.of(size))
            assertEquals(mark, r.marks.single().mark, 1e-9); assertEquals(90.0, r.marks.single().angle, 1e-9); assertEquals(0.0, r.marks.single().rotate, 0.0)
            assertTrue(size.main); assertBendsBack(r)
        }
        assertEquals(listOf(5.0, 6.0, 8.0), Size.entries.filter { it.main }.map { it.takeUp })
        // By hand, 1/2 in: axis legs 12 − 0.353 and 40 − 0.353; minus 2·4 − 4·π/2 = 1.7168 → 49.577 in; the curve starts at 11.647 − 4 = 7.647.
        val r = solve(Step(Dir.DOWN, 12.0), Step(Dir.RIGHT, 40.0))
        assertEquals(49.5772, r.cut, 1e-3); assertEquals(7.647, r.marks[0].start, 1e-9); assertEquals(7.647 + 2 * PI, r.marks[0].end, 1e-9)
    }

    /** A stub shorter than the take-up: a warning with the shortest it can be, and the route is not offered as possible. */
    @Test fun stubShorterThanTheTakeUp() {
        solve(Step(Dir.DOWN, 4.6), Step(Dir.RIGHT, 40.0)).let { r ->
            assertFalse(r.possible); val n = r.notices.single(); assertEquals(Problem.MARK_OFF, n.problem); assertEquals(1, n.leg); assertEquals(5.0, n.value, 1e-9) }
        solve(Step(Dir.DOWN, 3.0), Step(Dir.RIGHT, 40.0)).let { r ->
            assertFalse(r.possible); assertEquals(Problem.TOO_SHORT, r.notices.single().problem); assertEquals(5.0, r.notices.single().value, 1e-9) }
        assertTrue(solve(Step(Dir.DOWN, 5.0), Step(Dir.RIGHT, 40.0)).let { it.possible && abs(it.marks[0].mark) < 1e-9 })
        // From the other end the same stub can be bent.
        assertTrue(solve(Step(Dir.DOWN, 4.6), Step(Dir.RIGHT, 40.0), end = true).possible)
    }

    @Test fun referenceAndMeasuringEnd() {
        val steps = arrayOf(Step(Dir.DOWN, 12.0), Step(Dir.RIGHT, 30.0), Step(Dir.UP, 14.0))
        val back = solve(*steps); val axis = solve(*steps, ref = Reference.AXIS); val inner = solve(*steps, ref = Reference.INNER)
        assertEquals(11.647, back.legs[0].length, 1e-9); assertEquals(30 - 0.706, back.legs[1].length, 1e-9)
        assertEquals(12.0, axis.legs[0].length, 1e-9); assertEquals(30.706, inner.legs[1].length, 1e-9)
        val other = solve(*steps, end = true)
        assertEquals(back.cut, other.cut, 1e-9); assertEquals(14 - 5.0, other.marks[0].mark, 1e-9)
        assertEquals(back.cut - back.marks[1].end, other.marks[0].start, 1e-9)
        assertEquals(0.0, (other.legs.last().to - back.legs.first().from).length, 1e-9); assertBendsBack(other)
        // Offsets are always to the axis, whatever the reference.
        val offset = EmtAssist.steps(EmtAssist.Ask(EmtAssist.Kind.OFFSET, 6.0, 40.0))!!
        assertEquals(Emt.solve(offset, half, Reference.BACK)!!.cut, Emt.solve(offset, half, Reference.INNER)!!.cut, 1e-12)
    }

    /** 30° offset, 6 in high: 12 in between bends on the axis (multiplier 2), shrink 6 × 0.268 ≈ 1 5/8 in (the trade's 1/4 per inch, 1 1/2). */
    @Test fun offsetOf30() {
        assertEquals(2.0, Emt.multiplier(30.0), 1e-9); assertEquals(0.268, Emt.shrink(30.0), 1e-3)
        assertEquals(1.414, Emt.multiplier(45.0), 1e-3); assertEquals(2.613, Emt.multiplier(22.5), 1e-3)
        val r = Emt.solve(EmtAssist.steps(EmtAssist.Ask(EmtAssist.Kind.OFFSET, 6.0, 40.0, angle = 30.0, after = 20.0))!!, half)!!
        assertEquals(12.0, r.legs[1].length, 1e-9)
        assertEquals(40.0, r.legs[1].to.x, 1e-9); assertEquals(6.0, r.legs[1].to.y, 1e-9)     // done where asked, at the height asked
        assertEquals(40 + 6 * Emt.shrink(30.0), r.legs[0].length + r.legs[1].length, 1e-9)    // the second mark moves by the shrink
        assertEquals(12 - Emt.gain(4.0, 30.0), r.marks[1].mark - r.marks[0].mark, 1e-9)       // 0.049 in less than the trade's 12
        assertTrue(abs(r.marks[1].mark - r.marks[0].mark - 12) < 1.0 / 16)
        assertEquals(180.0, r.marks[1].rotate, 0.0); assertEquals(listOf(30.0, 30.0), r.marks.map { round(it.angle * 1e6) / 1e6 })
        assertTrue(r.possible); assertBendsBack(r)
        assertNull(EmtAssist.steps(EmtAssist.Ask(EmtAssist.Kind.OFFSET, 30.0, 10.0)))
    }

    /** Three-point saddle, 45° in the middle and 22.5° at the sides, over 2 in: sides 2 × 2.613 = 5.226 in from the middle. */
    @Test fun threePointSaddle() {
        val r = Emt.solve(EmtAssist.steps(EmtAssist.Ask(EmtAssist.Kind.SADDLE_3, 2.0, 40.0, angle = 45.0, after = 30.0))!!, half)!!
        assertEquals(listOf(22.5, 45.0, 22.5), r.marks.map { round(it.angle * 1e6) / 1e6 })
        assertEquals(5.226, r.legs[1].length, 1e-3); assertEquals(5.226, r.legs[2].length, 1e-3)
        assertEquals(40.0, r.legs[1].to.x, 1e-9); assertEquals(2.0, r.legs[1].to.y, 1e-9); assertEquals(0.0, r.legs[3].to.y, 1e-9)
        assertEquals(listOf(0.0, 180.0, 180.0), r.marks.map { it.rotate })
        assertEquals(r.marks[1].centre - r.marks[0].centre, r.marks[2].centre - r.marks[1].centre, 1e-9)
        assertTrue(r.possible); assertBendsBack(r)
    }

    @Test fun fourPointSaddleAndBackToBack() {
        val r = Emt.solve(EmtAssist.steps(EmtAssist.Ask(EmtAssist.Kind.SADDLE_4, 4.0, 50.0, 12.0, 30.0, 30.0))!!, half)!!
        assertEquals(4, r.marks.size); assertEquals(8.0, r.legs[1].length, 1e-9); assertEquals(0.0, r.legs.last().to.y, 1e-9)
        assertEquals(50.0, (r.legs[2].from.x + r.legs[2].to.x) / 2, 1e-9); assertEquals(listOf(0.0, 180.0, 0.0, 180.0), r.marks.map { it.rotate }); assertBendsBack(r)
        val u = Emt.solve(EmtAssist.steps(EmtAssist.Ask(EmtAssist.Kind.BACK_TO_BACK, 12.0, 24.0, 12.0))!!, half)!!
        // 24 in from back to back: the outsides of the two stubs are exactly that far apart.
        assertEquals(24.0, u.legs[2].to.x - u.legs[0].from.x + half.od, 1e-9); assertEquals(0.0, u.marks[1].rotate, 0.0); assertBendsBack(u)
    }

    /** Right, up, out of the wall: the second bend's plane is at 90° of the first; seen from the start the tube turns anticlockwise. */
    @Test fun turnBetweenPlanes() {
        val out = solve(Step(Dir.RIGHT, 20.0), Step(Dir.UP, 20.0), Step(Dir.FRONT, 20.0), ref = Reference.AXIS)
        assertEquals(-90.0, out.marks[1].rotate, 1e-9); assertBendsBack(out)
        val into = solve(Step(Dir.RIGHT, 20.0), Step(Dir.UP, 20.0), Step(Dir.BACK, 20.0), ref = Reference.AXIS)
        assertEquals(90.0, into.marks[1].rotate, 1e-9); assertBendsBack(into)
        assertEquals(60 - 2 * Emt.gain(4.0, 90.0), out.cut, 1e-9)
        assertEquals(0.0, (EmtShape.bent(out).last().at - Vec(20.0, 20.0, 20.0)).length, 1e-9)
        // Up again after right is a Z: half a turn. Down is a U: no turn.
        assertEquals(180.0, solve(Step(Dir.UP, 20.0), Step(Dir.RIGHT, 20.0), Step(Dir.UP, 20.0)).marks[1].rotate, 0.0)
        assertEquals(0.0, solve(Step(Dir.UP, 20.0), Step(Dir.RIGHT, 20.0), Step(Dir.DOWN, 20.0)).marks[1].rotate, 0.0)
    }

    @Test fun anElbowEachWay() {
        listOf(Dir.RIGHT to Dir.UP, Dir.RIGHT to Dir.DOWN, Dir.UP to Dir.LEFT, Dir.UP to Dir.RIGHT).forEach { (a, b) ->
            val r = solve(Step(a, 20.0), Step(b, 15.0), ref = Reference.AXIS)
            assertEquals(35 - Emt.gain(4.0, 90.0), r.cut, 1e-9);
            assertEquals(20 - 4 - (5 - 4.353), r.marks[0].mark, 1e-9)
            assertEquals(0.0, (EmtShape.bent(r).last().at - (a.axis * 20.0 + b.axis * 15.0)).length, 1e-9); assertBendsBack(r)
        }
    }

    @Test fun customAnglesAndStraightOn() {
        val r = solve(Step(Dir.RIGHT, 20.0), Step(Dir.UP, 10.0, 45.0), Step(Dir.UP, 12.0), ref = Reference.AXIS)
        assertEquals(listOf(45.0, 45.0), r.marks.map { round(it.angle * 1e6) / 1e6 }); assertEquals(0.0, r.marks[1].rotate, 0.0)
        assertEquals(20 + 10 / sqrt(2.0), r.legs.last().to.x, 1e-9); assertBendsBack(r)
        // The same direction twice is one straight leg; so is a diagonal kept on.
        assertEquals(1, solve(Step(Dir.RIGHT, 20.0), Step(Dir.RIGHT, 10.0)).legs.size)
        assertEquals(30.0, solve(Step(Dir.RIGHT, 20.0), Step(Dir.RIGHT, 10.0)).cut, 1e-9)
        assertNull(Emt.solve(emptyList(), half)); assertNull(Emt.solve(listOf(Step(Dir.UP, 0.0)), half))
    }

    @Test fun warnings() {
        assertEquals(listOf(Problem.REVERSAL), problems(solve(Step(Dir.RIGHT, 20.0), Step(Dir.LEFT, 20.0))))
        solve(Step(Dir.RIGHT, 20.0), Step(Dir.UP, 6.0), Step(Dir.RIGHT, 20.0)).let { r ->
            assertEquals(listOf(Problem.TOO_SHORT), problems(r)); assertEquals(8.706, r.notices[0].value, 1e-9); assertEquals(2, r.notices[0].leg) }
        assertEquals(listOf(Problem.SHOE), problems(solve(Step(Dir.RIGHT, 20.0), Step(Dir.UP, 9.0), Step(Dir.RIGHT, 20.0))))
        // Five 90° bends: 450°.
        val five = solve(Step(Dir.RIGHT, 20.0), Step(Dir.UP, 14.0), Step(Dir.RIGHT, 14.0), Step(Dir.UP, 14.0), Step(Dir.RIGHT, 14.0), Step(Dir.UP, 14.0))
        assertEquals(listOf(Problem.OVER_360), problems(five)); assertEquals(450.0, five.notices[0].value, 1e-6)
        assertFalse(Problem.OVER_360 in problems(solve(Step(Dir.RIGHT, 20.0), Step(Dir.UP, 14.0), Step(Dir.RIGHT, 14.0), Step(Dir.UP, 14.0), Step(Dir.RIGHT, 14.0))))
        // A closed loop runs into itself.
        assertTrue(Problem.COLLIDES in problems(solve(Step(Dir.RIGHT, 30.0), Step(Dir.UP, 15.0), Step(Dir.LEFT, 15.0), Step(Dir.DOWN, 30.0))))
        assertFalse(Problem.COLLIDES in problems(solve(Step(Dir.RIGHT, 30.0), Step(Dir.UP, 15.0), Step(Dir.LEFT, 15.0), Step(Dir.FRONT, 10.0), Step(Dir.DOWN, 30.0))))
        assertTrue(Problem.OVER_90 in problems(solve(Step(Dir.RIGHT, 30.0), Step(Dir.UP, 20.0, 45.0), Step(Dir.LEFT, 20.0))))
    }

    /** Longer than 10 ft: the join goes at 120 in, or before the bend it would fall in, and marks are given on their own tube. */
    @Test fun couplings() {
        val long = solve(Step(Dir.RIGHT, 150.0), Step(Dir.UP, 20.0))
        assertEquals(listOf(120.0), long.couplings); assertEquals(2, long.marks[0].piece)
        assertEquals(long.marks[0].mark - 120, long.marks[0].pieceMark, 1e-9); assertEquals(long.cut, long.pieces.sum(), 1e-9)
        val inBend = solve(Step(Dir.RIGHT, 122.0), Step(Dir.UP, 40.0))
        assertTrue(inBend.couplings.single() <= inBend.marks[0].start - 2 + 1e-9); assertTrue(inBend.marks[0].pieceMark >= 0)
        assertTrue(solve(Step(Dir.RIGHT, 100.0)).couplings.isEmpty())
        assertEquals(listOf(120.0, 240.0), solve(Step(Dir.RIGHT, 300.0)).couplings)
    }

    /** A real 1/2 in test bend: 30 in of tube, R 4 → legs that add 30 + 0.706 + 1.717. The helper gives the radius and take-up back. */
    @Test fun calibration() {
        val r = solve(Step(Dir.DOWN, 12.0), Step(Dir.RIGHT, 20.0))
        val c = Emt.calibrate(half.od, r.cut, 12.0, 20.0, r.marks[0].mark)!!
        assertEquals(4.0, c.radius, 1e-9); assertEquals(5.0, c.takeUp!!, 1e-9); assertEquals(32 - r.cut, c.gain, 1e-9)
        assertNull(Emt.calibrate(half.od, 30.0, 12.0, 20.0)!!.takeUp)
        assertNull(Emt.calibrate(half.od, 33.0, 12.0, 20.0)); assertNull(Emt.calibrate(half.od, 5.0, 12.0, 20.0)); assertNull(Emt.calibrate(half.od, 0.0, 12.0, 20.0))
    }

    /** Hundreds of routes in every direction and angle: bent from their marks they come back to the drawing; marks rounded to 1/16 keep each leg within 1/16. */
    @Test fun anyRouteBendsBack() {
        val random = Random(7); var tried = 0
        repeat(600) {
            val size = Size.entries.random(random)
            val steps = List(random.nextInt(1, 8)) { Step(Dir.entries.random(random), 20 + random.nextInt(0, 400) / 8.0, listOf(null, null, 22.5, 30.0, 45.0, 60.0, 17.0).random(random)) }
            val r = Emt.solve(steps, Bender.of(size), Reference.entries.random(random), random.nextBoolean())!!
            if (!r.possible) return@repeat
            tried++; assertBendsBack(r, 1e-6)
            val formula = r.legs.sumOf { it.length } - r.marks.sumOf { Emt.gain(size.radius, it.angle) }
            assertEquals(formula, r.cut, 1e-9)
            val rounded = r.marks.map { m -> round(m.mark * 16) / 16 }
            rounded.zipWithNext().forEachIndexed { i, (a, b) -> assertTrue(abs((b - a) - (r.marks[i + 1].mark - r.marks[i].mark)) <= 1.0 / 16 + 1e-9) }
        }
        assertTrue(tried > 200)
    }

    @Test fun textStoreAndHalfwayBends() {
        assertEquals(12.375, Emt.parse("12 3/8", LengthUnit.IN)!!, 1e-9); assertEquals(30 / 2.54, Emt.parse("30", LengthUnit.CM)!!, 1e-9)
        assertEquals(30 / 2.54, Emt.parse("30 cm", LengthUnit.IN)!!, 1e-9); assertNull(Emt.parse("hola", LengthUnit.IN)); assertNull(Emt.parse("0", LengthUnit.IN)); assertNull(Emt.parse("2 m2", LengthUnit.IN))
        assertEquals("12 3/8″", Emt.text(12.37, LengthUnit.IN)); assertEquals("31,4 cm", Emt.text(12.375, LengthUnit.CM))
        val store = EmtStore(MapValues())
        assertEquals(Size.HALF, store.draft.size); assertEquals(LengthUnit.IN, store.unit); assertFalse(store.own(Size.HALF))
        store.setBender(Size.HALF, half.copy(radius = 4.2)); assertEquals(4.2, store.bender(Size.HALF).radius, 0.0); assertEquals(4.5, store.bender(Size.THREE_QUARTERS).radius, 0.0)
        store.setBender(Size.HALF, null); assertEquals(half, store.bender(Size.HALF))
        store.setBender(Size.HALF, half.copy(radius = -1.0)); assertEquals(half, store.bender(Size.HALF))
        val job = EmtStore.Job(Size.ONE, listOf(Step(Dir.UP, 12.375), Step(Dir.FRONT, 8.0, 22.5)), Reference.AXIS, true)
        store.draft = job; assertEquals(job, store.draft)
        val id = store.save("Cocina", job, 5); assertEquals(id, store.save("cocina", job, 6)); assertEquals(job, store.list().single().job)
        store.delete(id!!); assertTrue(store.list().isEmpty())
        // Nothing bent yet: a straight tube; half way: still the same length.
        val r = solve(Step(Dir.RIGHT, 20.0), Step(Dir.UP, 20.0), Step(Dir.FRONT, 20.0))
        assertEquals(r.cut, (EmtShape.bent(r, 0.0).last().at - r.legs[0].from).length, 1e-9)
        assertEquals(r.cut, EmtShape.bent(r, 1.5).zipWithNext { a, b -> (b.at - a.at).length }.sum(), 0.1)
        // The front view keeps up as up; from the corner, the way out of the wall shows.
        val f = EmtShape.fit(r.legs.map { it.to } + r.legs[0].from, EmtShape.Camera.FRONT, 200.0, 100.0, 10.0)
        assertTrue(f.y(Vec(0.0, 5.0, 0.0)) < f.y(Vec(0.0, 0.0, 0.0))); assertEquals(f.x(Vec(1.0, 0.0, 9.0)), f.x(Vec(1.0, 0.0, 0.0)), 1e-9)
        assertNotNull(EmtShape.Camera.CORNER.dragged(10.0, 200.0).also { assertEquals(89.0, it.pitch, 0.0) })
    }

    /** At the limit a new route is refused; nothing kept is dropped, and one of the same name can still be updated. */
    @Test fun savedRoutesAreNeverDropped() {
        val store = EmtStore(MapValues()); val job = EmtStore.Job(steps = listOf(Step(Dir.UP, 12.0)))
        repeat(EmtStore.MAX) { assertNotNull(store.save("T$it", job, it.toLong())) }
        val before = store.list(); assertEquals(EmtStore.MAX, before.size)
        assertNull(store.save("Otro", job, 999)); assertNull(store.save("", job, 999)); assertEquals(before, store.list())
        assertNotNull(store.save("t0", job.copy(fromEnd = true), 1_000)); assertEquals(EmtStore.MAX, store.list().size); assertTrue(store.list().first().job.fromEnd)
        store.delete(before[5].id); assertNotNull(store.save("Otro", job, 1_001)); assertEquals(EmtStore.MAX, store.list().size)
        // Without a name it takes a free one: it never replaces another.
        val free = EmtStore(MapValues()); val first = free.save("", job, 1)!!; free.save("", job, 2); free.delete(first); free.save("", job, 3); free.save("", job, 4)
        assertEquals(setOf("EMT 1", "EMT 2", "EMT 3"), free.list().map { it.name }.toSet())
    }
}
