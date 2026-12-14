package com.fountainpdl.monopoly.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fountainpdl.monopoly.engine.Card
import com.fountainpdl.monopoly.engine.Currency
import com.fountainpdl.monopoly.engine.DeckType

/** A Chance or Community Chest card that flips over in the middle of the board. */
@Composable
fun CardReveal(card: Card, who: String, currency: Currency, auto: Boolean, onDismiss: () -> Unit) {
    val rot = remember(card.id) { Animatable(0f) }
    LaunchedEffect(card.id) { rot.animateTo(180f, tween(700, easing = FastOutSlowInEasing)) }
    val showFront = rot.value > 90f

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 270.dp, height = 176.dp)
                .graphicsLayer {
                    rotationY = if (rot.value <= 90f) rot.value else rot.value - 180f
                    cameraDistance = 14f * density
                    val sc = 0.7f + 0.3f * (rot.value / 180f)
                    scaleX = sc
                    scaleY = sc
                },
        ) {
            if (showFront) CardFace(card, who, currency, auto) else CardBack(card.deck)
        }
    }
}

private fun deckBrush(deck: DeckType): Brush = if (deck == DeckType.CHANCE) {
    Brush.verticalGradient(listOf(Color(0xFF8C5BEA), Color(0xFF4B1FA8)))
} else {
    Brush.verticalGradient(listOf(FP.GoldLight, FP.Gold, FP.GoldDark))
}

@Composable
private fun CardBack(deck: DeckType) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(deckBrush(deck))
            .border(2.dp, Color.White.copy(alpha = 0.5f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (deck == DeckType.CHANCE) "?" else "N",
                fontSize = 64.sp,
                fontWeight = FontWeight.Black,
                color = if (deck == DeckType.CHANCE) FP.GoldLight else Color(0xFF3A2500),
            )
            Text(
                if (deck == DeckType.CHANCE) "CHANCE" else "COMMUNITY CHEST",
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                color = if (deck == DeckType.CHANCE) Color.White else Color(0xFF3A2500),
            )
        }
    }
}

@Composable
private fun CardFace(card: Card, who: String, currency: Currency, auto: Boolean) {
    val shape = RoundedCornerShape(18.dp)
    val chance = card.deck == DeckType.CHANCE
    val text = card.describe(currency).substringAfter("${card.title}. ")
    Column(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(Color(0xFFF6EFD9))
            .border(2.dp, FP.Gold, shape),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(deckBrush(card.deck))
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (chance) "CHANCE" else "COMMUNITY CHEST",
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
                letterSpacing = 2.sp,
                color = if (chance) Color.White else Color(0xFF3A2500),
            )
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(card.title, fontWeight = FontWeight.Black, fontSize = 17.sp, color = Color(0xFF2A1A66), textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(text, fontSize = 13.sp, color = Color(0xFF3A3350), textAlign = TextAlign.Center, lineHeight = 17.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                if (auto) "$who drew this card" else "$who - tap to continue",
                fontSize = 11.sp,
                color = Color(0xFF7A6FA0),
            )
        }
    }
}
