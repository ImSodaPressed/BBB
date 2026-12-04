package com.bbb.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Animated exercise demos: a pixel astronaut doing the movement, with the working body parts lit up.
 * Poses live in DemoMotions.kt (generated from tools/demo_motions.py); this renderer is a 1:1 port of
 * tools/demo_render.py, which draws the preview sheets.
 *
 * Angles are degrees: 0 = pointing down, 90 = forward, 180 = up, -90 = back. Each limb's angle is
 * absolute, not relative to its parent.
 */

enum class View { SIDE, FRONT }

/** One keyframe. Second-side limbs (…2) default to the first side's angles. */
class P(
    val torso: Float = 180f, val upper: Float = 0f, val fore: Float = 0f,
    val thigh: Float = 0f, val shin: Float = 0f, val foot: Float = 90f,
    val upper2: Float? = null, val fore2: Float? = null,
    val thigh2: Float? = null, val shin2: Float? = null, val foot2: Float? = null,
    val shrug: Float = 0f, val dx: Float = 0f, val dy: Float = 0f, val face: Float = 1f,
) {
    fun lerp(o: P, t: Double): P {
        fun l(a: Float, b: Float) = (a + (b - a) * t).toFloat()
        return P(
            l(torso, o.torso), l(upper, o.upper), l(fore, o.fore), l(thigh, o.thigh), l(shin, o.shin), l(foot, o.foot),
            l(upper2 ?: upper, o.upper2 ?: o.upper), l(fore2 ?: fore, o.fore2 ?: o.fore),
            l(thigh2 ?: thigh, o.thigh2 ?: o.thigh), l(shin2 ?: shin, o.shin2 ?: o.shin), l(foot2 ?: foot, o.foot2 ?: o.foot),
            l(shrug, o.shrug), l(dx, o.dx), l(dy, o.dy), face,
        )
    }
}

class Motion(val anchor: String, val view: View, val hold: Boolean, val props: Set<String>, val frames: List<P>) {
    /** Loop length: two keyframes go there and back; holds breathe slowly. */
    val millis: Int get() = when { hold -> 3200; frames.size == 2 -> 2600; else -> 900 * frames.size }
}

private class V(val x: Double, val y: Double)

private object Demo {
    const val G = 160
    const val SCALE = 100.0
    const val U = G / 64.0
    const val NECK = .035; const val HEAD = .07; const val TORSO = .30; const val UPPER = .16; const val FORE = .15
    const val THIGH = .24; const val SHIN = .23; const val FOOT = .075
    const val W_TORSO = 13.0; const val W_UPPER = 7.0; const val W_FORE = 6.0; const val W_THIGH = 9.5; const val W_SHIN = 7.5; const val W_FOOT = 5.0

    val SUIT = 0xFFE8ECF5.toInt(); val FAR = 0xFF969CB4.toInt(); val VISOR = 0xFF1B2A5E.toInt(); val GLINT = 0xFFBFE6FF.toInt()
    val PROP = 0xFF6E76A0.toInt(); val METAL = 0xFF464C6E.toInt(); val PLATE = 0xFF585F87.toInt()
    val HOT = 0xFFF0602E.toInt(); val WARM = 0xFFB5413A.toInt()
    val BOOT = 0xFFC9CEDD.toInt(); val GLOVE = 0xFFC9CEDD.toInt(); val BELT = 0xFF8E96B0.toInt()

    fun dir(a: Double): V { val r = a * PI / 180; return V(sin(r), cos(r)) }
    fun add(p: V, a: Float, l: Double): V { val d = dir(a.toDouble()); return V(p.x + d.x * l, p.y + d.y * l) }

