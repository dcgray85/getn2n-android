package com.dcgray.getn2n

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.dcgray.getn2n.ui.GetN2nTheme
import com.dcgray.getn2n.ui.MicrophonePermissionGate
import com.dcgray.getn2n.ui.Primary
import com.dcgray.getn2n.ui.SunburstBackground
import com.dcgray.getn2n.ui.TunerRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light status and navigation icons: the sunburst is dark at the edges.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val screenshot = ScreenshotMode.script(intent::getStringExtra) != null
        setContent {
            GetN2nTheme {
                CompositionLocalProvider(LocalContentColor provides Primary) {
                    Box(Modifier.fillMaxSize()) {
                        SunburstBackground()
                        @Suppress("MissingPermission")   // the gate shows the tuner only once granted
                        if (screenshot) TunerRoute() else MicrophonePermissionGate { TunerRoute() }
                    }
                }
            }
        }
    }
}
