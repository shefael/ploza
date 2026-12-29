package com.ploza.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.ploza.app.data.PlozaRepository
import com.ploza.app.notifications.ReminderReceiver
import com.ploza.app.ui.PlozaApp

class MainActivity : ComponentActivity() {

    private lateinit var repository: PlozaRepository
    private val openRouteState = mutableStateOf<String?>(null)

    private val requestNotifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission résultat géré silencieusement au prochain rappel */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = PlozaRepository.getInstance(applicationContext)
        ReminderReceiver.ensureChannel(applicationContext)
        openRouteState.value = intent?.getStringExtra(ReminderReceiver.EXTRA_OPEN_ROUTE)
        requestNotificationPermissionIfNeeded()

        setContent {
            PlozaApp(
                repository = repository,
                initialOpenRoute = openRouteState.value,
                onRouteConsumed = { openRouteState.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openRouteState.value = intent.getStringExtra(ReminderReceiver.EXTRA_OPEN_ROUTE)
    }

    override fun onStart() {
        super.onStart()
        repository.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            repository.onAppBackgrounded()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
