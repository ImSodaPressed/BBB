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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Animated exercise demos: a pixel astronaut doing the movement, with the working body parts lit up.
 *
 * The movements are posed and checked in tools/demo_motions.py (joint limits, planted hands and
 * feet, nothing through the floor) and baked into DemoMotions.kt as joint positions per frame.
 * This file only draws them; it is a 1:1 port of tools/demo_render.py, which makes preview sheets.
 */

/** One prop: 0 floor, 1 rect, 2 line, 3 bar end-on, 4 pulley + cable, 5 pad on a limb, 6 foot plate, 7 disc at a joint. */
internal class Prop(val kind: Int, val v: FloatArray, val color: Int = 0, val j: IntArray = IntArray(0))

internal class DemoMotion(val front: Boolean, val hold: Boolean, val sc: Float, val props: List<Prop>, val data: String) {
    /** x,y pairs: frame f, joint k → index (f * JOINTS + k) * 2. */
    val pts: FloatArray by lazy {
        val a = FloatArray(data.length / 2)
        for (i in a.indices) a[i] = ((code(data[i * 2]) shl 6 or code(data[i * 2 + 1])) - 600) / 10f
        a
    }
    val frames: Int get() = pts.size / (JOINTS * 2)
    /** One baked frame per 100 ms. */
    val millis: Int get() = frames * 100

    private fun code(c: Char): Int = when (c) {
        in 'A'..'Z' -> c - 'A'
        in 'a'..'z' -> c - 'a' + 26
        in '0'..'9' -> c - '0' + 52
        '-' -> 62
        else -> 63
    }

    companion object { const val JOINTS = 18 }
}

private class V(val x: Double, val y: Double)

private object Demo {
    const val G = 160
    // joint indices in the baked data
    const val HIP = 0; const val SHOULDER = 1; const val NECK = 2; const val HEAD = 3; const val ELBOW = 4; const val HAND = 5
    const val KNEE = 6; const val ANKLE = 7; const val TOE = 8; const val ELBOW2 = 9; const val HAND2 = 10; const val KNEE2 = 11
    const val ANKLE2 = 12; const val TOE2 = 13; const val SHOULDER_R = 14; const val SHOULDER_L = 15; const val HIP_R = 16; const val HIP_L = 17

    fun rgb(c: Int) = (0xFF shl 24) or c
    val OUT = rgb(0x101226)
    val SUIT = rgb(0xEEF1F8); val SUIT_SH = rgb(0xB2BAD2)
    val FAR = rgb(0x9299B6); val FAR_SH = rgb(0x707696)
    val HOT = rgb(0xF66834); val HOT_SH = rgb(0xC44222)
    val WARM = rgb(0xCC5C4A); val WARM_SH = rgb(0x963A34)
    val BLUE = rgb(0x5884E2); val BLUE_SH = rgb(0x3A5CB0)
    val GLOVE = rgb(0xD6DAE8); val GLOVE_SH = rgb(0xA0A6C0)
    val BOOT = rgb(0x7C84A6); val BOOT_SH = rgb(0x5C6284); val SOLE = rgb(0x3A3E5C)
    val VISOR = rgb(0x182254); val VISOR2 = rgb(0x2C4696); val GLINT = rgb(0xC8E8FF); val GOLD = rgb(0xECBA52)
    val PACK = rgb(0xCED2E0); val PACK_SH = rgb(0x969CB6)
    val PANEL = rgb(0x343A5C); val LIGHTS = intArrayOf(rgb(0xFA5A46), rgb(0x78E282), rgb(0x78B4FF))
    val METAL = rgb(0x464C6E); val PLATE = rgb(0x5C648C); val PLATE_HI = rgb(0x8088B0)
    val CABLE = rgb(0x969EC4); val FLOOR1 = rgb(0x3C4268); val FLOOR2 = rgb(0x282C4E)
    const val LX = -.55; const val LY = -.83

