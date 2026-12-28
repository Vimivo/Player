package dev.vimivo.platform.android.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class ListingStreamTest {
    @Test
    fun exactLimitAllowsEndOfStream() {
        val stream = ListingStream("abcd".byteInputStream(), 4)
        assertEquals('a'.code, stream.read())
        assertEquals("bcd", stream.reader().readText())
    }

    @Test
    fun chunkedOrSingleByteReadsCannotExceedLimit() {
        val stream = ListingStream("abcde".byteInputStream(), 4)
        assertEquals(4, stream.read(ByteArray(4)))
        assertThrows(IOException::class.java) { stream.read() }
        assertThrows(IOException::class.java) { ListingStream("abcde".byteInputStream(), 4).readBytes() }
    }
}
