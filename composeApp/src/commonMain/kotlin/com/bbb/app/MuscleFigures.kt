package com.bbb.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/*
 * Astronauts, front and back (44 x 120). Upper-case letters are muscles, coloured by this week's sets;
 * lower-case letters are detail lines inside a muscle (pec split, six-pack, quad sweep) drawn a shade darker.
 *   C chest  S shoulders  U upper back/traps  L lats  W lower back  B biceps  T triceps  F forearms
 *   A abs  G glutes  Q quads  I inner thighs (adductors)  H hamstrings  V calves
 *   k suit/helmet  r rings, belt and cuffs  e visor  y visor glint  d gold visor rim  m gloves  o boots  z soles
 * Drawn by tools/draw_astronaut.py; outlines and light/shadow edges are added when drawn.
 */
private val FRONT = listOf(
    "............................................",
    "....................kkkkk...................",
    ".................kkkkkkkkkk.................",
    "................kkkkkkkkkkkk................",
    "...............kkkkkkkkkkkkkkk..............",
    "..............kkkkkkddddkkkkkk..............",
    ".............kkkkkdeeeeeeddkkkk.............",
    ".............kkkdeeeeeeeeeedkkkk............",
    "............kkkdeeyyyeeeeeeedkkk............",
    "............kkkdeyyyyyyyeeeeekkk............",
    "............kkdeeyyyyeeeeeeeedkk............",
    "............kkdeeeeyeeeeeeeeedkkk...........",
    "............kkdeeeeeeeeeeeeeedkkk...........",
    "............kkdeeeeeeeeeeeeeedkkk...........",
    "............kkdeeeeeeeeeeeeeedkk............",
    "............kkkdeeeeeeeeeeeeekkk............",
    "............kkkdeeeeeeeeeeeedkkk............",
    ".............kkkdeeeeeeeeeedkkk.............",
    ".............kkkkkdeeeeeeddkkkk.............",
    "..............kkkkkkddddkkkkkk..............",
    "...............kkkkkkkkkkkkkk...............",
    "................rrrrrrrrrrrrr...............",
    "............ooorrrrrrrrrrrrrroooo...........",
    "...........ooooorrrrrrrrrrrrroooo...........",
    "...........ooooorrrrrrrrrrrrroooo...........",
    "...........oooooo..........oooooo...........",
    ".......SSSSSkkkkkkkkkkkkkkkkkkkkoSSSS.......",
    "......SSSSSSSCCCCCCCkkkkCCCCCCCkSSSSSS......",
    ".....SSSSSSSSCCCCCCCCCcCCCCCCCCSSSSSSSS.....",
    ".....SSSSSSSSCCCCCCCCCcCCCCCCCCSSSSSSSSS....",
    "....SSSSSSSSSCCCCCCCCCcCCCCCCCCSSSSSSSSS....",
    "....SSSSSSSSSCCCCCCCCCcCCCCCCCCCSSSSSSSS....",
    "....SSSSSSSSCCCCCCCCCCcCCCCCCCCCSSSSSSSS....",
    "....kSSSSSSSSCCCCCCCCCcCCCCCCCCCSSSSSSSk....",
    "....kSSSSSSSSCCCCCCCCCcCCCCCCCCSSSSSSSSkk...",
    "....kkSSSSSSkCcCCCCCCCcCCCCCCcCkSSSSSSkkk...",
    "....kkkkSSkkkCccCCCCCCcCCCCCCcCkkkSSkkkkk...",
    "....kkkkkkkkkCCccCCCCCcCCCCCccCkkkkkkkkkk...",
    "...kBBBBBBBkkkCCcCCCCCcCCCCccCkkkkBBBBBBk...",
    "...kBBBBBBkkkkkCccCCCkcCCCccCkkkkkBBBBBBk...",
    "...kBBBBBBkkkkAkkCCkkkkkkCCkkkAkkkBBBBBBk...",
    "...kBBBBBBkkkkAAAkkkkkkkkkkkAAAkkkBBBBBBk...",
    "....BBBBBBkkkAAAAkAAAAaAAAAAAAAkkkBBBBBBB...",
    "....BBBBBBkkkAAAAkAAAAaAAAAAAAAkkkBBBBBBB...",
    "....BBBBBBkkkAAAAkAAAAaAAAAAAAAkkkBBBBBBB...",
    "....BBBBBBkkkAAAAkAAAAaAAAAAAAAkkkBBBBBBB...",
    "...kBBBBBBkkkAAAAAaaaaaaaaAAAAAkkkBBBBBBk...",
    "...kBBBBBBkkkAAAAAAAAAaAAAAAAAAkkkBBBBBBB...",
    "...kBBBBBBkkkAAAAAAAAAaAAAAAAAAkkkBBBBBBB...",
    "...kBBBBBBkokAAAAAAAAAaAAAAAAAAkkkBBBBBBB...",
    "...kBBBBBkk.kkAAAAaaaaaaaaAAAAAk..kBBBBBk...",
    "...rrrrrrrk.kkAAAAaaaaaaaaAAAAkk..rrrrrrr...",
    "...rrrrrrr..kkAAAAAAAAaAAAAAAAkk..krrrrrr...",
    "...FFFfFFF..kkAAAAAAAAaAAAAAAAkk..FFFFfFF...",
    "...FFFfFFF...kAAAAaaaaaaaaAAAAkk..kFFFfFF...",
    "...FFFfFFk...kAAAAaaaaaaaaAAAAk...kFFFfFF...",
    "...FFffFFk...kkkAAAAAAaAAAAAAkk...kFFFfFFk..",
    "...FFffFFk...kkkkkAAAAaAAAkkkkk...kFFFfFFk..",
    "...FFffFFk...rrrrrrrddddrrrrrrr...kFFFfFFF..",
    "...FFffFFk...rrrrrrrddddrrrrrrrr..kFFFfFFF..",
    "..kFFffFFk..krrrrrrrddddrrrrrrrk..kFFFfFFk..",
    "..kFFffFFk..kkkkkkkkkkkkkkkkkkkk...FFFfFFF..",
    "..kFFffFFk..kQQQQQQQQkkQQQQQQQQk...kFFfFFF..",
    "..kFFfFFF...kQQQQQQQIIIIIQQQQQQk...kFFfFFF..",
    "..FFFfFFk...kQQQQQQQIIIIIQQQQQQk...kFFfFFF..",
    "..kFFfFFk...kQQQQQQQIIIIIQQQQQQk...kFFfFFF..",
    "..rrrkkkk...kQqqQQQIIIkIIIQQQqQQ...kkkkrrrr.",
    ".rrrrrrrr...kQQqQQQIIIkIIIQQQqQQ...rrrrrrrr.",
    "...mmmmrr...kQQqQQQIIIkIIIQQqqQQ...rrmmmm...",
    "..mmmmmm....kQQqQQQIIIkIIIQQqqQQ....mmmmmm..",
    ".mmmmmmm....kQQqQQQIIIkIIIQQqqQQ....mmmmmmm.",
    ".mmmmmmmm...kQQqQQQIIIkIIIQQqQQQ....mmmmmmm.",
    ".mmmmmmmm...kQQqQQQQII.IIQQQqQQQ....mmmmmmm.",
    ".mmmmmmm....QQQqQQQQII.IIQQQqQQQ....mmmmmmm.",
    "..mmmmmm....QQQqqQQQII.IIQQQqQQQk...mmmmmm..",
    "...mmmm.....QQQqqQQQII.IIQQQqQQQk....mmmmm..",
    "............QQQQqQQQII.IIQQQqQQQk...........",
    "............kQQQqQQQIk.IQQQqqQQQ............",
    "............kQQQqQQQIk.IQQQqqQQk............",
    "............kQQQqQQQIk.IQQQqqQQk............",
    "............kQQQqQQQQ..QQQQqQQQk............",
    "............kQQQqqQQQ..QQQqqQQQk............",
    "............kQQQQqQQQ..QQQqQQQQk............",
    "............kQQQQqqQQ..kQQqQQQQk............",
    "............kkQQQQqQQ..kQqqQQQQk............",
    "............kkQQQQqqk..kQqQQQQQk............",
    "............kkQQQQQqk..kqqQQQQkk............",
    ".............kQQQQQqk..kqQQQQQkk............",
    ".............kkQQQQkk..kkQQQQkkk............",
    ".............kkkrrkkk...kkrrkkk.............",
    ".............kkrrrrrk...rrrrrkk.............",
    ".............krrrrrr....rrrrrrk.............",
    ".............krrrrrrk...rrrrrrk.............",
    ".............kkrrrrkk...krrrrkk.............",
    ".............kkkkkkkk...kkkkkkk.............",
    ".............VVVkkkVV..VVkkkVVV.............",
    ".............VVVkkkVV..VVkkkVVV.............",
    ".............VVVkkkVV..VVkkkVVV.............",
    ".............VVVkkkVV..VVkkkVVV.............",
    "..............VVkkkVV..VVkkkVVV.............",
    "..............VVkkkVV..VVkkkVVV.............",
    "..............VVkkkVV..VVkkkVVV.............",
    "..............VVkkkVV...VkkkVVV.............",
    "..............VVkkkVV..VVkkkVV..............",
    "..............VVkkkkk..kkkkkVV..............",
    "..............kkkkkkk..kkkkkkk..............",
    "..............rrrrrrr..rrrrrrrr.............",
    ".............rrrrrrrrr.rrrrrrrr.............",
    ".............oooooooooooooooooo.............",
    ".............oooooooooooooooooo.............",
    ".............ooooooooooooooooooo............",
    "............oooooooooooooooooooo............",
    "............oooooooooooooooooooo............",
    "............oooooooooooooooooooo............",
    "............oooooooooooooooooooo............",
    "............ooooooooooooooooooooo...........",
    "............ooooooooooooooooooooo...........",
    "...........zzzzzzzzzzzzzzzzzzzzzz...........",
    "...........zzzzzzzzzzzzzzzzzzzzzz...........",
    "............................................",
)

