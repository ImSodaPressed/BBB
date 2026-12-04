package com.bbb.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/*
 * Pixel cowpokes, front and back. Letters are muscles (coloured by this week's sets); the rest is
 * hat, face, belt and boots.
 *   C chest  S shoulders  U upper back/traps  L lats  W lower back  B biceps  T triceps  F forearms
 *   A abs  G glutes  Q quads  H hamstrings  V calves
 *   h hat  b hat band  k skin  e eyes  m moustache  r hair  n leather (belt, boots)  y buckle
 */
private val FRONT = listOf(
    "......hhhhh......",
    ".....hhhhhhh.....",
    ".....hbbbbbh.....",
    "..hhhhhhhhhhhhh..",
    "......kkkkk......",
    "......kekek......",
    "......kmmmk......",
    ".......kkk.......",
    "....UUUkkkUUU....",
    "..SSSCCCCCCCSSS..",
    "..SSSCCCCCCCSSS..",
    "..BB.CCCCCCC.BB..",
    "..BB.AAAAAAA.BB..",
    "..BB.AAAAAAA.BB..",
    ".FF..AAAAAAA..FF.",
    ".FF..AAAAAAA..FF.",
    ".FF..AAAAAAA..FF.",
    ".kk.nnnnynnnn.kk.",
    ".....QQQ.QQQ.....",
    ".....QQQ.QQQ.....",
    ".....QQQ.QQQ.....",
    ".....QQQ.QQQ.....",
    ".....QQQ.QQQ.....",
    ".....VVV.VVV.....",
    ".....VVV.VVV.....",
    ".....VVV.VVV.....",
    "....nnnn.nnnn....",
)

private val BACK = listOf(
    "......hhhhh......",
    ".....hhhhhhh.....",
    ".....hbbbbbh.....",
    "..hhhhhhhhhhhhh..",
    "......rrrrr......",
    "......rrrrr......",
    "......krrrk......",
    ".......kkk.......",
    "....UUUUUUUUU....",
    "..UUULUUUUULUUU..",
    "..TTTLLUUULLTTT..",
    "..TT.LLLLLLL.TT..",
    "..TT.LLLLLLL.TT..",
    "..TT.LLWWWLL.TT..",
    ".FF..LWWWWWL..FF.",
    ".FF...WWWWW...FF.",
    ".FF...WWWWW...FF.",
    ".kk.nnnnnnnnn.kk.",
    ".....GGGGGGG.....",
    ".....GGG.GGG.....",
    ".....HHH.HHH.....",
    ".....HHH.HHH.....",
    ".....HHH.HHH.....",
    ".....VVV.VVV.....",
    ".....VVV.VVV.....",
    ".....VVV.VVV.....",
    "....nnnn.nnnn....",
)

private val MUSCLE_OF = mapOf(
    'C' to Muscle.CHEST, 'S' to Muscle.SHOULDERS, 'U' to Muscle.UPPER_BACK, 'L' to Muscle.LATS,
    'W' to Muscle.LOWER_BACK, 'B' to Muscle.BICEPS, 'T' to Muscle.TRICEPS, 'F' to Muscle.FOREARMS,
    'A' to Muscle.ABS, 'G' to Muscle.GLUTES, 'Q' to Muscle.QUADS, 'H' to Muscle.HAMSTRINGS, 'V' to Muscle.CALVES,
)

private val FIXED = mapOf(
    'h' to Color(0xFF8A5A2B), 'b' to Color(0xFF3A2016), 'k' to Color(0xFFD9A57A), 'e' to Color(0xFF2A1A10),
    'm' to Color(0xFF4A2A1A), 'r' to Color(0xFF4A2A1A), 'n' to Color(0xFF4A2A1A), 'y' to Color(0xFFF2C14E),
)

