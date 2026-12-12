package com.bbb.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bbb.app.generated.Res
import com.bbb.app.generated.rank_0
import com.bbb.app.generated.rank_1
import com.bbb.app.generated.rank_10
import com.bbb.app.generated.rank_2
import com.bbb.app.generated.rank_3
import com.bbb.app.generated.rank_4
import com.bbb.app.generated.rank_5
import com.bbb.app.generated.rank_6
import com.bbb.app.generated.rank_7
import com.bbb.app.generated.rank_8
import com.bbb.app.generated.rank_9
import kotlinx.coroutines.delay
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.math.pow
import kotlin.math.roundToInt

/** How a day went: missions done out of the day's missions. XP is worked out from these. */
@Serializable
data class DayXp(val date: String, val done: Int, val total: Int)

/** Where you stand: [rank] (0 = Cadet … 10 = General), XP into this rank, and XP this rank needs to the next (0 at the top). */
data class LevelInfo(val xp: Int, val rank: Int, val into: Int, val need: Int) {
    val top: Boolean get() = rank >= Levels.RANKS.lastIndex
    val fraction: Float get() = if (need <= 0) 1f else into.toFloat() / need
}

/*
 * XP per day:
 *   10 per mission done
 *   +20 when every mission that day is done
 *   +2 per day of streak (days in a row with at least one mission), up to +20
 *   +50 on the 5th active day of a Mon–Sun week, and +50 more on the 7th
 * No sub-levels: XP goes straight towards the next rank. The total XP for each rank is the same as when
 * ranks came every 5 levels (310 XP for Specialist 1 … 31,885 XP for General).
 */
object Levels {
    val RANKS = listOf(
        "Cadet", "Specialist 1", "Specialist 2", "Specialist 3", "Sergeant", "Master Sergeant",
        "2nd Lieutenant", "Lieutenant", "Captain", "Colonel", "General",
    )
    val BADGES: List<DrawableResource> = listOf(
        Res.drawable.rank_0, Res.drawable.rank_1, Res.drawable.rank_2, Res.drawable.rank_3, Res.drawable.rank_4, Res.drawable.rank_5,
        Res.drawable.rank_6, Res.drawable.rank_7, Res.drawable.rank_8, Res.drawable.rank_9, Res.drawable.rank_10,
    )
    /** The old per-level step (ranks used to come every 5 levels); kept only to work out the rank totals. */
    private fun oldStep(level: Int): Int = ((50 + 3 * (level - 1).toDouble().pow(1.6)) / 5).roundToInt() * 5

    /** Total XP needed to reach each rank: 0, 310, 905, 1,960 … 31,885. */
    val RANK_XP: List<Int> = RANKS.indices.map { r -> (1..r * 5).sumOf { oldStep(it) } }

    /** Total XP needed to reach [rank]. */
    fun xpToReach(rank: Int): Int = RANK_XP[rank.coerceIn(0, RANKS.lastIndex)]

    /** Rank for a total of [xp]. */
    fun rankFor(xp: Int): Int = RANK_XP.indexOfLast { xp >= it }.coerceAtLeast(0)

    /** Rank an old saved level number (from before sub-levels were removed) stood for. */
    fun rankOfOldLevel(level: Int): Int = ((level - 1) / 5).coerceIn(0, RANKS.lastIndex)

    fun info(xp: Int): LevelInfo {
        val rank = rankFor(xp)
        val base = xpToReach(rank)
        val need = if (rank >= RANKS.lastIndex) 0 else xpToReach(rank + 1) - base
        return LevelInfo(xp, rank, xp - base, need)
    }

    /** XP for each day in [days] (any order), as date → XP. */
    fun perDay(days: Collection<DayXp>): Map<String, Int> {
        val sorted = days.filter { it.total > 0 }.sortedBy { it.date }
        val out = LinkedHashMap<String, Int>()
        var streak = 0
        var prev: LocalDate? = null
        var weekStart: LocalDate? = null
        var activeInWeek = 0
        for (d in sorted) {
            val date = runCatching { LocalDate.parse(d.date) }.getOrNull() ?: continue
            val active = d.done > 0
            streak = if (active) (if (prev != null && prev.plusDays(1) == date) streak + 1 else 1) else 0
            if (active) prev = date
            val ws = date.minusDays(date.dayOfWeek.ordinal - DayOfWeek.MONDAY.ordinal)
            if (ws != weekStart) { weekStart = ws; activeInWeek = 0 }
            var xp = d.done * 10
            if (d.done >= d.total) xp += 20
            if (active) {
                xp += (streak * 2).coerceAtMost(20)
                activeInWeek++
                if (activeInWeek == 5 || activeInWeek == 7) xp += 50
            }
            out[d.date] = xp
        }
        return out
    }