private val BACK = listOf(
    "............................................",
    "....................kkkkk...................",
    ".................kkkkkkkkkk.................",
    "................kkkkkkkkkkkk................",
    "...............kkkkkkkkkkkkkkk..............",
    "..............kkkkkkkkkkkkkkkk..............",
    ".............kkkkkkkkkkkkkkkkkk.............",
    ".............kkkkkkkkkkkkkkkkkkk............",
    "............kkkkkkkkkkkkkkkkkkkk............",
    "............kkkkkkkkkkkkkkkkkkkk............",
    "............kkkkkkkkkkkkkkkkkkkk............",
    "............kkkkkkkkkkkkkkkkkkkkk...........",
    "............kkkkkkkkkkkkkkkkkkkkk...........",
    "............kkkkkkkkkkkkkkkkkkkkk...........",
    "............kkkkkkkooooookkkkkkk............",
    "............kkkkkkkooooookkkkkkk............",
    "............kkkkkkkkkkkkkkkkkkkk............",
    ".............kkkkkkkkkkkkkkkkkk.............",
    ".............kkkkkkkkkkkkkkkkkk.............",
    "..............kkkkkkkkkkkkkkkk..............",
    "...............kkkkkkkkkkkkkk...............",
    "................rrrrrrrrrrrrr...............",
    "................rrrrrrrrrrrrr...............",
    "................rrrrrrrrrrrrr...............",
    "................rrrrrUUrrrrrr...............",
    "...................UUUuUUU..................",
    ".......SSSSSkkk.UUUUUUuUUUUU.kkk.SSSS.......",
    "......SSSSSSSkUUUUUUUUuUUUUUUUkkSSSSSS......",
    ".....SSSSSSSSUUUUUUUUUuUUUUUUUUSSSSSSSS.....",
    ".....SSSSSSSSSUUUUUUUUuUUUUUUUUSSSSSSSSS....",
    "....SSSSSSSSSSUUUUUUUUuUUUUUUUSSSSSSSSSS....",
    "....SSSSSSSSSSkUUUUUUUuUUUUUUkSSSSSSSSSS....",
    "....SSSSSSSSSLkkUUUUUUuUUUUUkkSSSSSSSSSS....",
    "....kSSSSSSSSLLkkUUUUUuUUUUUkLLSSSSSSSSk....",
    "....kSSSSSSSSLLLkUUUUUuUUUUkLLLSSSSSSSSkk...",
    "....kkSSSSSSkLLLLkUUUUuUUUULLLLkSSSSSSkkk...",
    "....kkkkSSkkkLLLLkUUUUuUUUkLLLLkkkSSkkkkk...",
    "....kkkkkkkkkLLLLLUUUUuUUULLLLLkkkkkkkkkk...",
    "...kTTTTTTTkkLLLLLkUUUuUUkLLLLLkkkTTTTTTk...",
    "...kTTTTTTkkkLLLLLkUUUuUUkLLLLLkkkTTTtTTk...",
    "...kTTttTTkkkLLLLLLkUUuUULLLLLLkkkTTTtTTk...",
    "...kTTttTTkkkLLLLLLkUUuUkLLLLLLkkkTTTtTTk...",
    "....TTttTTkkkLLLLLLLUUuUkLLLLLLkkkTTTtTTT...",
    "....TTttTTkkkLLLLLLLkUukLLLLLLLkkkTTTtTTT...",
    "....TTttTTkkkLLLLLLLkUukLLLLLLLkkkTTTtTTT...",
    "....TTttTTkkkkLLLLLLLklLLLLLLLLkkkTTTtTTT...",
    "...kTTttTTkkkkLLLLLLLklLLLLLLLkkkkTTTtTTk...",
    "...kTTttTTkkkkLLLLLLLklLLLLLLLkkkkTTTtTTT...",
    "...kTTttTTkkkkLLLLLLWWwWWLLLLLkkkkTTTtTTT...",
    "...kTTTTTTk.kkLLLLWWWWwWWWLLLLkkkkTTTtTTT...",
    "...kTTTTTkk.kkkLLLWWWWwWWWLLLkkk..kTTTTTk...",
    "...rrrrrrrk.kkkkkLWWWWwWWWLkkkkk..rrrrrrr...",
    "...rrrrrrr..kkkkkkWWWWwWWWkkkkkk..krrrrrr...",
    "...FFFFFFF..kkkkkkWWWWwWWWkkkkkk..FFFFFFF...",
    "...FFFFFFF...kkkkkWWWWwWWWWkkkkk..kFFFFFF...",
    "...FFFFFFk...kkkkkWWWWwWWWWkkkk...kFFFFFF...",
    "...FFFFFFk...kkkkWWWWWwWWWWkkkk...kFFFFFFk..",
    "...FFFFFFk...kkkkWWWWWwWWWWkkkk...kFFFFFFk..",
    "...FFFFFFk...rrrrrrrrrrrrrrrrrr...kFFFFFFF..",
    "...FFFFFFk...rrrrrrrrrrrrrrrrrrr..kFFFFFFF..",
    "..kFFFFFFk..krrrrrrrrrrrrrrrrrrk..kFFFFFFk..",
    "..kFFFFFFk..kkkkkkkkkkkkkkkkkkkk...FFFFFFF..",
    "..kFFFFFFk..kkkGGGGGkkkkGGGGGkkk...kFFFFFF..",
    "..kFFFFFF...kkGGGGGGGkkGGGGGGGkk...kFFFFFF..",
    "..FFFFFFk...kGGGGGGGGGGGGGGGGGGk...kFFFFFF..",
    "..kFFFFFk...kGGGGGGGGGGGGGGGGGGk...kFFFFFF..",
    "..rrrkkkk...kGGGGGGGGGGGGGGGGGGk...kkkkrrrr.",
    ".rrrrrrrr...kGGGGGGGGGGGGGGGGGGk...rrrrrrrr.",
    "...mmmmrr...kGGGGGGGGGGGGGGGGGGk...rrmmmm...",
    "..mmmmmm....kkGGGGGGGkkGGGGGGGkk....mmmmmm..",
    ".mmmmmmm....kkkGGGGGkkkkGGGGGkkk....mmmmmmm.",
    ".mmmmmmmm...kkkkkkkkkkkkkkkkkkkk....mmmmmmm.",
    ".mmmmmmmm...kHHHHHHHHHHHHHHHHHHk....mmmmmmm.",
    ".mmmmmmm....kHHHHHHHHHHHHHHHHHHH....mmmmmmm.",
    "..mmmmmm....kHHHHHHHHH.HHHHHHHHHk...mmmmmm..",
    "...mmmm.....HHHHHHHHHH.HHHHHHHHHk....mmmmm..",
    "............HHHHHHHHHH.HHHHHHHHHk...........",
    "............HHHHHHHHHH.HHHHHHHHH............",
    "............HHHHhhHHHH.HHHHhHHHH............",
    "............HHHHhhHHH..HHHHhHHHH............",
    "............HHHHhhHHH..HHHHhHHHH............",
    "............HHHHHhHHH..HHHHhHHHH............",
    "............HHHHHhHHH..HHHHhHHHH............",
    "............kHHHHhHHH..HHHHhHHHk............",
    "............kHHHHhHHH..HHHHhHHHk............",
    "............kHHHHhHHH..HHHhhHHHk............",
    "............kkHHHhHHH..HHHhhHHHk............",
    ".............kHHHhHHH..HHHhhHHkk............",
    ".............kkkkkkkk..kkkkkkkkk............",
    ".............kkkkkkkk...kkkkkkk.............",
    ".............kkkkkkkk...kkkkkkk.............",
    ".............kkkkkkkk...kkkkkkk.............",
    ".............kkkkkkkk...kkkkkkk.............",
    ".............VVVVVVVV..VVVVVVVV.............",
    ".............VVVVvVVV..VVVvvVVV.............",
    ".............VVVVvVVV..VVVvvVVV.............",
    ".............VVVVvVVV..VVVvvVVV.............",
    ".............VVVVvVVV..VVVvvVVV.............",
    "..............VVVvVVV..VVVvvVVV.............",
    "..............VVVvVVV..VVVvvVVV.............",
    ".............kVVVvVVV..VVVvvVVk.............",
    "..............VVVvVVV..VVVvvVVk.............",
    "..............VVVvVVV..VVVvvVVk.............",
    "..............VVVvVVV..VVVvvVVk.............",
    "..............VVVVVVV..kVVVVVV..............",
    "..............kkkkkkk..kkkkkkk..............",
    "..............rrrrrrr..rrrrrrrr.............",
    ".............rrrrrrrrr.rrrrrrrr.............",
    ".............oooooooooooooooooo.............",
    ".............oooooooooooooooooo.............",
    ".............ooooooooooooooooooo............",
    "............oooooooooooooooooooo............",
    "............oooooooooooooooooooo............",
    "............oooooooooooooooooooo............",
    "............oooooooooooooooooooo............",
    "............ooooooooooooooooooooo...........",
    "............ooooooooooooooooooooo...........",
    "...........zzzzzzzzzzzzzzzzzzzzzz...........",
    "...........zzzzzzzzzzzzzzzzzzzzzz...........",
    "............................................",
)

