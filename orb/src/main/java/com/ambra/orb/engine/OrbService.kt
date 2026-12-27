package com.ambra.orb.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class OrbService : LifecycleService(), SavedStateRegistryOwner {

    @Inject lateinit var controller: OrbController
    @Inject lateinit var preferences: OrbPreferences
    @Inject lateinit var panelContent: OrbPanelContent

    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedState.savedStateRegistry

    // Separate lifecycle for the overlay so animations pause while the screen is off.
    private val overlayOwner = object : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    // Outlives the service so the last position is still saved.
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var window: OrbWindow? = null
    private var startJob: Job? = null
    private var panel: PanelWindow? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    closePanel()
                    overlayOwner.registry.currentState = Lifecycle.State.CREATED
                }
                Intent.ACTION_SCREEN_ON ->
                    overlayOwner.registry.currentState = Lifecycle.State.RESUMED
                else -> closePanel() // Home or Recents pressed
            }
        }
    }

    override fun onCreate() {
        savedState.performAttach()
        savedState.performRestore(null)
        super.onCreate()
        overlayOwner.registry.currentState = Lifecycle.State.RESUMED
        ContextCompat.registerReceiver(
            this, screenReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
                addAction(Intent.ACTION_SCREEN_ON)
                @Suppress("DEPRECATION")
                addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
            },
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        val started = runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
        }.isSuccess

        if (!started || intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (window == null && startJob == null) {
            startJob = lifecycleScope.launch {
                val newWindow = OrbWindow(
                    serviceContext = this@OrbService,
                    lifecycleOwner = overlayOwner,
                    savedStateOwner = this@OrbService,
                    controller = controller,
                    position = preferences.position(),
                    onMoved = { saveScope.launch { preferences.savePosition(it) } },
                    onTap = ::openPanel,
                    onLongPress = { stopSelf() }
                )
                runCatching { newWindow.show() }
                    .onSuccess {
                        window = newWindow
                        controller.setRunning(true)
                    }
                    .onFailure { stopSelf() }
            }
        }
        return START_STICKY
    }

    private fun openPanel() {
        if (panel != null) return
        val newPanel = PanelWindow(
            serviceContext = this,
            lifecycleOwner = overlayOwner,
            savedStateOwner = this,
            content = panelContent,
            onClose = ::closePanel
        )
        runCatching { newPanel.show() }.onSuccess {
            panel = newPanel
            window?.setHidden(true)
        }
    }

    private fun closePanel() {
        panel?.remove()
        panel = null
        window?.setHidden(false)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        window?.reposition()
    }

    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        closePanel()
        window?.remove()
        window = null
        overlayOwner.registry.currentState = Lifecycle.State.DESTROYED
        controller.setRunning(false)
        controller.setState(OrbState.DORMANT)
        super.onDestroy()
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Ambra Orb", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, OrbService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_orb_notification)
            .setContentTitle("Ambra Orb is on")
            .setContentText("Long-press the orb or tap Hide to close it.")
            .setColor(0xFFFFC83D.toInt())
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Hide", stop).build())
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            builder.setContentIntent(
                PendingIntent.getActivity(this, 1, it, PendingIntent.FLAG_IMMUTABLE)
            )
        }
        return builder.build()
    }

    companion object {
        private const val CHANNEL_ID = "orb"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "com.ambra.orb.STOP"

        /** Call only while the app is visible, as Android requires for foreground services. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, OrbService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OrbService::class.java))
        }
    }
}
