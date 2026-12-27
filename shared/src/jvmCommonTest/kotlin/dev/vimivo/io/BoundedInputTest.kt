package dev.vimivo.io

import java.io.ByteArrayInputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class BoundedInputTest {
    @Test
    fun stopsAtTheLimitAndLeavesRemainingBytesAvailable() {
        val bytes = ByteArray(20_000) { it.toByte() }
        val input = ByteArrayInputStream(bytes)
        assertContentEquals(bytes.copyOf(9_000), input.readUpTo(9_000))
        assertEquals(bytes[9_000].toInt() and 0xff, input.read())
    }

    @Test
    fun handlesZeroLimitAndEarlyEndOfStream() {
        val input = byteArrayOf(1, 2).inputStream()
        assertContentEquals(byteArrayOf(), input.readUpTo(0))
        assertContentEquals(byteArrayOf(1, 2), input.readUpTo(10))
    }
}