    fun dim(c: Int, f: Double): Int {
        val r = (((c shr 16) and 255) * f).toInt(); val g = (((c shr 8) and 255) * f).toInt(); val b = ((c and 255) * f).toInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}

/** A G×G grid of colours (0 = empty). */
private class Grid {
    val g = IntArray(Demo.G * Demo.G)
    fun px(x: Double, y: Double, c: Int) {
        val xi = floor(x).toInt(); val yi = floor(y).toInt()
        if (xi in 0 until Demo.G && yi in 0 until Demo.G) g[yi * Demo.G + xi] = c
    }
    /** Round-capped thick segment: every pixel whose centre is within w/2 of the segment. */
    fun line(a: V, b: V, w: Double, c: Int) {
        val r = w / 2
        val x0 = max((min(a.x, b.x) - r - 1).toInt(), 0); val x1 = min((max(a.x, b.x) + r + 2).toInt(), Demo.G)
        val y0 = max((min(a.y, b.y) - r - 1).toInt(), 0); val y1 = min((max(a.y, b.y) + r + 2).toInt(), Demo.G)
        val dx = b.x - a.x; val dy = b.y - a.y; val l2 = dx * dx + dy * dy
        for (y in y0 until y1) for (x in x0 until x1) {
            val px = x + .5; val py = y + .5
            val t = if (l2 == 0.0) 0.0 else ((px - a.x) * dx + (py - a.y) * dy) / l2
            val tt = if (t < 0) 0.0 else if (t > 1) 1.0 else t
            val qx = a.x + dx * tt - px; val qy = a.y + dy * tt - py
            if (qx * qx + qy * qy <= r * r) g[y * Demo.G + x] = c
        }
    }
    fun disc(c: V, r: Double, col: Int) = line(c, c, r * 2, col)
    fun rect(x0: Double, y0: Double, x1: Double, y1: Double, c: Int) {
        for (yy in min(y0, y1).toInt()..max(y0, y1).toInt()) for (xx in min(x0, x1).toInt()..max(x0, x1).toInt()) px(xx.toDouble(), yy.toDouble(), c)
    }
}

private fun unit(x: Double, y: Double): V { val n = hypot(x, y).takeIf { it > 0 } ?: 1.0; return V(x / n, y / n) }

/** Which body segments the exercise works: 'p' = main mover, 'h' = helper. */
private fun segmentWork(info: ExerciseInfo): Map<String, Char> {
    val segs = mapOf(
        "torso" to setOf(Muscle.CHEST, Muscle.ABS, Muscle.LATS, Muscle.UPPER_BACK, Muscle.LOWER_BACK),
        "upper" to setOf(Muscle.SHOULDERS, Muscle.BICEPS, Muscle.TRICEPS),
        "fore" to setOf(Muscle.FOREARMS),
        "thigh" to setOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.ADDUCTORS),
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

private fun render(m: DemoMotion, t: Double, work: Map<String, Char>, equip: Equip): IntArray = with(Demo) {
    val n = m.frames; val x = t * n; val i = floor(x).toInt() % n; val u = x - floor(x); val k = (i + 1) % n
    val pts = m.pts; val J = DemoMotion.JOINTS
    fun P(q: Int): V {
        val a = (i * J + q) * 2; val b = (k * J + q) * 2
        return V(pts[a] + (pts[b] - pts[a]) * u, pts[a + 1] + (pts[b + 1] - pts[a + 1]) * u)
    }
    val jt = Array(J) { P(it) }
    val sc = m.sc.toDouble(); val g = Grid(); val side = !m.front
    val wTorso = .15 * sc; val wUpper = .068 * sc; val wFore = .06 * sc; val wThigh = .09 * sc; val wShin = .072 * sc; val wFoot = .055 * sc
    val hr = .082 * sc
    fun colr(seg: String, far: Boolean = false): Pair<Int, Int> = when (work[seg]) {
        'p' -> if (!far) HOT to HOT_SH else HOT_SH to dim(HOT_SH, .8)
        'h' -> if (!far) WARM to WARM_SH else WARM_SH to dim(WARM_SH, .8)
        else -> if (far) FAR to FAR_SH else SUIT to SUIT_SH
    }
    /** Outlined, two-tone segment lit from the top-left. */
    fun limb(a: V, b: V, w: Double, c: Pair<Int, Int>) {
        g.line(a, b, w + 2, OUT); g.line(a, b, w, c.second)
        val d = unit(b.x - a.x, b.y - a.y); var nx = -d.y; var ny = d.x
        if (nx * LX + ny * LY < 0) { nx = -nx; ny = -ny }
        val o = min(1.2, w * .18)
        g.line(V(a.x + nx * o, a.y + ny * o), V(b.x + nx * o, b.y + ny * o), max(w - 2.2, 1.0), c.first)
    }
    fun foot(a: V, b: V, kn: V, far: Boolean = false) {
        val d = unit(b.x - a.x, b.y - a.y); var nx = -d.y; var ny = d.x
        if (nx * (kn.x - a.x) + ny * (kn.y - a.y) > 0) { nx = -nx; ny = -ny }
        val w = wFoot + 2
        g.line(a, b, w + 2, OUT); g.line(a, b, w, if (far) FAR_SH else BOOT_SH)
        g.line(V(a.x - nx * .8, a.y - ny * .8), V(b.x - nx * .8, b.y - ny * .8), max(w - 2.5, 1.0), if (far) FAR else BOOT)
        val o = w / 2 - .6
        g.line(V(a.x + nx * o - d.x, a.y + ny * o - d.y), V(b.x + nx * o + d.x * .5, b.y + ny * o + d.y * .5), 1.6, SOLE)
    }
    fun glove(c: V, far: Boolean = false) {
        val r = wFore / 2 + 1.4
        g.disc(c, r + 1, OUT); g.disc(c, r, if (far) FAR_SH else GLOVE_SH); g.disc(V(c.x - .5, c.y - .6), r - 1.2, if (far) FAR else GLOVE)
    }
    /** A thin band across the segment a→b at fraction [at]. */
    fun cuff(a: V, b: V, at: Double, w: Double, c: Int) {
        val d = unit(b.x - a.x, b.y - a.y); val p = V(a.x + (b.x - a.x) * at, a.y + (b.y - a.y) * at)
        val h = w / 2 - .6
        g.line(V(p.x + d.y * h, p.y - d.x * h), V(p.x - d.y * h, p.y + d.x * h), 1.8, c)
    }
    fun helmet(c: V, fx: Double, fy: Double, ux: Double, uy: Double) {
        val r = hr
        g.disc(c, r + 1, OUT); g.disc(c, r, SUIT_SH); g.disc(V(c.x - .7, c.y - .9), r - 1.3, SUIT)
        val vc = V(c.x + fx * r * .3 + ux * r * .05, c.y + fy * r * .3 + uy * r * .05); val vr = r * .7
        for (yy in (c.y - r - 2).toInt() until (c.y + r + 3).toInt()) for (xx in (c.x - r - 2).toInt() until (c.x + r + 3).toInt()) {
            val px = xx + .5; val py = yy + .5
            if ((px - c.x) * (px - c.x) + (py - c.y) * (py - c.y) > (r - .6) * (r - .6)) continue
            val dd = hypot(px - vc.x, py - vc.y)
            if (dd <= vr) g.px(xx.toDouble(), yy.toDouble(), if ((px - vc.x) * LX + (py - vc.y) * LY < vr * .25) VISOR else VISOR2)
            else if (dd <= vr + 1.1) g.px(xx.toDouble(), yy.toDouble(), GOLD)
        }
        val gl = V(vc.x + LX * vr * .45, vc.y + LY * vr * .45); g.disc(gl, max(1.0, r * .13), GLINT)
        g.disc(V(gl.x + fx * 2.2 - LX * 1.5, gl.y + fy * 2.2 - LY * 1.5), .7, GLINT)
        if (side) { // comms ear-piece at the back of the helmet
            val ep = V(c.x - fx * r * .35, c.y - fy * r * .35); g.disc(ep, r * .24 + 1, OUT); g.disc(ep, r * .24, BLUE)
        }
    }

    // ---------------- props behind the figure
    for (p in m.props) {
        val v = p.v
        when (p.kind) {
            0 -> { g.rect(0.0, v[0].toDouble(), G - 1.0, v[0] + 1.0, FLOOR1); g.rect(0.0, v[0] + 2.0, G - 1.0, v[0] + 2.0, FLOOR2) }
            1 -> { g.rect(v[0] - 1.0, v[1] - 1.0, v[2] + 1.0, v[3] + 1.0, OUT); g.rect(v[0].toDouble(), v[1].toDouble(), v[2].toDouble(), v[3].toDouble(), rgb(p.color)) }
            2 -> { val a = V(v[0].toDouble(), v[1].toDouble()); val b = V(v[2].toDouble(), v[3].toDouble()); g.line(a, b, v[4] + 2.0, OUT); g.line(a, b, v[4].toDouble(), rgb(p.color)) }
            3 -> {
                g.rect(v[0] - .5, 0.0, v[0] + .5, v[1].toDouble(), METAL)
                val c = V(v[0].toDouble(), v[1].toDouble()); g.disc(c, v[2] + 1.0, OUT); g.disc(c, v[2].toDouble(), PLATE_HI)
            }
        }
    }
    val hip = jt[HIP]; val sh = jt[SHOULDER]; val neck = jt[NECK]; val head = jt[HEAD]
    val td = unit(sh.x - hip.x, sh.y - hip.y)
    val fx = -td.y; val fy = td.x   // the chest's side: dir(torso - 90)
    val tl = hypot(sh.x - hip.x, sh.y - hip.y)
    if (side) {
        // far limbs
        limb(hip, jt[KNEE2], wThigh, colr("thigh", true)); limb(jt[KNEE2], jt[ANKLE2], wShin, colr("shin", true))
        foot(jt[ANKLE2], jt[TOE2], jt[KNEE2], far = true)
        limb(sh, jt[ELBOW2], wUpper, colr("upper", true)); limb(jt[ELBOW2], jt[HAND2], wFore, colr("fore", true)); glove(jt[HAND2], far = true)
        // life-support backpack (hidden when lying on the back)
        val bx = -fx; val by = -fy
        if (by <= .55) {
            val pw = .1 * sc; val off = wTorso / 2 + pw / 2 - 1.5
            val pa = V(hip.x + td.x * tl * .3 + bx * off, hip.y + td.y * tl * .3 + by * off)
            val pb = V(hip.x + td.x * tl * .95 + bx * off, hip.y + td.y * tl * .95 + by * off)
            g.line(pa, pb, pw + 2, OUT); g.line(pa, pb, pw, PACK_SH)
            g.line(V(pa.x - bx * .8 + LX * .5, pa.y - by * .8 + LY * .5), pb, pw - 2.4, PACK)
            cuff(pa, pb, .55, pw - 3, BLUE_SH)
        }
        // near leg
        limb(hip, jt[KNEE], wThigh, colr("thigh")); limb(jt[KNEE], jt[ANKLE], wShin, colr("shin"))
        g.disc(jt[KNEE], wShin / 2 - .2, BLUE)
        cuff(jt[KNEE], jt[ANKLE], .86, wShin + .2, BLUE_SH)
        foot(jt[ANKLE], jt[TOE], jt[KNEE])
        // torso: belt, chest control panel, neck ring
        limb(hip, sh, wTorso, colr("torso"))
        cuff(hip, sh, .13, wTorso + .5, BLUE_SH)
        val cp = V(hip.x + td.x * tl * .68 + fx * (wTorso / 2 - 2.6), hip.y + td.y * tl * .68 + fy * (wTorso / 2 - 2.6))
        g.line(V(cp.x - td.x * 2.2, cp.y - td.y * 2.2), V(cp.x + td.x * 2.2, cp.y + td.y * 2.2), 4.2, PANEL)
        for (q in 0..2) g.px(cp.x + td.x * (q - 1) * 1.6, cp.y + td.y * (q - 1) * 1.6, LIGHTS[q])
        g.disc(neck, wTorso * .32 + 1, OUT); g.disc(neck, wTorso * .32, BLUE_SH)
        helmet(head, fx, fy, td.x, td.y)
        // near arm
        val uc = colr("upper")
        limb(sh, jt[ELBOW], wUpper, uc); g.disc(sh, wUpper / 2 + 1.2, OUT); g.disc(sh, wUpper / 2 + .3, uc.first)
        g.disc(V(sh.x + LX * .3, sh.y + LY * .3), wUpper / 2 * .55, BLUE) // mission patch
        limb(jt[ELBOW], jt[HAND], wFore, colr("fore")); g.disc(jt[ELBOW], wFore / 2 - .3, BLUE)
        cuff(jt[ELBOW], jt[HAND], .84, wFore + .3, BLUE_SH)
        glove(jt[HAND])
    } else {
        val hR = jt[HIP_R]; val hL = jt[HIP_L]; val sR = jt[SHOULDER_R]; val sL = jt[SHOULDER_L]
        g.line(V(sR.x + 1, sR.y + 2), V(sL.x - 1, sL.y + 2), wTorso * .9 + 6, OUT)
        g.line(V(sR.x + 1, sR.y + 2), V(sL.x - 1, sL.y + 2), wTorso * .9 + 4, PACK_SH)
        for ((kn, an, to, hh) in listOf(listOf(KNEE, ANKLE, TOE, HIP_R), listOf(KNEE2, ANKLE2, TOE2, HIP_L))) {
            limb(jt[hh], jt[kn], wThigh, colr("thigh")); limb(jt[kn], jt[an], wShin, colr("shin"))
            g.disc(jt[kn], wShin / 2 - .2, BLUE)
            val a = jt[an]; val b = jt[to]
            g.line(a, b, wFoot + 4, OUT); g.line(a, b, wFoot + 2, BOOT_SH); g.line(V(a.x, a.y - .6), V(b.x, b.y - .6), wFoot, BOOT)
        }
        val mh = V((hR.x + hL.x) / 2, (hR.y + hL.y) / 2); val wv = wTorso * 1.25
        limb(V(mh.x + td.x * 2, mh.y + td.y * 2), V(sh.x - td.x * 3, sh.y - td.y * 3), wv, colr("torso"))
        limb(sR, sL, wUpper + 3, colr("torso"))
        cuff(mh, sh, .1, wv, BLUE_SH)
        val cp = V(mh.x + td.x * tl * .62, mh.y + td.y * tl * .62)
        g.rect(cp.x - 3.5, cp.y - 2.5, cp.x + 3.5, cp.y + 2.5, OUT); g.rect(cp.x - 2.5, cp.y - 1.5, cp.x + 2.5, cp.y + 1.5, PANEL)
        for (q in 0..2) g.px(cp.x - 1.5 + q * 1.5, cp.y - .5, LIGHTS[q])
        g.disc(neck, wTorso * .38 + 1, OUT); g.disc(neck, wTorso * .38, BLUE_SH)
        helmet(head, 0.0, .35, td.x, td.y)
        for ((ss, el, ha) in listOf(Triple(sR, ELBOW, HAND), Triple(sL, ELBOW2, HAND2))) {
            limb(ss, jt[el], wUpper, colr("upper")); limb(jt[el], jt[ha], wFore, colr("fore"))
            g.disc(jt[el], wFore / 2 - .3, BLUE); cuff(jt[el], jt[ha], .84, wFore + .3, BLUE_SH)
            glove(jt[ha])
        }
    }
    // ---------------- props in front: pads, cables, equipment
    for (p in m.props) {
        val v = p.v
        when (p.kind) {
            5 -> {
                val a = jt[p.j[0]]; val b = jt[p.j[1]]; val ang = atan2(b.x - a.x, b.y - a.y) + PI / 2
                val off = v[1] * (v[2] + wShin / 2)
                val c = V(a.x + (b.x - a.x) * v[0] + sin(ang) * off, a.y + (b.y - a.y) * v[0] + cos(ang) * off)
                g.disc(c, v[2] + 1.0, OUT); g.disc(c, v[2].toDouble(), rgb(p.color)); g.disc(c, v[2] * .35, OUT)
            }
            6 -> {
                val a = jt[p.j[0]]; val b = jt[p.j[1]]; val d = unit(b.x - a.x, b.y - a.y)
                val ang = atan2(d.x, d.y) - PI / 2
                val mm = V((a.x + b.x) / 2 + sin(ang) * v[0], (a.y + b.y) / 2 + cos(ang) * v[0])
                val e1 = V(mm.x - d.x * v[1] / 2, mm.y - d.y * v[1] / 2); val e2 = V(mm.x + d.x * v[1] / 2, mm.y + d.y * v[1] / 2)
                g.line(e1, e2, v[2] + 2.0, OUT); g.line(e1, e2, v[2].toDouble(), rgb(p.color))
            }
            7 -> {
                val h = jt[p.j[0]]; val c = V(h.x, h.y + v[0])
                g.disc(c, v[1] + 1.0, OUT); g.disc(c, v[1].toDouble(), METAL); g.disc(c, v[1] * .4, PLATE_HI)
            }
        }
    }
    val pulleys = m.props.filter { it.kind == 4 }
    for (p in pulleys) {
        val c = V(p.v[0].toDouble(), p.v[1].toDouble())
        for (q in p.j) g.line(c, jt[q], 1.3, CABLE)
        g.disc(c, .035 * sc + 1, OUT); g.disc(c, .035 * sc, METAL); g.disc(c, 1.2, PLATE_HI)
    }
    val hands = if (side) listOf(jt[HAND]) else listOf(jt[HAND], jt[HAND2])
    when (equip) {
        Equip.BARBELL -> if (side) {
            val h = hands[0]; val r = .11 * sc
            g.disc(h, r + 1, OUT); g.disc(h, r, PLATE); g.disc(h, r * .72, METAL); g.disc(h, r * .62, PLATE); g.disc(h, r * .2, PLATE_HI)
            glove(h)
        } else {
            val a = jt[HAND]; val b = jt[HAND2]; val d = unit(a.x - b.x, a.y - b.y)
            val e1 = V(a.x + d.x * .2 * sc, a.y + d.y * .2 * sc); val e2 = V(b.x - d.x * .2 * sc, b.y - d.y * .2 * sc)
            g.line(e1, e2, 3.0, OUT); g.line(e1, e2, 1.5, PLATE_HI)
            for (e in listOf(e1, e2)) {
                g.line(V(e.x, e.y - .09 * sc), V(e.x, e.y + .09 * sc), 5.0, OUT)
                g.line(V(e.x, e.y - .09 * sc + 1), V(e.x, e.y + .09 * sc - 1), 3.0, PLATE)
            }
            hands.forEach { glove(it) }
        }
        Equip.DUMBBELL -> {
            val gr = wFore / 2 + 1.4
            for (h in hands) {
                if (side) {
                    // head seen end-on, bigger than the glove, with the far head peeking out behind
                    val r = max(.075 * sc, gr + 3.5)
                    val bk = V(h.x + 2.5, h.y - 2)
                    g.disc(bk, r + 1, OUT); g.disc(bk, r, METAL)
                    g.disc(h, r + 1, OUT); g.disc(h, r, PLATE); g.disc(V(h.x - .6, h.y - .8), r - 1.6, PLATE_HI); g.disc(h, r - 2.6, PLATE)
                } else {
                    // held across the hand: handle with a head on each side of the glove
                    val o = max(.075 * sc, gr + 3.5); val hh = .05 * sc
                    g.line(V(h.x - o, h.y), V(h.x + o, h.y), 3.0, OUT); g.line(V(h.x - o, h.y), V(h.x + o, h.y), 1.5, PLATE_HI)
                    for (sx in listOf(-1, 1)) {
                        g.rect(h.x + sx * o - 2.5, h.y - hh - 1, h.x + sx * o + 2.5, h.y + hh + 1, OUT)
                        g.rect(h.x + sx * o - 1.5, h.y - hh, h.x + sx * o + 1.5, h.y + hh, PLATE)
                        g.rect(h.x + sx * o - 1.5, h.y - hh, h.x + sx * o - .5, h.y + hh, PLATE_HI)
                    }
                }
                glove(h)
            }
        }
        Equip.RINGS -> {
            // gymnastic rings: a strap straight up from each ring, the ring round the glove
            val r = .055 * sc
            for (h in hands) {
                val c = V(h.x, h.y - r * .55)
                g.line(V(c.x, 0.0), V(c.x, c.y - r), 2.6, OUT); g.line(V(c.x, 0.0), V(c.x, c.y - r), 1.4, CABLE)
                val pts = (0..16).map { k -> val a = 2 * PI * k / 16; V(c.x + r * sin(a), c.y + r * cos(a)) }
                for (k in 0 until 16) g.line(pts[k], pts[k + 1], 2.6, OUT)
                for (k in 0 until 16) g.line(pts[k], pts[k + 1], 1.3, PLATE_HI)
                glove(h)
            }
        }
        else -> {}
    }
    g.g
}

/** The looping demo for one exercise. */
@Composable
fun ExerciseAnimation(info: ExerciseInfo, modifier: Modifier = Modifier) {
    val motion = MOTIONS[info.motion] ?: MOTIONS.getValue("BW_SQUAT")
    val work = remember(info) { segmentWork(info) }
    val t by rememberInfiniteTransition(label = "demo").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(motion.millis, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
    // redraw at ~25 fps: smooth enough for pixel art, cheap to rasterise
    val steps = max(1, motion.millis / 40)
    val step by remember(motion) { derivedStateOf { (t * steps).toInt().coerceIn(0, steps - 1) } }
    val grid = remember(motion, work, step) { render(motion, step.toDouble() / steps, work, info.equip) }
    Canvas(modifier.aspectRatio(1f)) {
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
