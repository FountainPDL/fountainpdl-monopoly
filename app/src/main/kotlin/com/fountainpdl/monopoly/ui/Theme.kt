package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fountainpdl.monopoly.engine.PlayerKind

/** Heritage palette: polished walnut, tooled leather and brass. */
object FP {
    val Deep = Color(0xFF2A1A10)
    val Deeper = Color(0xFF160D07)
    val Card = Color(0xFF3F281A)
    val Panel = Color(0xFF2F1E13)
    val Gold = Color(0xFFD4AF37)
    val GoldLight = Color(0xFFF5DE8E)
    val GoldDark = Color(0xFF8F6A1C)
    val Purple = Color(0xFF7135D6)
    val Violet = Color(0xFFD8B98A)   // warm parchment, used for labels and hairlines
    val Red = Color(0xFFC2382F)
    val Leather = Color(0xFFB98B5E)
    val LeatherDark = Color(0xFF6A4630)
    val Walnut = Color(0xFF6B3A1E)
    val Ink = Color(0xFF2B1608)
}

val Serif: FontFamily = FontFamily.Serif

val GoldFoil: Brush = Brush.verticalGradient(listOf(FP.GoldLight, FP.Gold, FP.GoldDark))

private val fountainScheme = darkColorScheme(
    primary = FP.Gold,
    onPrimary = FP.Ink,
    secondary = FP.Violet,
    tertiary = FP.Red,
    background = FP.Deeper,
    onBackground = Color(0xFFF6EBD6),
    surface = FP.Deep,
    onSurface = Color(0xFFF6EBD6),
    surfaceVariant = FP.Card,
    onSurfaceVariant = Color(0xFFD9C7A8),
)

@Composable
fun FountainTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = fountainScheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            ProvideTextStyle(TextStyle(fontFamily = Serif)) { content() }
        }
    }
}

fun kindLabel(k: PlayerKind): String = when (k) {
    PlayerKind.HUMAN -> "Human"
    PlayerKind.AI_EASY -> "AI - Easy"
    PlayerKind.AI_NORMAL -> "AI - Normal"
    PlayerKind.AI_HARD -> "AI - Hard"
    PlayerKind.REMOTE -> "Remote"
}

/** The table the game sits on: dark planked wood with a vignette. */
@Composable
fun FountainBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width.toInt().coerceAtLeast(2)
                val h = size.height.toInt().coerceAtLeast(2)
                val tex = woodTexture(w / 2 + 1, h / 2 + 1, vertical = true, seed = 5, base = 0xFF3A2314.toInt(), planks = true)
                onDrawBehind {
                    drawImage(tex, dstSize = IntSize(w, h))
                    drawRect(Color.Black.copy(alpha = 0.18f))
                }
            },
        content = content,
    )
}

/** A brass plate button. */
@Composable
fun GoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    big: Boolean = false,
) {
    val shape = RoundedCornerShape(14.dp)
    val fill = if (enabled) {
        Brush.verticalGradient(listOf(FP.GoldLight, FP.Gold, FP.GoldDark))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF4A3A2C), Color(0xFF362A20)))
    }
    Box(
        modifier = modifier
            .height(if (big) 58.dp else 46.dp)
            .clip(shape)
            .background(fill)
            .border(1.5.dp, if (enabled) FP.GoldDark else Color(0xFF2A1F16), shape)
            .drawBehind {
                if (enabled) {
                    drawRoundRect(
                        Color.White.copy(alpha = 0.30f),
                        Offset(3f, 3f),
                        Size(size.width - 6f, size.height * 0.42f),
                        CornerRadius(26f),
                    )
                }
            }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) FP.Ink else Color(0xFF8A7A66),
            fontWeight = FontWeight.Black,
            fontSize = if (big) 18.sp else 15.sp,
            letterSpacing = 1.sp,
            fontFamily = Serif,
        )
    }
}

/** A leather button with a gold outline. */
@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(14.dp)
    val gold = if (enabled) FP.Gold else FP.Gold.copy(alpha = 0.35f)
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF4A3020), Color(0xFF33200F))))
            .border(1.5.dp, gold.copy(alpha = if (enabled) 0.9f else 0.5f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = gold, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = Serif)
    }
}

/** A leather panel with a gold edge and a line of stitching just inside it. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF3E2819), Color(0xFF2B1A0F))))
            .border(1.2.dp, FP.Gold.copy(alpha = 0.55f), shape)
            .drawBehind {
                val inset = 7.dp.toPx()
                drawRoundRect(
                    FP.Gold.copy(alpha = 0.28f),
                    Offset(inset, inset),
                    Size(size.width - 2 * inset, size.height - 2 * inset),
                    CornerRadius(14.dp.toPx()),
                    style = Stroke(1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 6f))),
                )
            }
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = FP.Gold,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 2.sp,
        fontFamily = Serif,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}
