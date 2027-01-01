package com.appsync.app.data

import android.os.SystemClock
import com.appsync.app.model.TransferProgress
import com.appsync.app.model.TransferState

/**
 * Turns raw byte counts into throttled [TransferProgress] updates (max ~10 per second),
 * so the UI is never flooded while big files are copied.
 *
 * It also lets the user pause and cancel: the copy loops call [add] for every chunk, so [add]
 * simply waits while [isPaused] is true and throws (via [checkCancelled]) when the transfer was cancelled.
 */
class ProgressTracker(
    private val base: TransferProgress,
    private val isPaused: () -> Boolean = { false },
    private val checkCancelled: () -> Unit = {},
    private val sink: (TransferProgress) -> Unit
) {
    private val total = base.totalBytes.coerceAtLeast(1L)
    private var done = 0L
    private var lastEmit = 0L
    private val startedAt = SystemClock.elapsedRealtime()
    private var pausedTotalMs = 0L

    fun start() = sink(base.copy(totalBytes = total, state = TransferState.RUNNING))

    fun add(delta: Long) {
        checkCancelled()
        if (isPaused()) waitWhilePaused()
        done += delta
        val now = SystemClock.elapsedRealtime()
        if (now - lastEmit >= EMIT_INTERVAL_MS) {
            lastEmit = now
            emit(TransferState.RUNNING)
        }
    }

    private fun waitWhilePaused() {
        val pauseStartedAt = SystemClock.elapsedRealtime()
        emit(TransferState.PAUSED)
        try {
            while (isPaused()) {
                checkCancelled()
                try {
                    Thread.sleep(PAUSE_POLL_MS)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    checkCancelled()
                    break
                }
            }
        } finally {
            pausedTotalMs += (SystemClock.elapsedRealtime() - pauseStartedAt).coerceAtLeast(0L)
        }
        emit(TransferState.RUNNING)
    }

    private fun emit(state: TransferState) {
        val elapsedMs = (SystemClock.elapsedRealtime() - startedAt - pausedTotalMs).coerceAtLeast(1L)
        val speed = if (elapsedMs > 0) done * 1000L / elapsedMs else 0L
        val remaining = (total - done).coerceAtLeast(0L)
        val eta = if (speed > 0L) remaining / speed else null
        sink(base.copy(
            bytesDone = done.coerceAtMost(total), totalBytes = total, state = state,
            speedBytesPerSecond = speed, etaSeconds = eta
        ))
    }

    fun finish(filePath: String? = null) =
        sink(base.copy(bytesDone = total, totalBytes = total, state = TransferState.DONE, filePath = filePath,
            speedBytesPerSecond = 0L, etaSeconds = 0L))

    fun fail(message: String) =
        sink(base.copy(bytesDone = done.coerceAtMost(total), totalBytes = total, state = TransferState.FAILED, error = message))

    private companion object {
        const val EMIT_INTERVAL_MS = 100L
        const val PAUSE_POLL_MS = 100L
    }
}