    fun joints(p: P, view: View): HashMap<String, V> {
        val hip = V(0.0, 0.0)
        var sh = add(hip, p.torso, TORSO); sh = V(sh.x, sh.y - p.shrug)
        val j = HashMap<String, V>()
        j["hip"] = hip; j["shoulder"] = sh; j["head"] = add(sh, p.torso, NECK + HEAD)
        if (view == View.FRONT) {
            val sw = .085; val hw = .055
            for ((side, sgn) in listOf("" to 1.0, "2" to -1.0)) {
                val s0 = V(sw * sgn, sh.y); val h0 = V(hw * sgn, 0.0)
                val e = add(V(0.0, 0.0), p.upper, UPPER); val w = add(e, p.fore, FORE)
                val k = add(V(0.0, 0.0), p.thigh, THIGH); val a = add(k, p.shin, SHIN)
                j["shoulder$side"] = s0; j["hip$side"] = h0
                j["elbow$side"] = V(s0.x + e.x * sgn, s0.y + e.y); j["hand$side"] = V(s0.x + w.x * sgn, s0.y + w.y)
                j["knee$side"] = V(h0.x + k.x * sgn, h0.y + k.y); j["ankle$side"] = V(h0.x + a.x * sgn, h0.y + a.y)
                j["toe$side"] = V(j["ankle$side"]!!.x + .03 * sgn, j["ankle$side"]!!.y)
            }
            j["head"] = V(0.0, sh.y - NECK - HEAD)
            return j
        }
        j["elbow"] = add(sh, p.upper, UPPER); j["hand"] = add(j["elbow"]!!, p.fore, FORE)
        j["elbow2"] = add(sh, p.upper2 ?: p.upper, UPPER); j["hand2"] = add(j["elbow2"]!!, p.fore2 ?: p.fore, FORE)
        j["knee"] = add(hip, p.thigh, THIGH); j["ankle"] = add(j["knee"]!!, p.shin, SHIN); j["toe"] = add(j["ankle"]!!, p.foot, FOOT)
        j["knee2"] = add(hip, p.thigh2 ?: p.thigh, THIGH); j["ankle2"] = add(j["knee2"]!!, p.shin2 ?: p.shin, SHIN)
        j["toe2"] = add(j["ankle2"]!!, p.foot2 ?: p.foot, FOOT)
        return j
    }

    /** Keyframe i's joints with the anchor pinned to keyframe 0's anchor (plus dx/dy). */
    fun frameJoints(m: Motion, i: Int): Map<String, V> {
        val base = joints(m.frames[0], m.view)[m.anchor]!!
        val p = m.frames[i]; val j = joints(p, m.view); val a = j[m.anchor]!!
        val sx = base.x - a.x + p.dx; val sy = base.y - a.y + p.dy
        return j.mapValues { V(it.value.x + sx, it.value.y + sy) }
    }

    fun jointsAt(m: Motion, t: Double): Map<String, V> {
        val n = m.frames.size
        val (i, k, u) = if (n == 2) {
            var u = if (t < .5) t * 2 else 2 - t * 2
            u = u * u * (3 - 2 * u)
            Triple(0, 1, u)
        } else {
            val x = t * n; val i = floor(x).toInt() % n; var u = x - floor(x); u = u * u * (3 - 2 * u)
            Triple(i, (i + 1) % n, u)
        }
        val a = frameJoints(m, i)[m.anchor]!!; val b = frameJoints(m, k)[m.anchor]!!
        val j = joints(m.frames[i].lerp(m.frames[k], u), m.view)
        val anc = V(a.x + (b.x - a.x) * u, a.y + (b.y - a.y) * u)
        val s = V(anc.x - j[m.anchor]!!.x, anc.y - j[m.anchor]!!.y)
        return j.mapValues { V(it.value.x + s.x, it.value.y + s.y) }
    }

    fun bounds(m: Motion): DoubleArray {
        val pts = m.frames.indices.flatMap { frameJoints(m, it).values }
        return doubleArrayOf(pts.minOf { it.x } - .08, pts.maxOf { it.x } + .08, pts.minOf { it.y } - .1, pts.maxOf { it.y })
    }
}

/** A G×G grid of colours (0 = empty). */
private class Grid {
    val g = IntArray(Demo.G * Demo.G)
    fun px(x: Double, y: Double, c: Int) {
        val xi = floor(x).toInt(); val yi = floor(y).toInt()
        if (xi in 0 until Demo.G && yi in 0 until Demo.G) g[yi * Demo.G + xi] = c
    }
    fun line(a: V, b: V, c: Int, w: Double) {
        val n = (max(kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y)) * 2).toInt() + 1
        val r = w / 2
        for (i in 0..n) {
            val t = i.toDouble() / n; val x = a.x + (b.x - a.x) * t; val y = a.y + (b.y - a.y) * t
            for (yy in (y - r).toInt() - 1..(y + r).toInt() + 1) for (xx in (x - r).toInt() - 1..(x + r).toInt() + 1) {
                if ((xx + .5 - x) * (xx + .5 - x) + (yy + .5 - y) * (yy + .5 - y) <= r * r + .15) px(xx.toDouble(), yy.toDouble(), c)
            }
        }
    }
    fun disc(c: V, r: Double, col: Int) {
        for (yy in (c.y - r).toInt() - 1..(c.y + r).toInt() + 1) for (xx in (c.x - r).toInt() - 1..(c.x + r).toInt() + 1) {
            if ((xx + .5 - c.x) * (xx + .5 - c.x) + (yy + .5 - c.y) * (yy + .5 - c.y) <= r * r) px(xx.toDouble(), yy.toDouble(), col)
        }
    }
    fun rect(x0: Double, y0: Double, x1: Double, y1: Double, c: Int) {
        for (yy in min(y0, y1).toInt()..max(y0, y1).toInt()) for (xx in min(x0, x1).toInt()..max(x0, x1).toInt()) px(xx.toDouble(), yy.toDouble(), c)
    }
}

