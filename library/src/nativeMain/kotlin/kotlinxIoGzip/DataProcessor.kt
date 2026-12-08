/*
 * Copyright (C) 2024 Square, Inc.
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
package kotlinxIoGzip

import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.Sink
import kotlinx.io.Source

/**
 * Transform a stream of source bytes into a stream of target bytes, one segment at a time. The
 * relationship between input byte count and output byte count is arbitrary: a sequence of input
 * bytes may produce zero output bytes, or many segments of output bytes.
 *
 * To use:
 *
 *  1. Create an instance.
 *
 *  2. Populate [source] with input data. Set [sourcePos] and [sourceLimit] to a readable slice of
 *     this array.
 *
 *  3. Populate [target] with a destination for output data. Set [targetPos] and [targetLimit] to a
 *     writable slice of this array.
 *
 *  4. Call [process] to read input data from [source] and write output to [target]. This function
 *     advances [sourcePos] if input data was read and [targetPos] if compressed output was written.
 *     If the input array is exhausted (`sourcePos == sourceLimit`) or the output array is full
 *     (`targetPos == targetLimit`), make an adjustment and call [process] again.
 *
 *  5. Repeat steps 2 through 4 until the input data is completely exhausted.
 *
 *  6. Close the processor.
 *
 * See also, the [zlib manual](https://www.zlib.net/manual.html).
 */
internal abstract class DataProcessor : AutoCloseable {
    var source: ByteArray = byteArrayOf()
    var sourcePos: Int = 0
    var sourceLimit: Int = 0

    var target: ByteArray = byteArrayOf()
    var targetPos: Int = 0
    var targetLimit: Int = 0

    var closed: Boolean = false
        protected set

    /** True if the content is self-terminating and has reached the end of the stream. */
    var finished: Boolean = false
        internal set

    private val inputScratch = ByteArray(8192)
    private val outputScratch = ByteArray(8192)
    private var preparedSourceBytes = 0

    /**
     * Returns true if no further calls to [process] are required to complete the operation.
     * Otherwise, make space available in [target] and call this again.
     */
    @Throws(IOException::class)
    abstract fun process(): Boolean

    /** True if calling [process] may produce more output without more input. */
    private var callProcess = false

    /**
     * Consume [sourceExactByteCount] bytes from [source], writing any amount of output to [target].
     *
     * Note that 0 is a valid number of bytes to process, and this will cause flush and finish blocks
     * to be written. For such 0-byte writes [source] may be null.
     */
    @Throws(IOException::class)
    fun writeBytesFromSource(
        source: Buffer?,
        sourceExactByteCount: Long,
        target: Sink,
    ) {
        check(!closed) { "closed" }

        var byteCount = 0
        while (true) {
            val sourceHead = prepareSource(source, sourceExactByteCount - byteCount)
            prepareTarget(target)
            try {
                callProcess = !process()
            } finally {
                byteCount += updateSource(source, sourceHead)
                updateTarget(target)
            }

            // Keep going until we've consumed the required byte count.
            if (byteCount < sourceExactByteCount) continue

            // More output is available without consuming more input. Produce it.
            if (callProcess) continue

            break
        }
    }

    /**
     * Produce up to [targetMaxByteCount] bytes to target, reading any number of bytes from [source].
     *
     * @return the total number of bytes produced to [target], or -1L if no bytes were produced.
     */
    @Throws(IOException::class)
    fun readBytesToTarget(
        source: Source,
        targetMaxByteCount: Long,
        target: Buffer,
    ): Long {
        check(!closed) { "closed" }

        var byteCount = 0L
        while (true) {
            // Make sure we have input to process. This blocks reading the source.
            val sourceExhausted = when {
                !callProcess && byteCount == 0L -> finished || source.exhausted()
                else -> false
            }

            val sourceHead = prepareSource(source as Buffer?)
            prepareTarget(target, targetMaxByteCount - byteCount)
            try {
                callProcess = !process()
            } finally {
                updateSource(source, sourceHead)
                byteCount += updateTarget(target)
            }

            // Keep going until either we produce 1+ byte of output, or we exhaust the stream.
            if (!sourceExhausted && byteCount == 0L) continue

            // More output is available without consuming more input. Produce it.
            if (callProcess && byteCount < targetMaxByteCount) continue

            break
        }

        return when {
            byteCount > 0L -> byteCount
            else -> -1L
        }
    }

    /** Tell the processor to read up to [maxByteCount] bytes from the source's first segment. */
    private fun prepareSource(
        source: Buffer?,
        maxByteCount: Long = Long.MAX_VALUE,
    ): Boolean {
        if (maxByteCount == 0L || source == null || source.exhausted()) {
            sourcePos = 0
            sourceLimit = 0
            return false
        }

        val toProcess = minOf(maxByteCount, inputScratch.size.toLong()).toInt()
        val read = source.peek().readAtMostTo(inputScratch, startIndex = 0, endIndex = toProcess)
        if (read <= 0) {
            this.source = byteArrayOf()
            sourcePos = 0
            sourceLimit = 0
            preparedSourceBytes = 0
            return false
        }

        this.source = inputScratch
        sourcePos = 0
        sourceLimit = read
        preparedSourceBytes = read
        return true
    }

    /**
     * Track what was consumed from the source, if anything.
     *
     * Returns the number of consumed bytes.
     */
    private fun updateSource(
        source: Source?,
        sourcePrepared: Boolean,
    ): Int {
        if (!sourcePrepared) return 0

        val consumedByteCount = sourcePos
        if (consumedByteCount > 0 && source != null) {
            source.skip(consumedByteCount.toLong())
        }

        this.source = byteArrayOf()
        this.sourcePos = 0
        this.sourceLimit = 0

        return consumedByteCount
    }

    /** Tell the processor to write to the target's last segment. */
    private fun prepareTarget(
        target: Sink,
        maxByteCount: Long = Long.MAX_VALUE,
    ) {
        if (maxByteCount == 0L) {
            this.target = byteArrayOf()
            targetPos = 0
            targetLimit = 0
            return
        }

        val toWrite = minOf(maxByteCount, outputScratch.size.toLong()).toInt()
        this.target = outputScratch
        targetPos = 0
        targetLimit = toWrite
    }

    /**
     * Track what was produced on the target, if anything, and emit the bytes to the target stream.
     *
     * Returns the number of produced bytes.
     */
    private fun updateTarget(
        target: Sink
    ): Int {
        val producedByteCount = targetPos
        check(producedByteCount in 0..targetLimit) {
            "targetPos ($targetPos) out of bounds [0, $targetLimit]"
        }

        if (producedByteCount > 0) {
            target.write(outputScratch, startIndex = 0, endIndex = producedByteCount)
            target.flush()
        }

        this.target = byteArrayOf()
        this.targetPos = 0
        this.targetLimit = 0

        return producedByteCount
    }
}
