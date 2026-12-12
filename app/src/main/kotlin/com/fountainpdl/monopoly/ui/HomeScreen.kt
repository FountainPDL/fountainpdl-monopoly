package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(onNewGame: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("FountainPDL's", color = FP.Gold, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        Text("MONOPOLY", fontSize = 44.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
        Text(
            "Offline board game",
            color = FP.Water,
            modifier = Modifier.padding(top = 4.dp, bottom = 40.dp),
        )
        Button(onClick = onNewGame, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("New game", fontSize = 18.sp)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Tutorial (coming soon)")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Multiplayer (coming soon)")
        }
    }
}
