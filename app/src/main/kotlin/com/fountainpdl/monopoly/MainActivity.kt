package com.fountainpdl.monopoly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.fountainpdl.monopoly.ui.AppRoot
import com.fountainpdl.monopoly.ui.FountainTheme
import com.fountainpdl.monopoly.ui.GameSaves
import com.fountainpdl.monopoly.ui.Settings
import com.fountainpdl.monopoly.ui.SoundFx
import com.fountainpdl.monopoly.ui.Stats
import com.fountainpdl.monopoly.ui.TextureCache

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SoundFx.init(applicationContext)
        Settings.init(applicationContext)
        Stats.init(applicationContext)
        GameSaves.init(applicationContext)
        TextureCache.init(applicationContext)
        setContent { FountainTheme { AppRoot() } }
    }
}
