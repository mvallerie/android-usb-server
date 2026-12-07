// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.jtmelhorn.usbipbridge

import java.io.IOException

/**
 * JNI surface of the Rust core (`core/src/jni_bridge.rs`).
 *
 * The handle is an owned native pointer: callers must not call [status] concurrently with or after
 * [stop] for the same handle. [BridgeService] guarantees this by making every call on its single
 * worker thread.
 */
object NativeBridge {
    init {
        System.loadLibrary("usbipcore")
    }

    /**
     * Starts the USB/IP server on [port]; throws [IOException] with a readable message on failure.
     *
     * With [returnOnDetach] the caller must not claim the interfaces: the core claims them when a
     * PC attaches and gives them back to Android when it detaches, or [lostDelaySec] seconds after
     * the connection is lost (0 = keep them until the next detach).
     */
    @Throws(IOException::class)
    external fun nativeStart(
        fd: Int,
        rawDescriptors: ByteArray,
        busNum: Int,
        devNum: Int,
        path: String,
        port: Int,
        allowedClient: String?,
        verbose: Boolean,
        returnOnDetach: Boolean,
        lostDelaySec: Int,
    ): Long

    /** Stops the server, cancels in-flight transfers and waits for them (bounded, about 1 s). */
    external fun nativeStop(handle: Long)

    /** JSON status snapshot (see `core/src/stats.rs` for field definitions). */
    external fun nativeStatus(handle: Long): String

    external fun nativeVersion(): String

    /** USB port reset of the device behind [fd]; it re-enumerates. Returns 0 or a negative errno. */
    external fun nativeResetDevice(fd: Int): Int
}
