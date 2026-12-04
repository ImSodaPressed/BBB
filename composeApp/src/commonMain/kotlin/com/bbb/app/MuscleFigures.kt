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
 * Astronauts, front and back. Upper-case letters are muscles, coloured by this week's sets; lower-case
 * letters are detail lines inside a muscle (pec split, six-pack, quad teardrop) drawn a shade darker.
 *   C chest  S shoulders  U upper back/traps  L lats  W lower back  B biceps  T triceps  F forearms
 *   A abs  G glutes  Q quads  H hamstrings  V calves
 *   k suit/helmet  r helmet ring and cuffs  e visor  y visor glint/badge  n collar and hips  o moon boots
 * Drawn from tools/draw_figures.py.
 */
private val FRONT = listOf(
    "..............kkkkk..............",
    ".............kkkkkkk.............",
    "............kkkkkkkkk............",
    "...........kkkkeeekkkk...........",
    "..........kkkeyeeeeekkk..........",
    "..........kkeyyeeeeeekk..........",
    "..........kkeeeeeeeeekk..........",
    "..........kkeeeeeeeeekk..........",
    "..........kkeeeeeeeeekk..........",
    "...........kkeeeeeeekk...........",
    "............kkkeeekkk............",
    "...........rrrUrrrUrrr...........",
    ".............UUnnnUU.............",
    "......SSSS..UUUnnnUUU..SSSS......",
    ".....SSSSSCCCCCCcCCCCCCSSSSS.....",
    ".....SSSSSCCCCCCcCCCCCCSSSSS.....",
    "....SSSSSCCCCCCCcCCCCCCCSSSSS....",
    "....SSSSSCCCCCCCcCCCCCCCSSSSS....",
    "....SSSSSCCCCCCCcCCCCCCCSSSSS....",
    "....SSSSSSCCCCCCcCCCCCCSSSSSS....",
    ".....SSSSScCCCCCcCCCCCcSSSSS.....",
    ".....SBBSSAccCCCcCCCccASSBBS.....",
    ".....BBBBSAAAcccccccAAASBBBB.....",
    "....BBbBBBAAaAAAaAAAaAABBBbBB....",
    "....BBbBBBAAaAAAaAAAaAABBBbBB....",
    "....BBbBBBAAaAAAaAAAaAABBBbBB....",
    "....BBBbBBAAaaaaaaaaaAABBbBBB....",
    "....BBBbBBAAaAAAaAAAaAABBbBBB....",
    "....BBBbBBAAaAAAaAAAaAABBbBBB....",
    ".....BBBB.AAaaaaaaaaaAA.BBBB.....",
    "....FFFFFF.AaAAAaAAAaA.FFFFFF....",
    "....FFfFFF.AaAAAaAAAaA.FFFfFF....",
    "....FFfFFF.AaaaaaaaaaA.FFFfFF....",
    "...FFFfFFF.AaAAAaAAAaA.FFFfFFF...",
    "...FFfFFF.n.AAAAaAAAA.n.FFFfFF...",
    "...FFfFFF.rrrnnnnnnnrrr.FFFfFF...",
    "....FfFFF.nnnrrryrrrnnn.FFFfF....",
    "....FFFFF.nnnnnnnnnnnnn.FFFFF....",
    "...rrrrrr.nnnnnnnnnnnnn.rrrrrr...",
    "....kkkk..nnnnnnnnnnnnn..kkkk....",
    "...kkkkkk.nnnnnnnnnnnnn.kkkkkk...",
    "...kkkkkk.QQQQQQnQQQQQQ.kkkkkk...",
    "....kkkk..QQQQQQ.QQQQQQ..kkkk....",
    ".....kk...QqQQQQ.QQQQqQ...kk.....",
    "..........QqQQQQ.QQQQqQ..........",
    "..........QQqQQQ.QQQqQQ..........",
    "..........QQqQQQ.QQQqQQ..........",
    "..........QQQqQQ.QQqQQQ..........",
    "..........QQQqQQ.QQqQQQ..........",
    "...........QQqQQ.QQqQQ...........",
    "...........QQQqQ.QqQQQ...........",
    "...........QQQqQ.QqQQQ...........",
    "............kkkQ.Qkkk............",
    "...........kkkkk.kkkkk...........",
    "...........kkkkk.kkkkk...........",
    "...........kkkkk.kkkkk...........",
    "..........VVVVVV.VVVVVV..........",
    "..........VVVvVV.VVvVVV..........",
    "...........VVvVV.VVvVV...........",
    "...........VVvVV.VVvVV...........",
    "...........VVvVV.VVvVV...........",
    "...........VVvVV.VVvVV...........",
    "..........oooooo.oooooo..........",
    "..........oooooo.oooooo..........",
    ".........ooooooo.ooooooo.........",
    ".........ooooooo.ooooooo.........",
)

