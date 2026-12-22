package com.jandrishti.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jandrishti.app.core.designsystem.JanDrishtiTheme
import com.jandrishti.app.navigation.JanDrishtiApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JanDrishtiTheme {
                JanDrishtiApp()
            }
        }
    }
}
