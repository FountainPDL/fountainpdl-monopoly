package com.fountainpdl.monopoly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.fountainpdl.monopoly.ui.AppRoot
import com.fountainpdl.monopoly.ui.FountainTheme
import com.fountainpdl.monopoly.ui.SoundFx

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SoundFx.init(applicationContext)
        setContent { FountainTheme { AppRoot() } }
    }
}
