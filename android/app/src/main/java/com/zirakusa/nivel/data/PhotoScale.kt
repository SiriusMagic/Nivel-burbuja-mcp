package com.zirakusa.nivel.data

import kotlin.math.abs
import kotlin.math.hypot

/**
 * «Anotar foto o PDF»: measuring on a picture. Either a straight [Scale] (two points whose real distance you know:
 * metres per pixel) or a [Perspective] (the four corners of something rectangular of known size, such as a door or a
 * tile: a homography straightens the plane, so things on that plane measure right even when photographed at an
 * angle). Then lengths, angles and areas of points tapped on the picture. Pixels in, metres out. Pure and tested.
 */
object PhotoScale {
    data class Px(val x: Double, val y: Double)

    /** How a pixel becomes a point in metres on the measured plane. */
    fun interface Mapping { fun toPlane(p: Px): Area.Point? }

    /** [metres] between [a] and [b] on the picture. Null when the two points are the same. */
    class Scale private constructor(val metresPerPixel: Double) : Mapping {
        override fun toPlane(p: Px) = Area.Point(p.x * metresPerPixel, p.y * metresPerPixel)
        companion object {
            fun of(a: Px, b: Px, metres: Double): Scale? {
                val px = hypot(b.x - a.x, b.y - a.y)
                if (px < 1e-9 || !metres.isFinite() || metres <= 0) return null
                return Scale(metres / px)
            }
        }
    }

    /**
     * [corners] of a real rectangle [width] × [height] metres, in order round it (top-left, top-right, bottom-right,
     * bottom-left as seen). Null when the four points cannot make one (three in a line).
     */
    class Perspective private constructor(private val h: DoubleArray) : Mapping {
        override fun toPlane(p: Px): Area.Point? {
            val w = h[6] * p.x + h[7] * p.y + 1.0
            if (abs(w) < 1e-12) return null
            return Area.Point((h[0] * p.x + h[1] * p.y + h[2]) / w, (h[3] * p.x + h[4] * p.y + h[5]) / w)
        }
        companion object {
            fun of(corners: List<Px>, width: Double, height: Double): Perspective? {
                if (corners.size != 4 || !width.isFinite() || !height.isFinite() || width <= 0 || height <= 0) return null
                val target = listOf(Area.Point(0.0, 0.0), Area.Point(width, 0.0), Area.Point(width, height), Area.Point(0.0, height))
                return homography(corners, target)?.let(::Perspective)
            }
        }
    }

    /**
     * The 3×3 matrix (h33 = 1) taking four [from] points to four [to] points: eight equations solved by Gaussian
     * elimination with pivoting. Null when they are degenerate.
     */
    fun homography(from: List<Px>, to: List<Area.Point>): DoubleArray? {
        val a = Array(8) { DoubleArray(9) }
        for (i in 0 until 4) {
            val (x, y) = from[i]; val u = to[i].x; val v = to[i].y
            a[2 * i] = doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y, u)
            a[2 * i + 1] = doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y, v)
        }
        for (col in 0 until 8) {
            val pivot = (col until 8).maxByOrNull { abs(a[it][col]) }!!
            if (abs(a[pivot][col]) < 1e-12) return null
            val tmp = a[col]; a[col] = a[pivot]; a[pivot] = tmp
            for (r in 0 until 8) if (r != col) {
                val k = a[r][col] / a[col][col]
                if (k != 0.0) for (c in col..8) a[r][c] -= k * a[col][c]
            }
        }
        val h = DoubleArray(8) { a[it][8] / a[it][it] }
        if (h.any { !it.isFinite() }) return null
        return h
    }

    /** The real length between two tapped points. */
    fun length(m: Mapping, a: Px, b: Px): Double? {
        val p = m.toPlane(a) ?: return null; val q = m.toPlane(b) ?: return null
        return Area.distance(p, q)
    }

    /** The real angle at [vertex] (degrees) between the lines to [a] and [b]. */
    fun angle(m: Mapping, a: Px, vertex: Px, b: Px): Double? {
        val p = m.toPlane(a) ?: return null; val v = m.toPlane(vertex) ?: return null; val q = m.toPlane(b) ?: return null
        return Shapes.angle(Tape.Point3(p.x, p.y, 0.0), Tape.Point3(v.x, v.y, 0.0), Tape.Point3(q.x, q.y, 0.0))
    }

    /** The real area and perimeter of an outline tapped round (shoelace, [Area.polygon]). */
    fun area(m: Mapping, outline: List<Px>): Area.Result {
        val pts = outline.map { m.toPlane(it) ?: return Area.Result.no(Area.Problem.NOT_POSITIVE) }
        return Area.polygon(pts)
    }

    /** A pixel of a [width] × [height] picture after turning it 90° clockwise (the new picture is height × width). */
    fun rotate(p: Px, height: Int): Px = Px(height - p.y, p.x)

    /** One note on the open picture, for the AI: its kind, its text (a measure or what was typed) and its pixels. */
    data class Note(val kind: String, val text: String, val points: List<Px>)
    /** The open picture (never its pixels): size, PDF page, whether it has a scale or a perspective, and the notes. */
    data class Sheet(val width: Int, val height: Int, val page: Int, val pages: Int, val scaled: Boolean, val notes: List<Note>, val at: Long)
}
