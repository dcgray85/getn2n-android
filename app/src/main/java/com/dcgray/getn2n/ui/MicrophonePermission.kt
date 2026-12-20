package com.dcgray.getn2n.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Shows [content] once the app may use the microphone. Until then, asks
 * for it; if it was refused, explains and offers the app's settings.
 */
@Composable
fun MicrophonePermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun granted() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    var isGranted by remember { mutableStateOf(granted()) }
    var wasRefused by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        isGranted = ok
        wasRefused = !ok
    }
    // Back from Settings, the answer may have changed.
    LifecycleResumeEffect(Unit) {
        isGranted = granted()
        onPauseOrDispose {}
    }

    if (isGranted) {
        content()
        return
    }
    // After a refusal Android may stop showing its prompt; Settings always works.
    val promptBlocked = wasRefused &&
        activity?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) == false

    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("GetN2n listens for your guitar", style = MaterialTheme.typography.headlineSmall,
             textAlign = TextAlign.Center)
        Text(
            if (promptBlocked) "Microphone access is off. Turn it on in GetN2n's settings, under Permissions."
            else "It needs the microphone to hear each string. The audio stays on your phone.",
            textAlign = TextAlign.Center,
        )
        if (promptBlocked) {
            Button(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                           Uri.fromParts("package", context.packageName, null))
                )
            }) { Text("Open Settings") }
        } else {
            Button(onClick = { request.launch(Manifest.permission.RECORD_AUDIO) }) {
                Text("Allow Microphone")
            }
        }
    }
}
