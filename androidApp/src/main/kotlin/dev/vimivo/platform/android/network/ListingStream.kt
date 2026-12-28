package dev.vimivo.platform.android.network

import java.io.IOException
import java.io.InputStream

internal const val MAX_LISTING_ENTRIES = 10_000
internal const val LISTING_TOO_LARGE = "This WebDAV listing is too large. Choose a smaller folder."
private const val MAX_LISTING_BYTES = 8 * 1024 * 1024

/** Bound the decoded XML, including chunked responses with no Content-Length. The caller owns the stream. */
internal class ListingStream(
    private val source: InputStream,
    private var remaining: Int = MAX_LISTING_BYTES,
) : InputStream() {
    override fun read(): Int = source.read().also { if (it >= 0) consume(1) }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        source.read(buffer, offset, minOf(length, remaining + 1)).also { if (it > 0) consume(it) }

    private fun consume(count: Int) {
        if (count > remaining) throw IOException(LISTING_TOO_LARGE)
        remaining -= count
    }
}
