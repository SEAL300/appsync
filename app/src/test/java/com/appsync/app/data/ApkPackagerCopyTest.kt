package com.appsync.app.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ApkPackagerCopyTest {
    @Test
    fun copyStopsAtNextBufferBoundaryWhenJobIsCancelled() {
        val job = Job()
        val input = ByteArrayInputStream(ByteArray(ApkPackager.BUFFER_SIZE * 3) { 7 })
        val output = ByteArrayOutputStream()
        var progressCallbacks = 0

        assertThrows(CancellationException::class.java) {
            ApkPackager.copy(input, output, job) {
                progressCallbacks++
                job.cancel()
            }
        }

        assertEquals(ApkPackager.BUFFER_SIZE, output.size())
        assertEquals(1, progressCallbacks)
    }

    @Test
    fun copyReportsExactBytesForSuccessfulTransfer() {
        val payload = ByteArray(ApkPackager.BUFFER_SIZE + 37) { (it % 251).toByte() }
        val output = ByteArrayOutputStream()
        var reported = 0L

        val copied = ApkPackager.copy(ByteArrayInputStream(payload), output, null) { reported += it }

        assertEquals(payload.size.toLong(), copied)
        assertEquals(payload.size.toLong(), reported)
        org.junit.Assert.assertArrayEquals(payload, output.toByteArray())
    }
}
