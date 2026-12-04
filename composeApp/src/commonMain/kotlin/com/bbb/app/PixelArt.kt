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

private val SKY = listOf(0xFF1F1530, 0xFF2E1B3F, 0xFF4A2348, 0xFF7A2F4A, 0xFFB0453F, 0xFFD9693A, 0xFFF0A045)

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
    // desert at sundown: sky bands, a few early stars, setting sun, mesas, cacti, a tumbleweed
    val cols = 96
    val p = size.width / cols
    val rows = ceil(size.height / p).toInt()
    fun px(x: Int, y: Int, c: Color, w: Int = 1, h: Int = 1) =
        drawRect(c, Offset(x * p, y * p), Size(w * p + 0.6f, h * p + 0.6f))

    val horizon = (rows * 0.70).toInt()
    val bandH = horizon / SKY.size + 1
    SKY.forEachIndexed { i, c -> px(0, i * bandH, Color(c), cols, bandH) }

    var seed = 12345L
    fun rnd(n: Int): Int { seed = (seed * 1103515245 + 12345) and 0x7fffffff; return (seed % n).toInt() }
    val tick = (phase * 24).toInt()
    for (i in 0 until 22) {
        val x = rnd(cols); val y = rnd((rows * 0.28).toInt().coerceAtLeast(1))
        px(x, y, Lofi.Cream.copy(alpha = if ((i + tick) % 9 == 0) 0.95f else 0.35f))
    }

    // setting sun with retro stripes
    val sx = (cols * 0.70).toInt(); val r = 10
    for (dy in -r..0) for (dx in -r..r) {
        if (dx * dx + dy * dy <= r * r) {
            val y = horizon + dy
            val stripe = dy > -5 && (y % 2 == 0)
            if (!stripe) px(sx + dx, y, if (dy < -6) Color(0xFFFFE29A) else Color(0xFFFFB85C))
        }
    }

    // far mesas (flat tops, sloped sides)
    val mesa = Color(0xFF6A2E3A)
    listOf(Triple(2, 18, 9), Triple(30, 14, 6), Triple(58, 10, 4), Triple(78, 20, 8)).forEach { (x0, w, h) ->
        for (i in 0 until h) px(x0 - i / 2, horizon - h + i, mesa, w + i, 1)
    }
    // desert floor
    px(0, horizon, Color(0xFF4A2A1A), cols, rows - horizon)
    px(0, horizon, Color(0xFF6B3B22), cols, 1)
    seed = 99L
    for (i in 0 until 40) px(rnd(cols), horizon + 1 + rnd((rows - horizon).coerceAtLeast(1)), Color(0xFF5A321F))

    // saguaro cacti
    val cactus = Color(0xFF1E120C)
    listOf(10 to 16, 47 to 11, 88 to 14).forEach { (cx, h) ->
        val base = horizon + 3
        px(cx, base - h, cactus, 2, h)                         // trunk
        px(cx - 3, base - h + 4, cactus, 1, 4); px(cx - 3, base - h + 7, cactus, 3, 1)   // left arm
        px(cx + 4, base - h + 2, cactus, 1, 5); px(cx + 2, base - h + 6, cactus, 3, 1)   // right arm
    }

    // tumbleweed rolling across
    val tx = ((phase * (cols + 10)).toInt()) - 5
    val ty = rows - 4 - (if ((tick / 2) % 2 == 0) 1 else 0)
    val weed = Color(0xFF8A6A3E)
    px(tx, ty, weed, 3, 1); px(tx - 1, ty + 1, weed); px(tx + 3, ty + 1, weed); px(tx + 1, ty + 1, Color(0xFF5A4326))
    px(tx, ty + 2, weed, 3, 1)

    px(0, rows - 1, Lofi.Night, cols, 1)
}
