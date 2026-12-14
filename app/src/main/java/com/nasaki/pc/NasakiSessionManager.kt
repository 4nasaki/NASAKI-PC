package com.nasaki.pc

import android.content.Context
import java.io.File

enum class NasakiSessionState { STOPPED, PREPARING, ACTIVE }

data class NasakiSessionSnapshot(
    val state: NasakiSessionState,
    val sessionId: String?,
    val workspaceReady: Boolean,
    val startedAtMillis: Long?
)

object NasakiSessionManager {
    private const val PREFS = "nasaki_session"
    private const val KEY_ACTIVE = "active"
    private const val KEY_SESSION_ID = "session_id"
    private const val KEY_STARTED_AT = "started_at"

    @Synchronized
    fun start(context: Context): NasakiSessionSnapshot {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existingId = prefs.getString(KEY_SESSION_ID, null)
        val existingStart = prefs.getLong(KEY_STARTED_AT, 0L)

        if (prefs.getBoolean(KEY_ACTIVE, false) && existingId != null) {
            return NasakiSessionSnapshot(
                NasakiSessionState.ACTIVE,
                existingId,
                RuntimeEnvironment.prepareWorkspace(app),
                existingStart.takeIf { it > 0L }
            )
        }

        if (!RuntimeEnvironment.prepareWorkspace(app)) {
            return NasakiSessionSnapshot(NasakiSessionState.STOPPED, null, false, null)
        }

        val now = System.currentTimeMillis()
        val id = "NSK-$now"
        val logFile = File(app.filesDir, "nasaki-pc/logs/session.log")
        runCatching {
            logFile.parentFile?.mkdirs()
            logFile.appendText("$now session_started id=$id\n")
        }

        prefs.edit()
            .putBoolean(KEY_ACTIVE, true)
            .putString(KEY_SESSION_ID, id)
            .putLong(KEY_STARTED_AT, now)
            .apply()

        return NasakiSessionSnapshot(NasakiSessionState.ACTIVE, id, true, now)
    }

    @Synchronized
    fun stop(context: Context): NasakiSessionSnapshot {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = prefs.getString(KEY_SESSION_ID, null)
        val now = System.currentTimeMillis()
        runCatching {
            File(app.filesDir, "nasaki-pc/logs/session.log")
                .appendText("$now session_stopped id=${id ?: "unknown"}\n")
        }
        prefs.edit().putBoolean(KEY_ACTIVE, false).apply()
        return NasakiSessionSnapshot(NasakiSessionState.STOPPED, null, true, null)
    }

    fun inspect(context: Context): NasakiSessionSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val active = prefs.getBoolean(KEY_ACTIVE, false)
        val id = prefs.getString(KEY_SESSION_ID, null)
        val started = prefs.getLong(KEY_STARTED_AT, 0L).takeIf { it > 0L }
        return NasakiSessionSnapshot(
            if (active && id != null) NasakiSessionState.ACTIVE else NasakiSessionState.STOPPED,
            if (active) id else null,
            File(context.filesDir, "nasaki-pc").isDirectory,
            if (active) started else null
        )
    }
}
