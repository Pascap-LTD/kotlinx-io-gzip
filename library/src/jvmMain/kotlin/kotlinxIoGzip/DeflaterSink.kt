/*
 * Copyright (C) 2014 Square, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
@file:Suppress("NOTHING_TO_INLINE") // Aliases to public API.

package kotlinxIoGzip

import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.RawSink
import kotlinx.io.Sink
import kotlinx.io.buffered

actual class DeflaterSink internal actual constructor(
    private val sink: Sink,
    private val deflater: Deflater,
) : RawSink {

    actual constructor(sink: RawSink, deflater: Deflater) : this(sink.buffered(), deflater)

    private var closed = false

    @Throws(IOException::class)
    actual override fun write(source: Buffer, byteCount: Long) {
        checkOffsetAndCount(source.size, 0, byteCount)

        val copy = ByteArray(DEFAULT_BUFFER_SIZE)
        var remaining = byteCount
        while (remaining > 0L) {
            val toRead = minOf(remaining.toInt(), copy.size)
            val read = source.readAtMostTo(copy, startIndex = 0, endIndex = toRead)
            check(read > 0) { "Unexpected end of source before deflating $byteCount bytes" }

            deflater.setInput(copy, 0, read)

            // Deflate those bytes into sink.
            deflate(false)

            remaining -= read.toLong()
        }

        // Deflater still holds a reference to the most recent segment's byte array. That can cause
        // problems in JNI, so clear it now. https://github.com/lysine-dev/okio/issues/1608
        deflater.setInput(ByteArray(0), 0, 0)
    }

    private fun deflate(
        syncFlush: Boolean,
        outputScratch: ByteArray = ByteArray(DEFAULT_BUFFER_SIZE),
    ) {
        while (true) {
            // The 4-parameter overload of deflate() was added in Java 1.7 and is
            // available on Android since API 9 (Android 2.3).
            val deflated = try {
                if (syncFlush) {
                    deflater.deflate(outputScratch, 0, outputScratch.size, Deflater.SYNC_FLUSH)
                } else {
                    deflater.deflate(outputScratch, 0, outputScratch.size)
                }
            } catch (ise: IllegalStateException) {
                // Java 25+ documented behavior.
                throw IOException("Deflater already closed", ise)
            } catch (npe: NullPointerException) {
                // Java 24 and earlier undocumented behavior.
                throw IOException("Deflater already closed", npe)
            }

            if (deflated > 0) {
                sink.write(outputScratch, startIndex = 0, endIndex = deflated)
                sink.flush()
            } else if (deflater.needsInput()) {
                return
            }
        }
    }

    @Throws(IOException::class)
    actual override fun flush() {
        deflate(true)
        sink.flush()
    }

    internal actual fun finishDeflate() {
        deflater.finish()
        deflate(false)
    }

    @Throws(IOException::class)
    actual override fun close() {
        if (closed) return

        // Emit deflated data to the underlying sink. If this fails, we still need
        // to close the deflater and the sink; otherwise we risk leaking resources.
        var thrown: Throwable? = null
        try {
            finishDeflate()
        } catch (e: Throwable) {
            thrown = e
        }

        try {
            deflater.end()
        } catch (e: Throwable) {
            if (thrown == null) thrown = e
        }

        try {
            sink.close()
        } catch (e: Throwable) {
            if (thrown == null) thrown = e
        }

        closed = true

        if (thrown != null) throw thrown
    }

    override fun toString() = "DeflaterSink($sink)"
}
