package com.example.drishtijava

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.drishtijava.ui.camera.CameraViewModel
import com.example.drishtijava.ui.components.DrishtiAnimatedDialog
import com.example.drishtijava.ui.components.DrishtiTonalButton
import com.example.drishtijava.ui.navigation.DrishtiNavGraph
import com.example.drishtijava.ui.theme.DrishtiTheme
import com.example.drishtijava.ui.theme.ThemePreferencesStore
import java.util.Locale

/** Single-activity Compose entry point; camera, inference and alert resources live in [DrishtiService]. */
class MainActivity : ComponentActivity() {
    private val cameraViewModel: CameraViewModel by viewModels()
    private lateinit var themePreferencesStore: ThemePreferencesStore
    private lateinit var cameraPermissionLauncher: ActivityResultLauncher<String>
    private lateinit var notificationPermissionLauncher: ActivityResultLauncher<String>

    private var serviceBound: Boolean = false
    private var showTtsFallbackDialog by mutableStateOf(false)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val service = (binder as DrishtiService.LocalBinder).getService()
            cameraViewModel.attachService(service)
            val hasNotifPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            cameraViewModel.checkNotificationPermissionPrompt(hasNotifPermission)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            cameraViewModel.detachService()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        themePreferencesStore = ThemePreferencesStore(this)

        cameraPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            cameraViewModel.onCameraPermissionResult(granted)
            if (granted) {
                startAndBindService("start")
            }
        }

        notificationPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            cameraViewModel.onNotificationPermissionResult(granted)
        }

        setContent {
            val themeSettings by themePreferencesStore.themeSettings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeSettings.themeMode) {
                AppSettings.APP_THEME_LIGHT -> false
                AppSettings.APP_THEME_DARK -> true
                else -> systemDark
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        androidx.activity.SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (darkTheme) {
                        androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        androidx.activity.SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
                onDispose {}
            }

            DrishtiTheme(
                themePreference = themeSettings.themeMode,
                dynamicColor = themeSettings.dynamicColorEnabled
            ) {
                DrishtiNavGraph(
                    cameraViewModel = cameraViewModel,
                    onRequestCameraPermission = {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenVoiceDataSettings = ::openVoiceDataSettings,
                    onOpenBatterySettings = ::openBatterySettings,
                    onOpenVendorBackgroundSettings = ::openVendorBackgroundSettings,
                    onOpenAppSettings = ::openAppDetails
                )

                DrishtiAnimatedDialog(
                    visible = showTtsFallbackDialog,
                    onDismissRequest = { showTtsFallbackDialog = false }
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.install_voice_data_message,
                                stringResource(R.string.spoken_alert_language)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        DrishtiTonalButton(onClick = { showTtsFallbackDialog = false }) {
                            Text(stringResource(R.string.got_it))
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        cameraViewModel.registerPocketSensor()
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        cameraViewModel.onCameraPermissionResult(granted)
        if (granted) {
            startAndBindService("start")
        } else if (!isFinishing) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    override fun onPause() {
        cameraViewModel.unregisterPocketSensor()
        super.onPause()
    }

    override fun onStop() {
        cameraViewModel.detachService()
        if (serviceBound) {
            unbindService(serviceConnection)
            serviceBound = false
        }
        super.onStop()
    }

    override fun onDestroy() {
        themePreferencesStore.dispose()
        super.onDestroy()
    }

    private fun startAndBindService(action: String) {
        val intent = Intent(this, DrishtiService::class.java).setAction(action)
        try {
            ContextCompat.startForegroundService(this, intent)
            if (!serviceBound) {
                serviceBound = bindService(
                    Intent(this, DrishtiService::class.java),
                    serviceConnection,
                    BIND_AUTO_CREATE
                )
            }
        } catch (_: SecurityException) {
            cameraViewModel.onServiceStartFailed()
        } catch (_: IllegalStateException) {
            cameraViewModel.onServiceStartFailed()
        }
    }

    private fun openVoiceDataSettings() {
        try {
            startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        } catch (_: Exception) {
            showTtsFallbackDialog = true
        }
    }

    private fun openBatterySettings() {
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (_: Exception) {
            openAppDetails()
        }
    }

    private fun openVendorBackgroundSettings() {
        val manufacturer = Build.MANUFACTURER.lowercase(Locale.ROOT)
        try {
            val vendor = Intent()
            when {
                "xiaomi" in manufacturer || "redmi" in manufacturer || "poco" in manufacturer -> {
                    vendor.action = "miui.intent.action.OP_AUTO_START"
                    vendor.setPackage("com.miui.securitycenter")
                }
                "oppo" in manufacturer || "realme" in manufacturer -> {
                    vendor.component = ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.startupapp.StartupAppListActivity"
                    )
                }
                "vivo" in manufacturer -> {
                    vendor.component = ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                    )
                }
                "samsung" in manufacturer -> {
                    vendor.action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                    vendor.data = Uri.parse("package:$packageName")
                }
                else -> {
                    openBatterySettings()
                    return
                }
            }
            startActivity(vendor)
        } catch (_: Exception) {
            openAppDetails()
        }
    }

    private fun openAppDetails() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        )
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
