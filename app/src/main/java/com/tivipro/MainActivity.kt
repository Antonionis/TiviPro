package com.tivipro

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.tivipro.data.network.DeviceManager
import com.tivipro.data.repository.DataRepositoryImpl
import com.tivipro.ui.TiviProApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        try {
            System.setProperty("java.net.preferIPv4Stack", "true")
            System.setProperty("java.net.preferIPv6Addresses", "false")
        } catch (_: Exception) {}

        super.onCreate(savedInstanceState)
        try {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } catch (_: Exception) {}
        enableEdgeToEdge()

        hideSystemUi()

        // Llamar a la verificación del dispositivo al abrir la app
        verificarDispositivo()

        intent?.data?.let { uri ->
            lifecycleScope.launch {
                com.tivipro.data.trakt.TraktAuthManager(applicationContext).handleOAuthRedirect(uri)
                com.tivipro.data.gdrive.DriveAuthManager(applicationContext).handleOAuthRedirect(uri)
            }
        }

        setContent {
            TiviProApp(modifier = Modifier.fillMaxSize())
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.data?.let { uri ->
            lifecycleScope.launch {
                com.tivipro.data.trakt.TraktAuthManager(applicationContext).handleOAuthRedirect(uri)
                com.tivipro.data.gdrive.DriveAuthManager(applicationContext).handleOAuthRedirect(uri)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            com.tivipro.data.trakt.TraktScrobbleHelper.syncTraktHistoryToApp(
                context = applicationContext,
                dataRepo = DataRepositoryImpl.getInstance(applicationContext),
                force = false
            )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemUi()
        }
    }

    private fun hideSystemUi() {
        try {
            val windowInsetsController = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
            windowInsetsController.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            windowInsetsController.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        } catch (_: Exception) {}
    }

    fun verificarDispositivo() {
        lifecycleScope.launch {
            val status = DeviceManager.verificarDispositivo(this@MainActivity)
            DataRepositoryImpl.getInstance(applicationContext).setPremiumStatus(status.isPremium)
            if (status.isBlocked) {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Acceso denegado")
                    .setMessage("Este dispositivo ha sido bloqueado.")
                    .setCancelable(false)
                    .setPositiveButton("Salir") { _, _ -> finish() }
                    .show()
            }
        }
    }
}
