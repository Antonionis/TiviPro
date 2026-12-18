package com.tivipro.data.gdrive

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class DriveBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val authManager = DriveAuthManager(applicationContext)
        if (!authManager.isLoggedIn()) return Result.success()

        val repository = DriveRepository(applicationContext)
        val dataRepository = com.tivipro.data.repository.DataRepositoryImpl.getInstance(applicationContext)

        val jsonStr = dataRepository.exportBackupToJson()
        return when (repository.uploadBackup(jsonStr)) {
            is DriveResult.Success -> Result.success()
            is DriveResult.Error -> Result.retry()
        }
    }
}
