package com.nasaki.pc

object GraphicsProbe {
    private val loadFailure: String? = try {
        System.loadLibrary("nasaki_graphics_probe")
        null
    } catch (error: UnsatisfiedLinkError) {
        error.message ?: "Native Vulkan probe library could not be loaded."
    }

    @JvmStatic
    private external fun nativeInspect(): String

    fun inspect(): String {
        loadFailure?.let {
            return "{\"status\":\"NATIVE_LIBRARY_UNAVAILABLE\",\"detail\":\"$it\"}"
        }
        return try {
            nativeInspect()
        } catch (error: Throwable) {
            val detail = (error.message ?: error.javaClass.simpleName)
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
            "{\"status\":\"PROBE_FAILED\",\"detail\":\"$detail\"}"
        }
    }
}
