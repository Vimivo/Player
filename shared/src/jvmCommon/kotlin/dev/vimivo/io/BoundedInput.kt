package dev.vimivo.io

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Reads through EOF or the given byte limit on both Android and desktop. */
internal fun InputStream.readUpTo(limit: Int): ByteArray {
    require(limit >= 0)
    val buffer = ByteArray(minOf(limit, DEFAULT_BUFFER_SIZE))
    val bytes = ByteArrayOutputStream(buffer.size)
    while (bytes.size() < limit) {
        val count = read(buffer, 0, minOf(buffer.size, limit - bytes.size()))
        if (count < 0) break
        bytes.write(buffer, 0, count)
    }
    return bytes.toByteArray()
}
