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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import kotlin.math.roundToInt

// ---------------------------------------------------------------- lofi night palette

/** Deep-space palette (names kept from MacroTrack's original lo-fi theme). */
object Lofi {
    val Night = Color(0xFF0B0E20)       // background: deep space
    val Panel = Color(0xFF141834)       // cards
    val PanelHi = Color(0xFF22274A)
    val Line = Color(0xFF262C55)        // thin card borders and dividers
    val Border = Color(0xFF3E4680)
    val Shadow = Color(0xFF06070F)
    val Cream = Color(0xFFE8ECFF)       // text: starlight
    val Muted = Color(0xFF8E97C6)
    val Peach = Color(0xFFFF9F5A)       // primary / calories: rocket flame
    val Pink = Color(0xFFFF6FAE)        // protein: nebula pink
    val Butter = Color(0xFFFFD866)      // carbs: star yellow
    val Mint = Color(0xFF5EE0B5)        // fat: alien green
    val Lavender = Color(0xFF6EC8FF)    // accent: ion blue
    val Red = Color(0xFFFF5C6C)
}


private fun TextStyle.px(family: FontFamily, size: Int, line: Int = size + 4) =
    copy(fontFamily = family, fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Normal)

private val base = Typography()

@Composable
private fun lofiTypography(): Typography {
    val PixelDisplay = FontFamily(Font(Res.font.pixelify_sans))
    val PixelBody = FontFamily(Font(Res.font.vt323))
    val Sans = FontFamily.Default
    return Typography(
    // everything in VT323 (one weight only, so nothing is faux-bolded); it runs small, hence the larger sizes
    displayLarge = base.displayLarge.px(PixelBody, 56, 60),
    displayMedium = base.displayMedium.px(PixelBody, 48, 52),
    displaySmall = base.displaySmall.px(PixelBody, 40, 44),
    headlineLarge = base.headlineLarge.px(PixelBody, 38, 42),
    headlineMedium = base.headlineMedium.px(PixelBody, 34, 38),
    headlineSmall = base.headlineSmall.px(PixelBody, 30, 34),
    titleLarge = base.titleLarge.px(PixelBody, 27, 30),
    titleMedium = base.titleMedium.px(PixelBody, 23, 26),
    titleSmall = base.titleSmall.px(PixelBody, 21, 24),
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
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp), extraLarge = RoundedCornerShape(22.dp),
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
    border: Color = Lofi.Line,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.clip(shape).background(fill).border(1.dp, if (border == Lofi.Border) Lofi.Line else border, shape).padding(14.dp),
        content = content,
    )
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
        outlined -> Color.Transparent
        enabled -> color
        else -> Lofi.PanelHi
    }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, if (outlined) (if (enabled) color.copy(alpha = 0.6f) else Lofi.Line) else fill, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Sprite(icon, Modifier.size(16.dp), tint = fg)
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge)
    }
}

fun Color.darken(f: Float = 0.7f) = Color(red * f, green * f, blue * f, alpha)

/** Slim rounded progress bar; turns red when over the target. */
@Composable
fun PixelBar(fraction: Float, color: Color, modifier: Modifier = Modifier, @Suppress("UNUSED_PARAMETER") segments: Int = 20) {
    val over = fraction > 1.02f
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
        drawRoundRect(Lofi.Line, cornerRadius = r)
        val w = size.width * fraction.coerceIn(0f, 1f)
        if (w > 0f) drawRoundRect(if (over) Lofi.Red else color, size = Size(maxOf(w, size.height), size.height), cornerRadius = r)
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
