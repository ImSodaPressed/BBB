package com.bbb.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import org.jetbrains.compose.resources.Font
import com.bbb.app.generated.Res
import com.bbb.app.generated.pixelify_sans
import com.bbb.app.generated.vt323
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import kotlin.math.roundToInt

// ---------------------------------------------------------------- lofi night palette

/** Dusk-on-the-range palette (names kept from MacroTrack's original lo-fi theme). */
object Lofi {
    val Night = Color(0xFF1E140E)       // background: dark leather
    val Panel = Color(0xFF2B1D14)       // cards
    val PanelHi = Color(0xFF3A2719)
    val Border = Color(0xFF7A5434)      // saddle brown
    val Shadow = Color(0xFF120B07)
    val Cream = Color(0xFFF2E3C6)       // text: parchment
    val Muted = Color(0xFFC2A887)       // dusty tan
    val Peach = Color(0xFFE8873A)       // primary / calories: sunset orange
    val Pink = Color(0xFFD9614C)        // protein: rust
    val Butter = Color(0xFFF2C14E)      // carbs: gold
    val Mint = Color(0xFF8DB36F)        // fat: cactus green
    val Lavender = Color(0xFF5FB3AE)    // accent: turquoise
    val Red = Color(0xFFE5533D)
}


private fun TextStyle.px(family: FontFamily, size: Int, line: Int = size + 4) =
    copy(fontFamily = family, fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp)

private val base = Typography()

@Composable
private fun lofiTypography(): Typography {
    val PixelDisplay = FontFamily(Font(Res.font.pixelify_sans))
    val PixelBody = FontFamily(Font(Res.font.vt323))
    return Typography(
    displayLarge = base.displayLarge.px(PixelDisplay, 48, 54),
    displayMedium = base.displayMedium.px(PixelDisplay, 40, 46),
    displaySmall = base.displaySmall.px(PixelDisplay, 34, 40),
    headlineLarge = base.headlineLarge.px(PixelDisplay, 30, 36),
    headlineMedium = base.headlineMedium.px(PixelDisplay, 26, 32),
    headlineSmall = base.headlineSmall.px(PixelDisplay, 22, 28),
    titleLarge = base.titleLarge.px(PixelDisplay, 20, 26),
    titleMedium = base.titleMedium.px(PixelDisplay, 17, 22),
    titleSmall = base.titleSmall.px(PixelDisplay, 15, 20),
    bodyLarge = base.bodyLarge.px(PixelBody, 22, 24),
    bodyMedium = base.bodyMedium.px(PixelBody, 20, 22),
    bodySmall = base.bodySmall.px(PixelBody, 18, 20),
    labelLarge = base.labelLarge.px(PixelBody, 20, 22),
    labelMedium = base.labelMedium.px(PixelBody, 18, 20),
    labelSmall = base.labelSmall.px(PixelBody, 16, 18),
    )
}

private val LofiColors = darkColorScheme(
    primary = Lofi.Peach, onPrimary = Lofi.Night,
    primaryContainer = Color(0xFF3D2F55), onPrimaryContainer = Lofi.Cream,
    secondary = Lofi.Pink, onSecondary = Lofi.Night,
    secondaryContainer = Color(0xFF45305A), onSecondaryContainer = Lofi.Cream,
    tertiary = Lofi.Mint, onTertiary = Lofi.Night,
    background = Lofi.Night, onBackground = Lofi.Cream,
    surface = Lofi.Night, onSurface = Lofi.Cream,
    surfaceVariant = Lofi.PanelHi, onSurfaceVariant = Lofi.Muted,
    surfaceContainerLowest = Lofi.Night, surfaceContainerLow = Lofi.Panel,
    surfaceContainer = Lofi.Panel, surfaceContainerHigh = Lofi.PanelHi,
    surfaceContainerHighest = Lofi.PanelHi,
    outline = Lofi.Border, outlineVariant = Lofi.Border,
    error = Lofi.Red, onError = Lofi.Night,
    inverseSurface = Lofi.Cream, inverseOnSurface = Lofi.Night, inversePrimary = Lofi.Peach,
)

private val LofiShapes = Shapes(
    extraSmall = CutCornerShape(3.dp), small = CutCornerShape(3.dp), medium = CutCornerShape(4.dp),
    large = CutCornerShape(5.dp), extraLarge = CutCornerShape(6.dp),
)

