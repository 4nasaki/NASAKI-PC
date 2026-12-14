package com.nasaki.pc

import android.content.Context
import java.io.File

/**
 * Boundary between the Android UI and a real local Windows compatibility runtime.
 * The current implementation deliberately reports unavailable until verified,
 * device-compatible Wine/Box64/graphics binaries are installed.
 */
interface RuntimeEngine {
    fun inspect(context: Context): RuntimeEngineStatus
    fun launch(context: Context, profile: GameLaunchProfile): RuntimeLaunchResult
}

data class GameLaunchProfile(
    val executable: File,
    val workingDirectory: File,
    val arguments: List<String> = emptyList(),
    val environment: Map<String, String> = emptyMap()
)

data class RuntimeEngineStatus(
    val available: Boolean,
    val engineName: String,
    val detail: String
)

data class RuntimeLaunchResult(
    val started: Boolean,
    val message: String
)

/** Safe default: no process starts until a verified runtime is integrated. */
object UnavailableRuntimeEngine : RuntimeEngine {
    override fun inspect(context: Context) = RuntimeEngineStatus(
        available = false,
        engineName = "Wine + Box64",
        detail = "Runtime binaries and Android integration are not installed."
    )

    override fun launch(context: Context, profile: GameLaunchProfile) = RuntimeLaunchResult(
        started = false,
        message = "Cannot launch: the local Wine/Box64 runtime is not installed."
    )
}

object RuntimeEngineProvider {
    fun current(): RuntimeEngine = UnavailableRuntimeEngine
}