    fun total(days: Collection<DayXp>): Int = perDay(days).values.sum()
}


private fun thousands(n: Int): String = n.toString().reversed().chunked(3).joinToString(",").reversed()

/** A rank badge, drawn at [height] (all badges share one size box). */
@Composable
fun RankBadge(rank: Int, height: Dp, modifier: Modifier = Modifier) {
    Image(
        painterResource(Levels.BADGES[rank.coerceIn(0, Levels.BADGES.lastIndex)]),
        contentDescription = Levels.RANKS[rank.coerceIn(0, Levels.RANKS.lastIndex)],
        modifier = modifier.size(width = height * 0.625f, height = height),
        contentScale = ContentScale.Fit,
    )
}

/** Bridge: badge, rank, level and XP bar. Tap for the rank ladder. */
@Composable
fun LevelCard(vm: MainViewModel) {
    var ladder by remember { mutableStateOf(false) }
    val info = vm.levelInfo
    ShipCard(Modifier.fillMaxWidth(), onClick = { ladder = true }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RankBadge(info.rank, 64.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Levels.RANKS[info.rank], style = MaterialTheme.typography.titleLarge, color = Lofi.Lavender, modifier = Modifier.weight(1f))
                    Text("${thousands(info.xp)} XP", style = MaterialTheme.typography.titleLarge, color = Lofi.Butter)
                }
                PixelBar(info.fraction, Lofi.Butter)
                Row {
                    Text(
                        if (info.top) "Top rank" else "${thousands(info.into)} / ${thousands(info.need)} XP",
                        style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, modifier = Modifier.weight(1f),
                    )
                    if (!info.top) Text("Next: ${Levels.RANKS[info.rank + 1]}", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                }
                vm.xpToday.takeIf { it > 0 }?.let {
                    Text("+$it XP today", style = MaterialTheme.typography.labelSmall, color = Lofi.Mint)
                }
            }
        }
    }
    if (ladder) RankLadder(info.rank, onDismiss = { ladder = false })
}