@Composable
fun LofiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LofiColors, typography = lofiTypography(), shapes = LofiShapes, content = content)
}

// ---------------------------------------------------------------- pixel boxes

/** Draws a chunky pixel box: notched corners, solid fill and a hard drop shadow. */
fun Modifier.pixelBox(
    fill: Color = Lofi.Panel,
    border: Color = Lofi.Border,
    pixel: Dp = 3.dp,
    shadow: Boolean = true,
): Modifier = drawBehind {
    val p = pixel.toPx()
    val w = size.width - if (shadow) p else 0f
    val h = size.height - if (shadow) p else 0f
    if (shadow) notchedRect(Lofi.Shadow, p, p, w, h, p)
    notchedRect(border, 0f, 0f, w, h, p)
    drawRect(fill, Offset(p, p), Size(w - 2 * p, h - 2 * p))
}

private fun DrawScope.notchedRect(c: Color, x: Float, y: Float, w: Float, h: Float, p: Float) {
    drawRect(c, Offset(x + p, y), Size(w - 2 * p, h))
    drawRect(c, Offset(x, y + p), Size(w, h - 2 * p))
}

@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    fill: Color = Lofi.Panel,
    border: Color = Lofi.Border,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.pixelBox(fill, border).padding(start = 14.dp, top = 12.dp, end = 17.dp, bottom = 15.dp), content = content)
}

@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Lofi.Peach,
    outlined: Boolean = false,
    icon: PixelSprite? = null,
) {
    val fg = when {
        !enabled -> Lofi.Muted.copy(alpha = 0.5f)
        outlined -> color
        else -> Lofi.Night
    }
    val fill = when {
        outlined -> Lofi.Night
        enabled -> color
        else -> Lofi.PanelHi
    }
    Row(
        modifier
            .pixelBox(fill = fill, border = if (enabled) (if (outlined) color else color.darken()) else Lofi.Border)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = 14.dp, top = 9.dp, end = 17.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Sprite(icon, Modifier.size(18.dp), tint = fg)
        Text(text.uppercase(), color = fg, style = MaterialTheme.typography.titleSmall)
    }
}

fun Color.darken(f: Float = 0.7f) = Color(red * f, green * f, blue * f, alpha)

/** Segmented "HP bar" style progress bar. */
@Composable
fun PixelBar(fraction: Float, color: Color, modifier: Modifier = Modifier, segments: Int = 20) {
    val over = fraction > 1.02f
    val filled = (fraction.coerceIn(0f, 1f) * segments).roundToInt()
    Canvas(modifier.fillMaxWidth().height(16.dp)) {
        val p = 2.dp.toPx()
        notchedRect(Lofi.Border, 0f, 0f, size.width, size.height, p)
        drawRect(Lofi.Shadow, Offset(p, p), Size(size.width - 2 * p, size.height - 2 * p))
        val gap = p
        val inner = size.width - 4 * p
        val segW = (inner - gap * (segments - 1)) / segments
        for (i in 0 until segments) {
            val x = 2 * p + i * (segW + gap)
            val c = when {
                i >= filled -> Lofi.PanelHi
                over -> Lofi.Red
                else -> color
            }
            drawRect(c, Offset(x, 2 * p), Size(segW, size.height - 4 * p))
            if (i < filled) drawRect(Color.White.copy(alpha = 0.25f), Offset(x, 2 * p), Size(segW, p))
        }
    }
}

// ---------------------------------------------------------------- sprites

@Composable
fun Sprite(sprite: PixelSprite, modifier: Modifier = Modifier.size(32.dp), tint: Color? = null) {
    Canvas(modifier) {
        val rows = sprite.rows
        val n = rows.size
        val m = rows[0].length
        val px = min(size.width / m, size.height / n)
        val ox = (size.width - px * m) / 2
        val oy = (size.height - px * n) / 2
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                if (ch != '.') {
                    val c = tint ?: sprite.palette[ch]
                    if (c != null) drawRect(c, Offset(ox + x * px, oy + y * px), Size(px + 0.6f, px + 0.6f))
                }
            }
        }
    }
}

/** Picks a pixel-art icon for a food name (see [FoodIcons]). */
fun spriteFor(name: String): PixelSprite = FoodIcons.spriteFor(name)
