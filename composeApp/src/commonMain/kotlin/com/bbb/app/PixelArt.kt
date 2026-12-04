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

private val SKY = listOf(0xFF070914, 0xFF0B0E22, 0xFF10132E, 0xFF15183A, 0xFF1B1D46, 0xFF221F50, 0xFF2A2158)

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
    // deep space: starfield, nebula, ringed planet, a small moon and a rocket going by
    val cols = 96
    val p = size.width / cols
    val rows = ceil(size.height / p).toInt()
    fun px(x: Int, y: Int, c: Color, w: Int = 1, h: Int = 1) =
        drawRect(c, Offset(x * p, y * p), Size(w * p + 0.6f, h * p + 0.6f))

    val bandH = rows / SKY.size + 1
    SKY.forEachIndexed { i, c -> px(0, i * bandH, Color(c), cols, bandH) }

    var seed = 4242L
    fun rnd(n: Int): Int { seed = (seed * 1103515245 + 12345) and 0x7fffffff; return (seed % n).toInt() }

    // nebula: soft dithered clouds
    for (i in 0 until 260) {
        val cx = 28 + rnd(30) - 15; val cy = rows / 2 + rnd(rows / 2) - rows / 4
        if ((cx + cy) % 2 == 0) px(cx + rnd(12), cy, Color(if (i % 3 == 0) 0x33FF6FAE else 0x2A8A6CFF))
    }

    // stars (a few twinkle)
    val tick = (phase * 24).toInt()
    for (i in 0 until 60) {
        val x = rnd(cols); val y = rnd(rows)
        val bright = (i + tick) % 13 == 0
        if (bright) {
            px(x, y, Lofi.Cream); px(x - 1, y, Lofi.Cream.copy(alpha = 0.5f)); px(x + 1, y, Lofi.Cream.copy(alpha = 0.5f))
            px(x, y - 1, Lofi.Cream.copy(alpha = 0.5f)); px(x, y + 1, Lofi.Cream.copy(alpha = 0.5f))
        } else {
            px(x, y, Lofi.Cream.copy(alpha = if (i % 3 == 0) 0.85f else 0.35f))
        }
    }

    // ringed planet
    val gx = cols - 20; val gy = rows / 2; val r = 9
    for (dy in -r..r) for (dx in -r..r) {
        if (dx * dx + dy * dy <= r * r) {
            val shade = when { dx + dy < -6 -> 0xFFFFB27A; dx + dy > 5 -> 0xFFB0507A; else -> 0xFFE0786E }
            val band = (dy + r) % 5 == 0
            px(gx + dx, gy + dy, Color(if (band) 0xFFC8607A else shade))
        }
    }
    for (dx in -16..16) {
        val dy = dx / 4
        val behind = dx in -8..8 && dy < 0
        if (!behind) { px(gx + dx, gy + dy, Color(0xFFFFE0A8)); if (kotlin.math.abs(dx) > 9) px(gx + dx, gy + dy + 1, Color(0x88FFE0A8)) }
    }

    // small grey moon
    val mx = 12; val my = 7
    for (dy in -3..3) for (dx in -3..3) if (dx * dx + dy * dy <= 9) px(mx + dx, my + dy, Color(0xFFB9BFD6))
    px(mx - 1, my, Color(0xFF8E96B0)); px(mx + 1, my + 1, Color(0xFF8E96B0), 2, 1)

    // rocket crossing with a flame trail
    val rx = ((phase * (cols + 20)).toInt()) - 10
    val ry = (rows * 0.32).toInt()
    px(rx, ry, Color(0xFFE8ECF5), 5, 3); px(rx + 5, ry + 1, Color(0xFFE8ECF5))      // body + nose
    px(rx + 2, ry + 1, Color(0xFF6EC8FF))                                          // window
    px(rx, ry - 1, Color(0xFFFF5C6C)); px(rx, ry + 3, Color(0xFFFF5C6C))            // fins
    px(rx - 2, ry + 1, Color(0xFFFF9F5A), 2, 1); px(rx - 4, ry + 1, Color(0xAAFFD866), 2, 1)

    px(0, rows - 1, Lofi.Night, cols, 1)
}
