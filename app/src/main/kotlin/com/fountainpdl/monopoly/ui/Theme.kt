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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fountainpdl.monopoly.engine.PlayerKind

object FP {
    val Deep = Color(0xFF17102B)
    val Deeper = Color(0xFF090811)
    val Card = Color(0xFF22163F)
    val Panel = Color(0xFF1B1235)
    val Gold = Color(0xFFD9AD45)
    val GoldLight = Color(0xFFF3D98A)
    val GoldDark = Color(0xFFA9771F)
    val Purple = Color(0xFF7135D6)
    val Violet = Color(0xFFB79BFF)
    val Red = Color(0xFFE34453)
}

private val fountainScheme = darkColorScheme(
    primary = FP.Gold,
    onPrimary = Color(0xFF1B1400),
    secondary = FP.Violet,
    tertiary = FP.Red,
    background = FP.Deeper,
    onBackground = Color.White,
    surface = FP.Deep,
    onSurface = Color.White,
    surfaceVariant = FP.Card,
    onSurfaceVariant = Color(0xFFD9D0F0),
)

@Composable
fun FountainTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = fountainScheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            content = content,
        )
    }
}

fun kindLabel(k: PlayerKind): String = when (k) {
    PlayerKind.HUMAN -> "Human"
    PlayerKind.AI_EASY -> "AI - Easy"
    PlayerKind.AI_NORMAL -> "AI - Normal"
    PlayerKind.AI_HARD -> "AI - Hard"
    PlayerKind.REMOTE -> "Remote"
}

@Composable
fun FountainBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF090811), Color(0xFF1A0F3D), Color(0xFF090811)))),
        content = content,
    )
}

@Composable
fun GoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    big: Boolean = false,
) {
    val shape = RoundedCornerShape(16.dp)
    val fill = if (enabled) {
        Brush.verticalGradient(listOf(FP.GoldLight, FP.Gold, FP.GoldDark))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF3A3350), Color(0xFF2A2440)))
    }
    Box(
        modifier = modifier
            .height(if (big) 58.dp else 46.dp)
            .clip(shape)
            .background(fill)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) Color(0xFF1B1400) else Color(0xFF8A82A8),
            fontWeight = FontWeight.Black,
            fontSize = if (big) 18.sp else 15.sp,
            letterSpacing = 1.sp,
        )
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(16.dp)
    val c = if (enabled) FP.Violet else FP.Violet.copy(alpha = 0.35f)
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(shape)
            .border(1.5.dp, c.copy(alpha = if (enabled) 0.7f else 0.3f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = c, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(FP.Panel.copy(alpha = 0.92f))
            .border(1.dp, FP.Violet.copy(alpha = 0.25f), shape)
            .padding(14.dp),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = FP.Violet,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 1.5.sp,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}