private val MUSCLE_OF = mapOf(
    'C' to Muscle.CHEST, 'S' to Muscle.SHOULDERS, 'U' to Muscle.UPPER_BACK, 'L' to Muscle.LATS,
    'W' to Muscle.LOWER_BACK, 'B' to Muscle.BICEPS, 'T' to Muscle.TRICEPS, 'F' to Muscle.FOREARMS,
    'A' to Muscle.ABS, 'G' to Muscle.GLUTES, 'Q' to Muscle.QUADS, 'I' to Muscle.ADDUCTORS, 'H' to Muscle.HAMSTRINGS, 'V' to Muscle.CALVES,
)

private val FIXED = mapOf(
    'k' to Color(0xFFE6EAF6), 'r' to Color(0xFF5884E2), 'e' to Color(0xFF1C2860), 'y' to Color(0xFFC8E8FF),
    'd' to Color(0xFFECBA52), 'm' to Color(0xFFCED4E6), 'o' to Color(0xFF7C84A6), 'z' to Color(0xFF3A3E5C),
)
private val OUTLINE = Color(0xFF101226)
/** Parts that keep a flat colour (no light/shadow edges). */
private const val FLAT = "eyd"

/** Muscle for a grid letter: upper case = the muscle, lower case = a detail line inside it. */
private fun muscleAt(ch: Char?): Muscle? = ch?.let { MUSCLE_OF[it.uppercaseChar()] }