private val BACK = listOf(
    "..............kkkkk..............",
    ".............kkkkkkk.............",
    "............kkkkkkkkk............",
    "...........kkknnnnnkkk...........",
    "..........kkkknnnnnkkkk..........",
    "..........kkkknnnnnkkkk..........",
    "..........kkkkkkkkkkkkk..........",
    "..........kkkkkkkkkkkkk..........",
    "..........kkkkkknkkkkkk..........",
    "...........kkkkkkkkkkk...........",
    "............kkkkUkkkk............",
    "...........rrrrUuUrrrr...........",
    ".............UUUuUUU.............",
    "......SSSS..UUUUuUUUU..SSSS......",
    ".....SSSSSUUUUUUuUUUUUUSSSSS.....",
    ".....SSSSUUUUUUUuUUUUUUUSSSS.....",
    "....SSSSSSUuUUUUuUUUUuUSSSSSS....",
    "....SSSSSSUUuUUUuUUUuUUSSSSSS....",
    "....SSSSSSLUUuUUuUUuUULSSSSSS....",
    "....SSSSSLLLUUuUuUuUULLLSSSSS....",
    ".....SSSSLLLUUUUuUUUULLLSSSS.....",
    ".....STTSLLLLUUUuUUULLLLSTTS.....",
    ".....TTTTLLLLLUUuUULLLLLTTTT.....",
    "....TTtTTTLLLLUUuUULLLLTTTtTT....",
    "....TTtTTTLLLLLUuULLLLLTTTtTT....",
    "....TTtTTTLLLLLUuULLLLLTTTtTT....",
    "....TTtTTTLLLLLLuLLLLLLTTTtTT....",
    "....TTtTTTLLLLLLWLLLLLLTTTtTT....",
    "....TTtTTT.LLWWWwWWWLL.TTTtTT....",
    ".....TTTT..LLWWWwWWWLL..TTTT.....",
    "....FFFFFFALLWWWwWWWLLAFFFFFF....",
    "....FFfFFFAAWWWWwWWWWAAFFFfFF....",
    "....FFfFFFAAAWWWwWWWAAAFFFfFF....",
    "...FFFfFFFAAAWWWwWWWAAAFFFfFFF...",
    "...FFfFFF.AAGGGWwWGGGAA.FFFfFF...",
    "...FFfFFF.AGGGGGgGGGGGA.FFFfFF...",
    "....FfFFF..GGGGGgGGGGG..FFFfF....",
    "....FFFFF.GGGGGGgGGGGGG.FFFFF....",
    "...rrrrrr.GGGGGGgGGGGGG.rrrrrr...",
    "....kkkk..GGGGGGgGGGGGG..kkkk....",
    "...kkkkkk.GGGGGGgGGGGGG.kkkkkk...",
    "...kkkkkk..GGGGGgGGGGG..kkkkkk...",
    "....kkkk...GGGGGgGGGGG...kkkk....",
    ".....kk...HHHHHH.HHHHHH...kk.....",
    "..........HHHhHH.HHhHHH..........",
    "..........HHHhHH.HHhHHH..........",
    "..........HHHhHH.HHhHHH..........",
    "..........HHHhHH.HHhHHH..........",
    "..........HHHhHH.HHhHHH..........",
    "...........HHhHH.HHhHH...........",
    "...........HHhHH.HHhHH...........",
    "...........HHhHH.HHhHH...........",
    "............HhHH.HHhH............",
    "...........kkkkk.kkkkk...........",
    "...........kVVkk.kkVVk...........",
    "...........VvVV...VVvV...........",
    "..........VVvVVV.VVVvVV..........",
    "..........VVvVVV.VVVvVV..........",
    "..........VVvVVV.VVVvVV..........",
    "..........VVvVVV.VVVvVV..........",
    "..........VVVVVV.VVVVVV..........",
    "..........oooooo.oooooo..........",
    "..........oooooo.oooooo..........",
    "..........oooooo.oooooo..........",
    ".........ooooooo.ooooooo.........",
    ".........ooooooo.ooooooo.........",
)

private val MUSCLE_OF = mapOf(
    'C' to Muscle.CHEST, 'S' to Muscle.SHOULDERS, 'U' to Muscle.UPPER_BACK, 'L' to Muscle.LATS,
    'W' to Muscle.LOWER_BACK, 'B' to Muscle.BICEPS, 'T' to Muscle.TRICEPS, 'F' to Muscle.FOREARMS,
    'A' to Muscle.ABS, 'G' to Muscle.GLUTES, 'Q' to Muscle.QUADS, 'H' to Muscle.HAMSTRINGS, 'V' to Muscle.CALVES,
)

private val FIXED = mapOf(
    'k' to Color(0xFFE8ECF5), 'r' to Color(0xFF8A93B8), 'e' to Color(0xFF1B2A5E), 'y' to Color(0xFFBFE6FF),
    'n' to Color(0xFF8E96B0), 'o' to Color(0xFFC9CEDD),
)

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

@Composable
fun AstronautFigure(sets: Map<Muscle, Double>, back: Boolean, modifier: Modifier = Modifier) {
    val grid = if (back) BACK else FRONT
    val cols = grid[0].length
    val rows = grid.size
    Canvas(modifier.aspectRatio(cols.toFloat() / rows)) {
        val p = size.width / cols
        grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                val m = muscleAt(ch)
                val c = when {
                    m == null -> FIXED[ch]
                    ch.isLowerCase() -> heatColor(sets[m] ?: 0.0).darker()
                    else -> heatColor(sets[m] ?: 0.0)
                }
                if (c != null) drawRect(c, Offset(x * p, y * p), Size(p + 0.5f, p + 0.5f))
            }
        }
        // thin seams between different muscles so same-coloured neighbours stay readable
        val seam = Color(0x990D1024)
        val t = p * 0.25f
        grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                val m = muscleAt(ch) ?: return@forEachIndexed
                val right = muscleAt(row.getOrNull(x + 1))
                if (right != null && right != m) drawRect(seam, Offset((x + 1) * p - t / 2, y * p), Size(t, p))
                val below = muscleAt(grid.getOrNull(y + 1)?.getOrNull(x))
                if (below != null && below != m) drawRect(seam, Offset(x * p, (y + 1) * p - t / 2), Size(p, t))
            }
        }
    }
}

/** Front + back of one person, with their name underneath. */
@Composable
private fun PersonFigures(name: String, color: Color, sets: Map<Muscle, Double>, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                if (him != null) PersonFigures(him.first.trim().ifBlank { "Brother" }, Lofi.Lavender, him.second, Modifier.weight(1f))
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
