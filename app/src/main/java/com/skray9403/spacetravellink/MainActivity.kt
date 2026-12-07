package com.skray9403.spacetravellink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.skray9403.spacetravellink.ui.SpaceTravelApp
import com.skray9403.spacetravellink.ui.theme.SpaceTravelTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpaceTravelTheme {
                SpaceTravelApp()
            }
        }
    }
}