/** Heat levels by weekly sets (fractional). 10–20 a week is the usual target for growth. */
private val HEAT = listOf(
    0.0 to Color(0xFF5A4636),   // rested
    0.5 to Color(0xFFE9D08A),   // a little
    4.0 to Color(0xFFE8A13A),   // warming up
    10.0 to Color(0xFFDE5A2C),  // on target
    20.0 to Color(0xFFA8201C),  // a lot
)

fun heatColor(sets: Double): Color = HEAT.last { sets >= it.first }.second

@Composable
fun CowboyFigure(sets: Map<Muscle, Double>, back: Boolean, modifier: Modifier = Modifier) {
    val grid = if (back) BACK else FRONT
    val cols = grid[0].length
    val rows = grid.size
    Canvas(modifier.aspectRatio(cols.toFloat() / rows)) {
        val p = size.width / cols
        grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                val c = MUSCLE_OF[ch]?.let { heatColor(sets[it] ?: 0.0) } ?: FIXED[ch]
                if (c != null) drawRect(c, Offset(x * p, y * p), Size(p + 0.5f, p + 0.5f))
            }
        }
        // thin seams between different muscles so same-coloured neighbours stay readable
        val seam = Color(0x66000000)
        val t = p * 0.18f
        grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                if (ch !in MUSCLE_OF) return@forEachIndexed
                val right = row.getOrNull(x + 1)
                if (right != null && right != ch && right in MUSCLE_OF) drawRect(seam, Offset((x + 1) * p - t / 2, y * p), Size(t, p))
                val below = grid.getOrNull(y + 1)?.getOrNull(x)
                if (below != null && below != ch && below in MUSCLE_OF) drawRect(seam, Offset(x * p, (y + 1) * p - t / 2), Size(p, t))
            }
        }
    }
}

/** Front + back of one person, with their name underneath. */
@Composable
private fun PersonFigures(name: String, color: Color, sets: Map<Muscle, Double>, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CowboyFigure(sets, back = false, modifier = Modifier.weight(1f))
            CowboyFigure(sets, back = true, modifier = Modifier.weight(1f))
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
fun WeeklyMuscles(mine: Map<Muscle, Double>, him: Pair<String, Map<Muscle, Double>>?) {
    var showNumbers by remember { mutableStateOf(false) }
    val start = MuscleMap.weekStart(today())
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("THIS WEEK'S WORK", style = MaterialTheme.typography.titleMedium, color = Lofi.Cream, modifier = Modifier.weight(1f))
                Text("since Mon ${start.short()}", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PersonFigures("You", Lofi.Peach, mine, Modifier.weight(1f))
                if (him != null) PersonFigures(him.first.substringBefore(' ').ifBlank { "Him" }, Lofi.Lavender, him.second, Modifier.weight(1f))
            }
            // legend
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("0" to 0.0, "1–3" to 1.0, "4–9" to 4.0, "10–19" to 10.0, "20+" to 20.0).forEach { (label, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Canvas(Modifier.size(10.dp)) { drawRect(heatColor(v)) }
                        Text(label, style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                    }
                }
            }
            Text("Sets per muscle this week. Helper muscles count half (bench press = 1 chest, ½ shoulders, ½ triceps). " +
                "10–20 a week is the usual target. Resets every Monday.",
                style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
            TextButton(onClick = { showNumbers = !showNumbers }, modifier = Modifier.padding(0.dp)) {
                Text(if (showNumbers) "HIDE NUMBERS" else "SHOW SETS PER MUSCLE", style = MaterialTheme.typography.labelLarge, color = Lofi.Peach)
            }
            if (showNumbers) {
                Row {
                    Text("", modifier = Modifier.weight(1f))
                    Text("YOU", style = MaterialTheme.typography.labelMedium, color = Lofi.Peach, modifier = Modifier.width(52.dp), textAlign = TextAlign.End)
                    if (him != null) Text(him.first.substringBefore(' ').uppercase().take(6), style = MaterialTheme.typography.labelMedium,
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
