package com.iljo.lifecoach.healthconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.iljo.lifecoach.healthconnect.ui.HealthConnectViewerApp
import com.iljo.lifecoach.healthconnect.ui.theme.HealthViewerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HealthViewerTheme {
                HealthConnectViewerApp()
            }
        }
    }
}
