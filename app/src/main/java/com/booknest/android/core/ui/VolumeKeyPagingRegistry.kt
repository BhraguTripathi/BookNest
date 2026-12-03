package com.booknest.android.core.ui

/**
 * Lightweight active-reader hook allowing [com.booknest.android.MainActivity] to route hardware
 * Volume Up / Volume Down key presses into soft page turns only while a paged book reader is
 * visible on screen and the user has Volume-Key Page Turning enabled.
 */
object VolumeKeyPagingRegistry {
    data class Listener(
        val onPreviousPage: () -> Boolean,
        val onNextPage: () -> Boolean
    )

    @Volatile
    var activeListener: Listener? = null
}
