package com.mohamed.salih.nileshare.ui

/**
 * Launching a system screen can throw when the ROM has no activity for the
 * intent (some MIUI builds ship without DocumentsUI). That must show a message
 * instead of killing the app.
 */
internal fun safeLaunch(onError: (String) -> Unit, block: () -> Unit) {
    try {
        block()
    } catch (e: Exception) {
        onError(e.javaClass.simpleName)
    }
}
