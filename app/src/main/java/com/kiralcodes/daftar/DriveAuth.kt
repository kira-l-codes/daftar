package com.kiralcodes.daftar

import android.app.PendingIntent
import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class AuthResult {
    data class Token(val token: String) : AuthResult()
    data class Consent(val pending: PendingIntent) : AuthResult()
    data class Failed(val message: String) : AuthResult()
}

/** Asks Google for a short-lived Drive token. The first time it needs the user's yes; after that it answers quietly. */
object DriveAuth {
    fun request(): AuthorizationRequest =
        AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(DriveLogic.SCOPE), Scope("email"))).build()

    fun toResult(r: AuthorizationResult): AuthResult {
        val pending = r.pendingIntent
        val token = r.accessToken
        return when {
            r.hasResolution() && pending != null -> AuthResult.Consent(pending)
            token != null -> AuthResult.Token(token)
            else -> AuthResult.Failed("تعذّر ربط Google Drive")
        }
    }

    /** For the background worker: blocks until Google answers. */
    fun quiet(context: Context): AuthResult =
        toResult(Tasks.await(Identity.getAuthorizationClient(context).authorize(request())))
}

/** The daily backup. Runs about once a day when the phone has internet, even if the app is closed. */
class BackupWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val app = applicationContext
        if (!Store.driveConnected(app)) return Result.success()
        val data = Store.load(app)
        if (data.people.isEmpty() && data.entries.isEmpty() && data.accounts.isEmpty() && data.txs.isEmpty()) return Result.success()
        val auth = try { DriveAuth.quiet(app) } catch (e: Exception) { return again() }
        val token = when (auth) {
            is AuthResult.Token -> auth.token
            is AuthResult.Consent -> { needsReconnect(app); return Result.success() }
            is AuthResult.Failed -> return again()
        }
        return try {
            val now = System.currentTimeMillis()
            val pack = packForDrive(app, data)
            DriveApi.uploadAndPrune(token, CopyKind.AUTO, pack.first, pack.second, now)
            Store.setDriveLastMs(app, now)
            Store.setDriveReconnect(app, false)
            val today = java.time.LocalDate.now()
            Notifier.evaluate(app, data, today, listOf(Notify.backupDone(today)), scan = false)
            Result.success()
        } catch (e: DriveApi.DriveException) {
            if (e.code == 401 || e.code == 403) { needsReconnect(app); Result.success() } else again()
        } catch (e: IOException) {
            again()
        }
    }

    private fun needsReconnect(app: Context) {
        val already = Store.driveReconnect(app)
        Store.setDriveReconnect(app, true)
        if (already) return // told once; the settings page keeps showing it
        val today = java.time.LocalDate.now()
        Notifier.evaluate(app, Store.load(app), today, listOf(Notify.backupFailed(today, true)), scan = false)
    }

    /** Retries with Android's back-off; from the third failed try on, the user is told once a day. */
    private fun again(): Result {
        if (runAttemptCount >= 2) {
            val today = java.time.LocalDate.now()
            Notifier.evaluate(applicationContext, Store.load(applicationContext), today, listOf(Notify.backupFailed(today, false)), scan = false)
        }
        return Result.retry()
    }
}

object BackupScheduler {
    private const val NAME = "daftar-drive-daily"

    fun enable(context: Context) {
        val request = PeriodicWorkRequest.Builder(BackupWorker::class.java, 24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun disable(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(NAME)
    }
}
