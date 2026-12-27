package com.appsync.app.net

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TransferHttpStreamsTest {
    @Test
    fun chunkedInputReadsMultipleChunksAndIgnoresExtensionsAndTrailers() {
        val wire = "3;name=value\\r\\nabc\\r\\n2\\r\\nde\\r\\n0\\r\\nX-Checksum: ok\\r\\n\\r\\n"
        val decoded = ChunkedInputStream(ByteArrayInputStream(wire.toByteArray(Charsets.US_ASCII)))

        assertArrayEquals("abcde".toByteArray(), decoded.readBytes())
        assertEquals(-1, decoded.read())
    }

    @Test
    fun chunkedInputRejectsNegativeAndMalformedChunkSizes() {
        assertThrows(IOException::class.java) {
            ChunkedInputStream(ByteArrayInputStream("-1\\r\\n".toByteArray())).read()
        }
        assertThrows(IOException::class.java) {
            ChunkedInputStream(ByteArrayInputStream("not-hex\\r\\n".toByteArray())).read()
        }
    }

    @Test
    fun chunkedInputRejectsInvalidTerminatorAndTruncatedBody() {
        assertThrows(IOException::class.java) {
            ChunkedInputStream(ByteArrayInputStream("1\\r\\naXX".toByteArray())).readBytes()
        }
        assertThrows(IOException::class.java) {
            ChunkedInputStream(ByteArrayInputStream("4\\r\\nab".toByteArray())).readBytes()
        }
    }

    @Test
    fun chunkedInputHonorsZeroLengthRead() {
        val input = ChunkedInputStream(ByteArrayInputStream("0\\r\\n\\r\\n".toByteArray()))
        assertEquals(0, input.read(ByteArray(4), 0, 0))
        assertEquals(-1, input.read())
    }

    @Test
    fun limitedInputDoesNotConsumeBytesBeyondDeclaredLength() {
        val input = LimitedInputStream(ByteArrayInputStream("bodyNEXT".toByteArray()), 4)
        assertArrayEquals("body".toByteArray(), input.readBytes())
        assertEquals(-1, input.read())
    }

    @Test
    fun limitedInputHonorsZeroLengthReadEvenWhenLimitIsZero() {
        val input = LimitedInputStream(ByteArrayInputStream(byteArrayOf(1)), 0)
        assertEquals(0, input.read(ByteArray(1), 0, 0))
        assertEquals(-1, input.read())
    }

    @Test
    fun maxBytesInputAllowsExactLimitAndRejectsTheNextByte() {
        val exact = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1, 2, 3)), 3)
        assertArrayEquals(byteArrayOf(1, 2, 3), exact.readBytes())

        val oversized = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)), 3)
        assertThrows(IOException::class.java) { oversized.readBytes() }
    }

    @Test
    fun maxBytesInputHonorsZeroLengthRead() {
        val input = MaxBytesInputStream(ByteArrayInputStream(byteArrayOf(1)), 1)
        assertEquals(0, input.read(ByteArray(1), 0, 0))
        assertEquals(1, input.read())
    }

    @Test
    fun chunkedOutputRoundTripsThroughChunkedInput() {
        val wire = ByteArrayOutputStream()
        val output = ChunkedOutputStream(wire)
        output.write("AppSync transfer".toByteArray())
        output.finish()

        assertEquals("AppSync transfer", ChunkedInputStream(ByteArrayInputStream(wire.toByteArray())).reader().readText())
    }
}
