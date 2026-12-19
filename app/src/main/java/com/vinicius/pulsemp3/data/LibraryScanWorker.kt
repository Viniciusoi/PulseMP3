package com.vinicius.pulsemp3.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class LibraryScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            val dao = PulseDatabase.getInstance(applicationContext).trackDao()
            MediaLibraryRepository(applicationContext, dao).scanAudioFiles()
            Result.success()
        } catch (_: SecurityException) {
            Result.failure()
        } catch (_: IllegalStateException) {
            Result.failure()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