private fun Color.darker(f: Float = 0.72f) = Color(red * f, green * f, blue * f, alpha)

/**
 * Smooth "how worked is it" scale by weekly sets (fractional): dull grey when untouched, then
 * brighter and warmer as sets add up, glowing gold by 20+. Brighter always means more work,
 * so you can read it without a key. 10–20 sets a week is the usual target for growth.
 */
private val HEAT = listOf(
    0.0 to Color(0xFF3A3F5A),   // untouched: dull suit grey
    1.0 to Color(0xFF5E3F52),   // a set or two: faint ember
    5.0 to Color(0xFFB5413A),   // some work: red
    10.0 to Color(0xFFF0602E),  // on target: bright red-orange
    15.0 to Color(0xFFFF8F2E),  // lots: orange
    20.0 to Color(0xFFFFC94A),  // maxed out: glowing gold
)

fun heatColor(sets: Double): Color {
    if (sets <= HEAT.first().first) return HEAT.first().second
    if (sets >= HEAT.last().first) return HEAT.last().second
    val i = HEAT.indexOfLast { it.first <= sets }
    val (x0, c0) = HEAT[i]; val (x1, c1) = HEAT[i + 1]
    return lerp(c0, c1, ((sets - x0) / (x1 - x0)).toFloat())
}

