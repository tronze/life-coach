package com.iljo.lifecoach.healthconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.iljo.lifecoach.healthconnect.ui.LifeCoachNativeApp
import com.iljo.lifecoach.healthconnect.ui.theme.LifeCoachHealthTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LifeCoachHealthTheme {
                LifeCoachNativeApp()
            }
        }
    }
}
