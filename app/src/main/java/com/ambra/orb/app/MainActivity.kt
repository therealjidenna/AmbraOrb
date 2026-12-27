package com.ambra.orb.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ambra.orb.assistant.AssistantActivity
import com.ambra.orb.engine.OrbController
import com.ambra.orb.engine.OrbService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var controller: OrbController

    private var overlayAllowed by mutableStateOf(false)
    private var notificationsAllowed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val running by controller.running.collectAsStateWithLifecycle()
            val state by controller.state.collectAsStateWithLifecycle()
            val notificationRequest = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { notificationsAllowed = it }

            HomeScreen(
                overlayAllowed = overlayAllowed,
                notificationsAllowed = notificationsAllowed,
                running = running,
                state = state,
                onAllowOverlay = {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                },
                onAllowNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onToggleOrb = { on ->
                    if (on && Settings.canDrawOverlays(this)) OrbService.start(this)
                    else OrbService.stop(this)
                },
                onSelectState = controller::setState,
                onOpenAssistant = {
                    startActivity(Intent(this, AssistantActivity::class.java))
                },
                onOpenBackend = {
                    startActivity(Intent(this, BackendActivity::class.java))
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        overlayAllowed = Settings.canDrawOverlays(this)
        notificationsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
}