private fun Color.lighter(f: Float = 1.12f) = Color((red * f).coerceAtMost(1f), (green * f).coerceAtMost(1f), (blue * f).coerceAtMost(1f), alpha)

/** Colour of every cell for these sets: outline round the figure, lit top-left edges, shaded bottom-right edges. */
private fun figureColors(grid: List<String>, sets: Map<Muscle, Double>): Array<Color?> {
    val rows = grid.size; val cols = grid[0].length
    fun at(x: Int, y: Int): Char = if (y in 0 until rows && x in 0 until cols) grid[y][x] else '.'
    fun part(c: Char): Char = c.uppercaseChar().takeIf { MUSCLE_OF.containsKey(it) } ?: c
    return Array(rows * cols) { i ->
        val x = i % cols; val y = i / cols
        val ch = at(x, y)
        if (ch == '.') {
            if (at(x + 1, y) != '.' || at(x - 1, y) != '.' || at(x, y + 1) != '.' || at(x, y - 1) != '.') OUTLINE else null
        } else {
            val m = muscleAt(ch)
            var c = if (m != null) heatColor(sets[m] ?: 0.0) else FIXED[ch] ?: return@Array null
            if (m != null && ch.isLowerCase()) c = c.darker(0.68f)
            else if (ch !in FLAT) {
                val p = part(ch)
                if (m != null && (part(at(x - 1, y)) != p || part(at(x, y - 1)) != p)) c = c.lighter()
                if (part(at(x + 1, y)) != p || part(at(x, y + 1)) != p) c = c.darker(0.78f)
            }
            c
        }
    }
}

