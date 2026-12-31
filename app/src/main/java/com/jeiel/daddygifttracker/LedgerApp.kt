package com.jeiel.daddygifttracker

import android.app.Application
import android.net.Uri
import android.util.Log
import com.jeiel.daddygifttracker.data.AppDatabase
import com.jeiel.daddygifttracker.data.BackupFiles
import com.jeiel.daddygifttracker.data.LedgerRepository
import com.jeiel.daddygifttracker.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LedgerApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val repository by lazy { LedgerRepository(AppDatabase.get(this)) }
    val settings by lazy { SettingsStore.get(this) }
    val files by lazy { BackupFiles(this) }
    private val backupLock = Mutex()

    /** 고른 파일에 장부를 쓴다. 성공하면 true. 실패한 까닭은 설정에 남겨 화면에 보인다. */
    suspend fun backUp(force: Boolean): Boolean = backupLock.withLock {
        val current = settings.settings.value
        if (current.backupUri.isEmpty() || (!force && !current.needsBackup)) return@withLock false
        try {
            val now = System.currentTimeMillis()
            val ledger = repository.snapshot()
            // 비어 있는 장부로 멀쩡한 백업을 덮어쓰지 않는다.
            if (ledger.isEmpty) return@withLock false
            files.writeBackup(Uri.parse(current.backupUri), ledger, now)
            settings.update { it.copy(lastBackupAt = now, backupError = "") }
            true
        } catch (e: Exception) {
            Log.w("Backup", "자동 백업 실패", e)
            val reason = if (e is SecurityException) "백업 파일을 쓸 권한이 없어요. 파일을 다시 골라 주세요" else "백업 파일에 쓰지 못했어요"
            settings.update { it.copy(backupError = reason) }
            false
        }
    }
}
