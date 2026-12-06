package com.bbb.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import com.bbb.app.generated.Res
import com.bbb.app.generated.banner_bridge
import com.bbb.app.generated.banner_comms
import com.bbb.app.generated.banner_galley
import com.bbb.app.generated.banner_gym
import com.bbb.app.generated.banner_log
import com.bbb.app.generated.banner_medbay
import com.bbb.app.generated.banner_quarters
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.imageResource

/*
 * Pixel-art scene behind each room's header (title, tabs, date). The art is 128×80 pixels, scaled to the
 * screen width with sharp pixels; shorter headers show a slice of it centred on [focus] (0 = top, 1 = bottom).
 * It's dimmed and fades into the background at the bottom so the text on top stays easy to read.
 */
private fun bannerOf(room: Room): Pair<DrawableResource, Float> = when (room) {
    Room.BRIDGE -> Res.drawable.banner_bridge to 0.45f      // earthrise + two pilot seats
    Room.GALLEY -> Res.drawable.banner_galley to 0.45f      // space diner
    Room.GYM -> Res.drawable.banner_gym to 0.40f            // weight room
    Room.MEDBAY -> Res.drawable.banner_medbay to 0.35f      // scanner pod
    Room.COMMS -> Res.drawable.banner_comms to 0.35f        // antenna dish
    Room.LOG -> Res.drawable.banner_log to 0.30f            // data archive
    Room.QUARTERS -> Res.drawable.banner_quarters to 0.30f  // bunk room
}

@Composable
fun BannerBackdrop(room: Room, modifier: Modifier = Modifier) {
    val (res, focus) = bannerOf(room)
    Box(modifier) {
        Image(
            bitmap = imageResource(res),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, focus * 2f - 1f),
            alpha = 0.62f,
            filterQuality = FilterQuality.None,
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Lofi.Night.copy(alpha = 0.5f),
                    0.25f to Color.Transparent,
                    0.7f to Color.Transparent,
                    1f to Lofi.Night,
                ),
            ),
        )
    }
}

/** Lets something reach [h] past its parent's padding on the left and right (e.g. a banner in a padded list). */
fun Modifier.bleed(h: Dp): Modifier = layout { m, c ->
    val extra = h.roundToPx() * 2
    val p = m.measure(c.copy(minWidth = c.minWidth + extra, maxWidth = c.maxWidth + extra))
    layout(p.width - extra, p.height) { p.place(-extra / 2, 0) }
}

/** A soft dark shadow so header text reads over the banner art. */
fun TextStyle.onArt(): TextStyle = copy(shadow = Shadow(Color.Black, Offset(0f, 3f), 6f))