@Composable
fun AstronautFigure(sets: Map<Muscle, Double>, back: Boolean, modifier: Modifier = Modifier) {
    val grid = if (back) BACK else FRONT
    val cols = grid[0].length
    val rows = grid.size
    val colors = remember(sets, back) { figureColors(grid, sets) }
    Canvas(modifier.aspectRatio(cols.toFloat() / rows)) {
        val p = size.width / cols
        for (y in 0 until rows) {
            var x = 0
            while (x < cols) {
                val c = colors[y * cols + x]
                if (c == null) { x++; continue }
                var e = x + 1
                while (e < cols && colors[y * cols + e] == c) e++
                drawRect(c, Offset(x * p, y * p), Size((e - x) * p + 0.5f, p + 0.5f))
                x = e
            }
        }
    }
}

/** Front + back of one person, with their name underneath. */
@Composable
private fun PersonFigures(name: String, color: Color, sets: Map<Muscle, Double>, modifier: Modifier, xp: Int? = null, showRank: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (showRank) RankTag(name.trim().ifBlank { "Brother" }, color, xp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AstronautFigure(sets, back = false, modifier = Modifier.weight(1f))
            AstronautFigure(sets, back = true, modifier = Modifier.weight(1f))
        }
        Text(name.uppercase(), style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
        val total = sets.values.sum()
        Text("${fmt(total)} sets", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
    }
}

/**
 * "This week" panel on the Bros tab: who's been working what. Counts start fresh every Monday.
 * [him] is null until a brother is connected.
 */
@Composable
fun WeeklyMuscles(mine: Map<Muscle, Double>, him: Pair<String, Map<Muscle, Double>>?, xps: Pair<Int?, Int?>? = null) {
    var showNumbers by remember { mutableStateOf(false) }
    val start = MuscleMap.weekStart(today())
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("THIS WEEK'S WORK", style = MaterialTheme.typography.titleMedium, color = Lofi.Cream, modifier = Modifier.weight(1f))
                Text("since Mon ${start.short()}", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PersonFigures("You", Lofi.Peach, mine, Modifier.weight(1f), xps?.first, xps != null)
                if (him != null) PersonFigures(him.first.trim().ifBlank { "Brother" }, Lofi.Lavender, him.second, Modifier.weight(1f), xps?.second, xps != null)
            }
            // one smooth bar: dull = rested, bright = worked hard
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                    val steps = 40
                    val w = size.width / steps
                    for (i in 0 until steps) drawRect(heatColor(i * 20.0 / (steps - 1)), Offset(i * w, 0f), Size(w + 0.5f, size.height))
                }
                Row {
                    Text("rested", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, modifier = Modifier.weight(1f))
                    Text("10 sets", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    Text("20+ sets", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                }
            }
            Text("Brighter = worked more this week. Helper muscles count half a set (bench press = 1 chest, ½ shoulders, ½ triceps). " +
                "10–20 sets a week is the usual target. Resets every Monday.",
                style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
            TextButton(onClick = { showNumbers = !showNumbers }, modifier = Modifier.padding(0.dp)) {
                Text(if (showNumbers) "HIDE NUMBERS" else "SHOW SETS PER MUSCLE", style = MaterialTheme.typography.labelLarge, color = Lofi.Peach)
            }
            if (showNumbers) {
                Row {
                    Text("", modifier = Modifier.weight(1f))
                    Text("YOU", style = MaterialTheme.typography.labelMedium, color = Lofi.Peach, modifier = Modifier.width(52.dp), textAlign = TextAlign.End)
                    if (him != null) Text(him.first.trim().uppercase().take(6), style = MaterialTheme.typography.labelMedium,
                        color = Lofi.Lavender, modifier = Modifier.width(60.dp), textAlign = TextAlign.End)
                }
                Muscle.entries.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Canvas(Modifier.size(9.dp)) { drawRect(heatColor(mine[m] ?: 0.0)) }
                        Text(" " + m.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(fmt(mine[m] ?: 0.0), style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(52.dp), textAlign = TextAlign.End)
                        if (him != null) Text(fmt(him.second[m] ?: 0.0), style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.width(60.dp), textAlign = TextAlign.End)
                    }
                }
            }
        }
    }
}
