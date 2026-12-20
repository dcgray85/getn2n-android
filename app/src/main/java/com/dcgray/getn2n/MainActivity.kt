package com.dcgray.getn2n

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.dcgray.getn2n.ui.GetN2nTheme
import com.dcgray.getn2n.ui.MicrophonePermissionGate
import com.dcgray.getn2n.ui.TunerRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GetN2nTheme {
                Surface(Modifier.fillMaxSize()) {
                    @Suppress("MissingPermission")   // the gate shows the tuner only once granted
                    MicrophonePermissionGate { TunerRoute() }
                }
            }
        }
    }
}
