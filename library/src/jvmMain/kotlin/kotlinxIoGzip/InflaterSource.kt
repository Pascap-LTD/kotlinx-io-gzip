package kotlinxIoGzip

import java.util.zip.DataFormatException
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.RawSource
import kotlinx.io.Source
import kotlinx.io.buffered

actual class InflaterSource internal actual constructor(
    private val source: Source,
    private val inflater: Inflater,
) : RawSource {

    /**
     * When we call Inflater.setInput(), the inflater keeps our byte array until it needs input again.
     * This tracks how many bytes the inflater is currently holding on to.
     */
    private var bufferBytesHeldByInflater = 0
    private var closed = false
    private val inputScratch = ByteArray(DEFAULT_BUFFER_SIZE)
    private val outputScratch = ByteArray(DEFAULT_BUFFER_SIZE)

    actual constructor(source: RawSource, inflater: Inflater) : this(source.buffered(), inflater)

    @Throws(IOException::class)
    actual override fun readAtMostTo(sink: Buffer, byteCount: Long): Long {
        while (true) {
            val bytesInflated = readOrInflate(sink, byteCount)
            if (bytesInflated > 0) return bytesInflated
            if (inflater.finished() || inflater.needsDictionary()) return -1L
            if (source.exhausted()) throw kotlinx.io.EOFException("source exhausted prematurely")
        }
    }

    /**
     * Consume deflated bytes from the underlying source, and write any inflated bytes to [sink].
     * Returns the number of inflated bytes written to [sink]. This may return 0L, though it will
     * always consume 1 or more bytes from the underlying source if it is not exhausted.
     *
     * Use this instead of [read] when it is useful to consume the deflated stream even when doing so
     * doesn't yield inflated bytes.
     */
    @Throws(IOException::class)
    fun readOrInflate(sink: Buffer, byteCount: Long): Long {
        require(byteCount >= 0L) { "byteCount < 0: $byteCount" }
        check(!closed) { "closed" }
        if (byteCount == 0L) return 0L

        return try {
            val toRead = minOf(byteCount, outputScratch.size.toLong()).toInt()

            refill()

            val bytesInflated = inflater.inflate(outputScratch, 0, toRead)

            releaseBytesAfterInflate()

            if (bytesInflated > 0) {
                sink.write(outputScratch, startIndex = 0, endIndex = bytesInflated)
                bytesInflated.toLong()
            } else {
                0L
            }
        } catch (e: DataFormatException) {
            throw IOException(e)
        }
    }

    /**
     * Refills the inflater with compressed data if it needs input. (And only if it needs input).
     * Returns true if the inflater required input but the source was exhausted.
     */
    @Throws(IOException::class)
    fun refill(): Boolean {
        if (!inflater.needsInput()) return false

        // If there are no further bytes in the source, we cannot refill.
        if (source.exhausted()) return true

        // Copy buffered bytes from source into the scratch array for the inflater.
        // Do not advance `source` yet until `releaseBytesAfterInflate()` confirms consumption.
        val peekSource = source.peek()
        val bytesRead = peekSource.readAtMostTo(inputScratch, startIndex = 0, endIndex = inputScratch.size)
        if (bytesRead <= 0) return true

        bufferBytesHeldByInflater = bytesRead
        inflater.setInput(inputScratch, 0, bytesRead)
        return false
    }

    /** When the inflater has processed compressed data, remove it from the buffer.  */
    private fun releaseBytesAfterInflate() {
        if (bufferBytesHeldByInflater == 0) return
        val toRelease = bufferBytesHeldByInflater - inflater.remaining
        bufferBytesHeldByInflater -= toRelease
        source.skip(toRelease.toLong())
    }

    @Throws(IOException::class)
    actual override fun close() {
        if (closed) return
        inflater.end()
        closed = true
        source.close()
    }
}
