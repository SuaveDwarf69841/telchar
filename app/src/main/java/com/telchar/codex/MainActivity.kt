package com.telchar.codex

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.telchar.codex.ui.TelcharApp
import com.telchar.codex.ui.theme.TelcharTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.telchar.codex.data.Comfort.init(applicationContext)
        setContent {
            TelcharTheme { TelcharApp() }
        }
    }
}
