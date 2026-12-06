package com.example.transportschedule

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.transportschedule.ui.AppNav
import com.example.transportschedule.ui.TransportTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val container = (application as TransportApp).container
        setContent {
            val dark by container.session.darkTheme.collectAsStateWithLifecycle()
            TransportTheme(dark) { AppNav(container) }
        }
    }
}