/** Which body segments the exercise works: 'p' = main mover, 'h' = helper. */
private fun segmentWork(info: ExerciseInfo): Map<String, Char> {
    val segs = mapOf(
        "torso" to setOf(Muscle.CHEST, Muscle.ABS, Muscle.LATS, Muscle.UPPER_BACK, Muscle.LOWER_BACK),
        "upper" to setOf(Muscle.SHOULDERS, Muscle.BICEPS, Muscle.TRICEPS),
        "fore" to setOf(Muscle.FOREARMS),
        "thigh" to setOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES),
        "shin" to setOf(Muscle.CALVES),
    )
    return segs.mapNotNull { (seg, ms) ->
        when {
            info.primary.any { it in ms } -> seg to 'p'
            info.helpers.any { it in ms } -> seg to 'h'
            else -> null
        }
    }.toMap()
}

private fun render(m: Motion, t: Double, work: Map<String, Char>, equip: Equip): IntArray {
    with(Demo) {
        val face = m.frames[0].face.toDouble()
        val b = bounds(m); val x0 = b[0]; val x1 = b[1]; val y0 = b[2]; val y1 = b[3]
        val sc = minOf(SCALE, (G - 14) / max(x1 - x0, .01), (G - 14) / max(y1 - y0, .01))
        val ox = G / 2.0 - (x0 + x1) / 2 * sc; val oy = G / 2.0 - (y0 + y1) / 2 * sc + 1
        fun S(p: V) = V(p.x * sc + ox, p.y * sc + oy)
        val f0 = frameJoints(m, 0).mapValues { S(it.value) }
        val j = jointsAt(m, t).mapValues { S(it.value) }
        fun J(k: String) = j[k]!!
        fun F(k: String) = f0[k]!!
        val floorY = y1 * sc + oy + 3
        val cv = Grid(); val pr = m.props
        fun col(seg: String, base: Int = SUIT) = when (work[seg]) { 'p' -> HOT; 'h' -> WARM; else -> base }
        fun dim(c: Int): Int {
            val r = ((c shr 16) and 255) * 7 / 10; val g = ((c shr 8) and 255) * 7 / 10; val bl = (c and 255) * 7 / 10
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
        fun far(seg: String) = if (work[seg] != null) dim(col(seg, FAR)) else FAR
        val minX = f0.values.minOf { it.x }; val maxX = f0.values.maxOf { it.x }

        // props behind the figure
        val grounded = setOf("step", "wall", "wall_back", "parallel_bars", "bench_behind", "bench_back", "low_bar", "seat", "seat_recline", "bench", "bench_prone")
        if (pr.any { it.startsWith("floor") } || pr.any { it in grounded }) cv.rect(1.0, floorY, G - 2 * U, floorY + U, PROP)
        if ("bar" in pr) { val hy = F("hand").y - 1.5 * U; cv.rect(4 * U, hy, G - 5 * U, hy + U, METAL) }
        if ("low_bar" in pr) { val h = F("hand"); cv.rect(h.x - 4 * U, h.y - U, h.x + 4 * U, h.y - U, METAL); cv.rect(h.x + 4 * U, h.y - U, h.x + 4 * U, floorY, METAL) }
        if ("parallel_bars" in pr) {
            val h = F("hand")
            cv.rect(h.x - 8 * U, h.y + 1.5 * U, h.x + 8 * U, h.y + 1.5 * U, METAL)
            cv.rect(h.x - 7 * U, h.y + 1.5 * U, h.x - 7 * U, floorY, METAL); cv.rect(h.x + 7 * U, h.y + 1.5 * U, h.x + 7 * U, floorY, METAL)
        }
        if ("wall" in pr) { val x = minX - 3 * U; cv.rect(x, 2.0, x + U, floorY, PROP) }
        if ("wall_back" in pr) { val x = minX - 1.5 * U; cv.rect(x - U, 2.0, x, floorY, PROP) }
        if ("step" in pr) { val tt = F("toe"); cv.rect(tt.x - 6 * U, tt.y + 1.5 * U, tt.x + U, floorY, PROP) }
        if ("bench" in pr || "bench_prone" in pr) {
            val a = F("shoulder"); val h = F("hip"); val y = max(a.y, h.y) + 3.5 * U
            val xa = min(a.x, h.x) - 2 * U; val xb = max(a.x, h.x) + 2 * U
            cv.rect(xa, y, xb, y + U, METAL); cv.rect(xa + 2 * U, y + U, xa + 2 * U, floorY, METAL); cv.rect(xb - 2 * U, y + U, xb - 2 * U, floorY, METAL)
        }
        if ("bench_back" in pr) { val a = F("shoulder"); val y = a.y + 3.5 * U; cv.rect(a.x - 5 * U, y, a.x + 2 * U, y + U, METAL); cv.rect(a.x - 2 * U, y + U, a.x - 2 * U, floorY, METAL) }
        if ("bench_behind" in pr) { val h = F("hand"); cv.rect(h.x - 7 * U, h.y + 1.5 * U, h.x + 2 * U, h.y + 2.5 * U, METAL); cv.rect(h.x - 5 * U, h.y + 2.5 * U, h.x - 5 * U, floorY, METAL) }
        if ("seat" in pr) { val h = F("hip"); cv.rect(h.x - 3 * U, h.y + 3 * U, h.x + 5 * U, h.y + 4 * U, METAL); cv.rect(h.x, h.y + 4 * U, h.x + U, floorY, METAL) }
        if ("seat_recline" in pr) {
            val h = F("hip"); val s = F("shoulder")
            cv.line(V(h.x + U, h.y + 3 * U), V(s.x + U, s.y + 3 * U), METAL, 2.0); cv.rect(h.x, h.y + 3 * U, h.x + U, floorY, METAL)
        }
        var pulley: V? = when {
            "cable_high" in pr -> V(maxX + 5 * U, 3 * U)
            "cable_mid" in pr -> V(G - 4 * U, F("shoulder").y)
            "cable_low" in pr -> V(G - 4 * U, floorY - 2 * U)
            else -> null
        }
        if (pulley == null && equip == Equip.CABLE) pulley = V(G - 4 * U, floorY - 2 * U)

        // far-side limbs (side view)
        if (m.view == View.SIDE) {
            cv.line(J("hip"), J("knee2"), far("thigh"), W_THIGH); cv.line(J("knee2"), J("ankle2"), far("shin"), W_SHIN); cv.line(J("ankle2"), J("toe2"), FAR, W_FOOT)
            cv.line(J("shoulder"), J("elbow2"), far("upper"), W_UPPER); cv.line(J("elbow2"), J("hand2"), far("fore"), W_FORE); cv.disc(J("hand2"), W_FORE / 2 + 1, FAR)
            cv.disc(J("knee2"), W_SHIN / 2 + .5, far("shin"))
        }
        val headR = HEAD * sc
        if (m.view == View.FRONT) {
            for (sd in listOf("", "2")) {
                cv.line(J("hip$sd"), J("knee$sd"), col("thigh"), W_THIGH); cv.line(J("knee$sd"), J("ankle$sd"), col("shin"), W_SHIN)
                cv.line(J("ankle$sd"), J("toe$sd"), SUIT, W_FOOT)
            }
            cv.line(V((J("shoulder").x + J("shoulder2").x) / 2, J("shoulder").y + 3), V((J("hip").x + J("hip2").x) / 2, J("hip").y - 2), col("torso"), 17.0)
            cv.line(J("shoulder2"), J("shoulder"), col("torso"), 8.0)
            for (sd in listOf("", "2")) {
                cv.line(J("shoulder$sd"), J("elbow$sd"), col("upper"), W_UPPER); cv.line(J("elbow$sd"), J("hand$sd"), col("fore"), W_FORE)
            }
            val hc = J("head")
            cv.disc(hc, headR + 1, BELT); cv.disc(hc, headR, SUIT); cv.disc(V(hc.x, hc.y + 1.5), headR * .64, VISOR); cv.disc(V(hc.x - 2, hc.y - .5), 1.3, GLINT)
            for (sd in listOf("", "2")) { cv.disc(J("hand$sd"), W_FORE / 2 + 1, GLOVE); cv.disc(J("ankle$sd"), W_FOOT / 2 + 1.5, BOOT) }
        } else {
            cv.line(J("hip"), J("knee"), col("thigh"), W_THIGH); cv.disc(J("knee"), W_SHIN / 2 + .5, col("shin"))
            cv.line(J("knee"), J("ankle"), col("shin"), W_SHIN); cv.line(J("ankle"), J("toe"), BOOT, W_FOOT); cv.disc(J("ankle"), W_FOOT / 2 + 1, BOOT)
            cv.line(J("hip"), J("shoulder"), col("torso"), W_TORSO)
            // belt
            val bp = J("hip"); val tp = J("shoulder"); val n = hypot(tp.x - bp.x, tp.y - bp.y).takeIf { it > 0 } ?: 1.0
            val ux = (tp.x - bp.x) / n; val uy = (tp.y - bp.y) / n
            cv.line(V(bp.x + ux * 2.5 - uy * 6, bp.y + uy * 2.5 + ux * 6), V(bp.x + ux * 2.5 + uy * 6, bp.y + uy * 2.5 - ux * 6), BELT, 2.5)
            // helmet with the visor facing the body's front
            val hc = J("head"); val vx = hc.x - tp.x; val vy = hc.y - tp.y; val hn = hypot(vx, vy).takeIf { it > 0 } ?: 1.0
            val fx = vy / hn * face; val fy = -vx / hn * face
            cv.disc(hc, headR + 1, BELT); cv.disc(hc, headR, SUIT)
            val vc = V(hc.x + fx * headR * .32, hc.y + fy * headR * .32)
            cv.disc(vc, headR * .62, VISOR); cv.disc(V(vc.x - 1.5, vc.y - 1.5), 1.3, GLINT)
            cv.disc(tp, W_UPPER / 2 + 1.5, col("upper"))
            cv.line(tp, J("elbow"), col("upper"), W_UPPER); cv.disc(J("elbow"), W_FORE / 2 + .5, col("fore"))
            cv.line(J("elbow"), J("hand"), col("fore"), W_FORE); cv.disc(J("hand"), W_FORE / 2 + 1, GLOVE)
        }
        // equipment and cables in front
        val hands = listOf(J("hand")) + if (m.view == View.FRONT) listOf(J("hand2")) else emptyList()
        pulley?.let { pl ->
            hands.forEach { cv.line(pl, it, PROP, 1.5) }
            cv.disc(pl, 3.5, METAL)
        }
        if ("wheel" in pr) { val h = J("hand"); cv.disc(V(h.x, h.y + 3), 5.5, METAL); cv.disc(V(h.x, h.y + 3), 2.0, PROP) }
        hands.forEach { h ->
            when (equip) {
                Equip.BARBELL -> { cv.disc(h, 8.0, METAL); cv.disc(h, 6.5, PLATE); cv.disc(h, 2.0, PROP) }
                Equip.DUMBBELL -> {
                    cv.rect(h.x - 5, h.y - 1, h.x + 5, h.y + 1, METAL)
                    cv.rect(h.x - 6, h.y - 3.5, h.x - 3, h.y + 3.5, METAL); cv.rect(h.x + 3, h.y - 3.5, h.x + 6, h.y + 3.5, METAL)
                }
                else -> {}
            }
        }
        return cv.g
    }
}

/** The looping demo for one exercise. */
@Composable
fun ExerciseAnimation(info: ExerciseInfo, modifier: Modifier = Modifier) {
    val motion = MOTIONS[info.motion] ?: MOTIONS.getValue("SQUAT")
    val work = remember(info) { segmentWork(info) }
    val t by rememberInfiniteTransition(label = "demo").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(motion.millis, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
    Canvas(modifier.aspectRatio(1f)) {
        val grid = render(motion, t.toDouble(), work, info.equip)
        val g = Demo.G
        val p = size.width / g
        // draw each horizontal run of one colour as a single rectangle
        for (y in 0 until g) {
            var x = 0
            while (x < g) {
                val c = grid[y * g + x]
                if (c == 0) { x++; continue }
                var e = x + 1
                while (e < g && grid[y * g + e] == c) e++
                drawRect(Color(c), Offset(x * p, y * p), Size((e - x) * p + 0.5f, p + 0.5f))
                x = e
            }
        }
    }
}
