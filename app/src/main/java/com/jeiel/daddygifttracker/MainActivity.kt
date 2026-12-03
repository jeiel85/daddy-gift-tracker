package com.jeiel.daddygifttracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jeiel.daddygifttracker.ui.screens.MainScreen
import com.jeiel.daddygifttracker.ui.theme.GyeongjosaTheme
import com.jeiel.daddygifttracker.viewmodel.GyeongjosaViewModel
import com.jeiel.daddygifttracker.notification.NotificationHelper

class MainActivity : ComponentActivity() {
    // Android 13+는 POST_NOTIFICATIONS를 런타임에 허용받아야 알림이 표시된다.
    // 거부하면 장부 기능은 그대로 쓰고 알림만 표시되지 않는다(시스템 설정에서 다시 켤 수 있음).
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) Log.i("MainActivity", "Notification permission denied; reminders will not be shown")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize notifications channel at startup
        NotificationHelper.createNotificationChannel(this)
        if (savedInstanceState == null) requestNotificationPermissionIfNeeded()

        enableEdgeToEdge()
        setContent {
            GyeongjosaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val viewModel: GyeongjosaViewModel = viewModel()
                    MainScreen(viewModel = viewModel)
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