/** Small badge + rank for a person, e.g. above the heat maps. Tap the badge for the ladder. */
@Composable
fun RankTag(name: String, color: Color, xp: Int?, modifier: Modifier = Modifier) {
    var ladder by remember { mutableStateOf(false) }
    val rank = xp?.let { Levels.rankFor(it) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (xp == null || rank == null) {
            Text("$name · no rank yet", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
            return@Row
        }
        RankBadge(rank, 44.dp, Modifier.clip(RoundedCornerShape(6.dp)).clickable { ladder = true })
        Column {
            Text(name, style = MaterialTheme.typography.titleSmall, color = color)
            Text(Levels.RANKS[rank], style = MaterialTheme.typography.labelMedium, color = Lofi.Cream)
            Text("${thousands(xp)} XP", style = MaterialTheme.typography.labelSmall, color = Lofi.Butter)
        }
    }
    if (ladder && rank != null) RankLadder(rank, onDismiss = { ladder = false })
}

/** Every rank, its badge and the XP it takes; yours is marked. */
@Composable
fun RankLadder(mine: Int, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PixelPanel(Modifier.fillMaxWidth().padding(16.dp), fill = Lofi.Night) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("RANKS", style = MaterialTheme.typography.headlineSmall, color = Lofi.Butter, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Close", color = Lofi.Muted) }
                }
                Text("Earn XP by finishing missions and showing up day after day. Reach the XP total to earn the next rank.",
                    style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                LazyColumn(Modifier.height(480.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Levels.RANKS.indices.reversed().toList()) { r ->
                        val here = r == mine
                        val reached = r <= mine
                        val shape = RoundedCornerShape(12.dp)
                        Row(
                            Modifier.fillMaxWidth().clip(shape)
                                .background(if (here) Lofi.PanelHi else Lofi.Panel)
                                .border(1.dp, if (here) Lofi.Butter else Lofi.Line, shape)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .graphicsLayer { alpha = if (reached) 1f else 0.55f },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RankBadge(r, 52.dp)
                            Column(Modifier.weight(1f)) {
                                Text(Levels.RANKS[r], style = MaterialTheme.typography.titleMedium, color = if (here) Lofi.Butter else Lofi.Cream)
                                Text(
                                    if (r == 0) "Starting rank" else "${thousands(Levels.xpToReach(r))} XP",
                                    style = MaterialTheme.typography.labelSmall, color = Lofi.Muted,
                                )
                            }
                            if (here) Text("YOU", style = MaterialTheme.typography.labelLarge, color = Lofi.Butter)
                            else if (reached) Text("✓", style = MaterialTheme.typography.titleMedium, color = Lofi.Mint)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen rank-up moment ("scanner upgrade") from rank [from] to rank [to]: a green beam sweeps down the badge, rebuilding it
 * line by line as the new rank, then a glint runs across it. Tap anywhere to close.
 */
@Composable
fun LevelUpOverlay(from: Int, to: Int, onDone: () -> Unit) {
    val oldRank = from.coerceIn(0, Levels.RANKS.lastIndex)
    val newRank = to.coerceIn(0, Levels.RANKS.lastIndex)
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        Sfx.levelUp()
        t.animateTo(1f, tween(2600, easing = LinearEasing))
        delay(2000)
        onDone()
    }
    val ms = t.value * 2600f
    val scan = ((ms - 500f) / 1300f).coerceIn(0f, 1f)        // beam position, top → bottom
    val shine = ((ms - 1950f) / 600f).coerceIn(0f, 1f)       // glint across the new badge
    val done = scan >= 1f
    val pop = ((ms - 1800f) / 250f).coerceIn(0f, 1f)
    Box(
        Modifier.fillMaxSize().background(Color(0xF00B0E20))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("RANK UP!", style = MaterialTheme.typography.displayMedium, color = Lofi.Butter,
                modifier = Modifier.graphicsLayer { val k = 0.6f + 0.4f * pop + 0.12f * kotlin.math.sin(pop * 3.1416f); scaleX = k; scaleY = k; alpha = pop })
            Box(Modifier.size(width = 150.dp, height = 240.dp), contentAlignment = Alignment.Center) {
                // old badge: only the part the beam hasn't reached yet
                RankBadge(oldRank, 240.dp, Modifier.drawWithContent {
                    clipRect(top = size.height * scan) { this@drawWithContent.drawContent() }
                })
                // new badge: the part above the beam, plus the glint (drawn only on the badge itself)
                RankBadge(newRank, 240.dp, Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                    clipRect(bottom = size.height * scan) { this@drawWithContent.drawContent() }
                    if (shine > 0f && shine < 1f) {
                        val x = -60.dp.toPx() + shine * (size.width + 120.dp.toPx())
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.85f), Color.Transparent),
                                start = Offset(x - 30.dp.toPx(), 0f), end = Offset(x + 30.dp.toPx(), 40.dp.toPx()),
                            ),
                            blendMode = BlendMode.SrcAtop,
                        )
                    }
                })
                if (scan > 0f && scan < 1f) {
                    Canvas(Modifier.size(width = 190.dp, height = 240.dp)) {
                        // scan lines over the badge
                        val gap = 6.dp.toPx()
                        val inset = 20.dp.toPx()
                        var y = 0f
                        while (y < size.height) {
                            drawLine(Lofi.Mint.copy(alpha = 0.22f), Offset(inset, y), Offset(size.width - inset, y), 2.dp.toPx())
                            y += gap
                        }
                        // the beam with a soft glow
                        val by = size.height * scan
                        drawRect(Lofi.Mint.copy(alpha = 0.18f), Offset(0f, by - 14.dp.toPx()), Size(size.width, 28.dp.toPx()))
                        drawRect(Lofi.Mint.copy(alpha = 0.35f), Offset(0f, by - 6.dp.toPx()), Size(size.width, 12.dp.toPx()))
                        drawRect(Lofi.Mint, Offset(0f, by - 2.dp.toPx()), Size(size.width, 4.dp.toPx()))
                    }
                }
            }
            Text(Levels.RANKS[if (done) newRank else oldRank], style = MaterialTheme.typography.headlineLarge,
                color = if (done) Lofi.Butter else Lofi.Cream, textAlign = TextAlign.Center)
            Text(if (done) "Promoted" else "Scanning…", style = MaterialTheme.typography.headlineSmall, color = Lofi.Lavender, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("Tap to continue", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
        }
    }
}
