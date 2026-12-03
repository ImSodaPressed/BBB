package com.bbb.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.sin

/** Open Food Facts serves each photo in several sizes; pick a sharper one for big thumbnails. */
fun sizedPhoto(url: String, px: Int): String =
    url.replace(Regex("\\.(100|200|400)\\.jpg$"), ".$px.jpg")

/**
 * Food picture: the real package photo when one exists (Open Food Facts), cropped to fill a
 * pixel frame; otherwise a pixel-art icon picked from the food's name.
 * [gtin] lets brand products fetch their photo lazily.
 */
@Composable
fun FoodThumb(name: String, imageUrl: String?, gtin: String? = null, size: Dp = 88.dp, per100: Nutrients? = null) {
    val url by produceState(initialValue = imageUrl, imageUrl, gtin) {
        if (value == null && gtin != null) value = FoodApi.productImage(gtin)
    }
    // 200 px photos are always ready on Open Food Facts; 400 px ones are made on request and can
    // stall, so only big views try them, falling back to 200 px on failure.
    var large by remember(url) { mutableStateOf(size >= 120.dp) }
    val u = url?.let { sizedPhoto(it, if (large) 400 else 200) }
    var loaded by remember(u) { mutableStateOf(false) }
    Box(
        Modifier
            .size(size)
            .clip(CutCornerShape(4.dp))
            .background(if (loaded) Color.Transparent else Lofi.PanelHi),
        contentAlignment = Alignment.Center,
    ) {
        // Pixel icon shows until (or instead of) the photo.
        if (!loaded) Sprite(remember(name, per100) { FoodIcons.spriteFor(name, per100) }, Modifier.fillMaxSize().padding(size / 10))
        if (u != null) {
            AsyncImage(
                model = u,
                contentDescription = name,
                contentScale = ContentScale.Crop,     // fill the whole square, no borders
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { loaded = true },
                onError = { if (large) large = false },
            )
        }
    }
}

/** Loading animation: an apple, cookie and toast get bites taken out, then the milk tips over and spills. */
@Composable
fun PixelLoader(modifier: Modifier = Modifier.size(40.dp)) {
    val frames = LoaderFrames.ALL
    val i by produceState(0) {
        while (true) {
            delay(frames[value].second)
            value = (value + 1) % frames.size
        }
    }
    Sprite(frames[i].first, modifier)
}

private val SKY = listOf(0xFF140F24, 0xFF1A1430, 0xFF22193C, 0xFF2B1F48, 0xFF372554, 0xFF472B5E, 0xFF5A3265)
private val CAT = listOf("x.x..", "xxx..", "xxx.x", "xxxxx")

/** Chill pixel night skyline with twinkling stars, a moon and a cat on a rooftop. */
@Composable
fun NightBanner(modifier: Modifier = Modifier, height: Dp = 140.dp, content: @Composable BoxScope.() -> Unit = {}) {
    val t = rememberInfiniteTransition(label = "night")
    val phase by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "twinkle",
    )
    Box(modifier.fillMaxWidth().height(height).pixelBox(fill = Color.Transparent, pixel = 3.dp)) {
        Canvas(Modifier.fillMaxSize().padding(start = 3.dp, top = 3.dp, end = 6.dp, bottom = 6.dp)) {
            drawNight(phase)
        }
        Box(Modifier.fillMaxSize().padding(start = 16.dp, top = 12.dp, end = 18.dp, bottom = 14.dp), content = content)
    }
}

private fun DrawScope.drawNight(phase: Float) {
    val cols = 96
    val p = size.width / cols
    val rows = ceil(size.height / p).toInt()
    fun px(x: Int, y: Int, c: Color, w: Int = 1, h: Int = 1) =
        drawRect(c, Offset(x * p, y * p), Size(w * p + 0.6f, h * p + 0.6f))

    // sky bands
    val bandH = rows / SKY.size + 1
    SKY.forEachIndexed { i, c -> px(0, i * bandH, Color(c), cols, bandH) }

    // stars (deterministic positions, a few twinkle)
    var seed = 12345L
    fun rnd(n: Int): Int { seed = (seed * 1103515245 + 12345) and 0x7fffffff; return (seed % n).toInt() }
    val tick = (phase * 24).toInt()
    for (i in 0 until 46) {
        val x = rnd(cols); val y = rnd((rows * 0.62).toInt().coerceAtLeast(1))
        val bright = (i + tick) % 11 == 0
        if (bright) {
            px(x, y, Lofi.Cream); px(x - 1, y, Lofi.Cream.copy(alpha = 0.5f)); px(x + 1, y, Lofi.Cream.copy(alpha = 0.5f))
            px(x, y - 1, Lofi.Cream.copy(alpha = 0.5f)); px(x, y + 1, Lofi.Cream.copy(alpha = 0.5f))
        } else {
            px(x, y, Lofi.Cream.copy(alpha = if (i % 3 == 0) 0.85f else 0.4f))
        }
    }

    // crescent moon
    val mx = cols - 16; val my = 7; val r = 5
    for (dx in -r..r) for (dy in -r..r) {
        if (dx * dx + dy * dy <= r * r + 2) {
            val ex = dx - 2; val ey = dy + 1
            if (ex * ex + ey * ey > (r - 1) * (r - 1)) px(mx + dx, my + dy, Color(0xFFFFE8B0))
        }
    }

    // distant hills
    for (x in 0 until cols) {
        val h = (rows * 0.30 + sin(x * 0.11) * 2.5 + sin(x * 0.037 + 1.0) * 3).toInt().coerceAtLeast(1)
        px(x, rows - h, Color(0xFF2C1F48), 1, h)
    }

    // city skyline with lit windows
    seed = 777L
    var x = 0
    var b = 0
    while (x < cols) {
        val w = 5 + rnd(5)
        val h = (rows * 0.18).toInt() + rnd((rows * 0.28).toInt().coerceAtLeast(1))
        val top = rows - h
        px(x, top, Color(0xFF1A1430), w, h)
        var wy = top + 2
        while (wy < rows - 2) {
            var wx = x + 1
            while (wx < x + w - 1) {
                if (rnd(5) == 0) px(wx, wy, Lofi.Butter.copy(alpha = 0.85f))
                wx += 2
            }
            wy += 3
        }
        if (b == 4) {
            CAT.forEachIndexed { cy, row ->
                row.forEachIndexed { cx, ch -> if (ch == 'x') px(x + 1 + cx, top - CAT.size + cy, Color(0xFF0B0812)) }
            }
        }
        x += w + 1
        b++
    }
    // ground
    px(0, rows - 1, Lofi.Night, cols, 1)
}
