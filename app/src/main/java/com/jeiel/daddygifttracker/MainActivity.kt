package com.jeiel.daddygifttracker

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeiel.daddygifttracker.data.ThemeMode
import com.jeiel.daddygifttracker.notification.Reminders
import com.jeiel.daddygifttracker.ui.components.PrimaryButton
import com.jeiel.daddygifttracker.ui.screens.AppScreen
import com.jeiel.daddygifttracker.ui.theme.GyeongjosaTheme
import com.jeiel.daddygifttracker.ui.theme.LocalInk
import com.jeiel.daddygifttracker.viewmodel.LedgerViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: LedgerViewModel by viewModels()
    private val app get() = application as LedgerApp
    private var unlocked by mutableStateOf(false)
    private var leftAt = 0L

    private val credential = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) unlocked = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Reminders.createChannel(this)
        // 화면을 돌려 다시 만들어진 것이라면 방금 연 잠금을 다시 묻지 않는다.
        unlocked = unlockedAcrossRotation || !app.settings.settings.value.appLock
        if (savedInstanceState == null) receiveShared(intent)

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(style, style)
            }
            LaunchedEffect(settings.appLock) {
                if (settings.appLock) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            GyeongjosaTheme(dark) {
                CompositionLocalProvider(LocalContentColor provides LocalInk.current.ink) {
                    // 잠긴 동안 화면은 치우되, 적던 내용과 보던 자리는 간직했다가 풀면 돌려준다.
                    val kept = rememberSaveableStateHolder()
                    Box(Modifier.fillMaxSize().background(LocalInk.current.paper), contentAlignment = Alignment.Center) {
                        if (unlocked || !settings.appLock) kept.SaveableStateProvider("app") { AppScreen(vm) }
                        else {
                            LaunchedEffect(Unit) { askUnlock() }
                            PrimaryButton("잠금 풀기", ::askUnlock)
                        }
                    }
                }
            }
        }
    }

    private fun askUnlock() = AppLock.ask(this, credential) { unlocked = true }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveShared(intent)
    }

    private fun receiveShared(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { vm.sharedText.value = it.take(5_000) }
    }

    override fun onStart() {
        super.onStart()
        vm.refreshToday()
        // 파일을 고르거나 전화를 거는 짧은 사이에는 다시 잠그지 않는다.
        if (app.settings.settings.value.appLock && leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > RELOCK_AFTER) unlocked = false
        leftAt = 0
    }

    override fun onStop() {
        super.onStop()
        leftAt = SystemClock.elapsedRealtime()
        if (isChangingConfigurations) unlockedAcrossRotation = unlocked
        else {
            unlockedAcrossRotation = false
            app.scope.launch { app.backUp(force = false) }
        }
    }

    private companion object {
        const val RELOCK_AFTER = 30_000L
        var unlockedAcrossRotation = false
    }
}
