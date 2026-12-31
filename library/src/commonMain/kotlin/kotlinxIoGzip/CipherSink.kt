package kotlinxIoGzip

import kotlin.math.min
import kotlinx.io.Buffer
import kotlinx.io.RawSink
import kotlinx.io.Sink
import kotlinx.io.buffered
import kotlinx.io.readByteArray

class CipherSink(
    private val sink: Sink,
    val cipher: Cipher
) : RawSink {
    private val blockSize = cipher.getBlockSize()
    private var closed = false

    companion object {
        private const val MAX_SEGMENT_SIZE = 8192
    }

    override fun write(source: Buffer, byteCount: Long) {
        checkOffsetAndCount(source.size, 0, byteCount)
        check(!closed) { "closed" }

        var remaining = byteCount
        while (remaining > 0L) {
            remaining -= update(source, remaining)
        }
    }

    private fun update(source: Buffer, remaining: Long): Int {
        var size = minOf(remaining, MAX_SEGMENT_SIZE.toLong()).toInt()

        var outputSize = cipher.getOutputSize(size)
        while (outputSize > MAX_SEGMENT_SIZE) {
            if (size <= blockSize) {
                // Bug: For AES-GCM on Android `update` method never outputs any data
                // As a consequence, `getOutputSize` just keeps increasing indefinitely after each update
                // When that happens, the fallback is to perform the update operation without using a pre-allocated segment
                val read = min(Int.MAX_VALUE.toLong(), remaining).toInt()
                sink.write(cipher.update(source.readByteArray(read)))
                return read
            }
            size -= blockSize
            outputSize = cipher.getOutputSize(size)
        }

        sink.write(cipher.update(source.readByteArray(size)))

        return size
    }

    override fun flush() = sink.flush()

    override fun close() {
        if (closed) return
        closed = true

        var thrown = doFinal()

        try {
            sink.close()
        } catch (e: Throwable) {
            if (thrown == null) thrown = e
        }

        if (thrown != null) throw thrown
    }

    private fun doFinal(): Throwable? {
        val outputSize = cipher.getOutputSize(0)
        if (outputSize == 0) return null

        return try {
            sink.write(cipher.doFinal())
            null
        } catch (t: Throwable) {
            t
        }
    }
}

inline fun RawSink.cipher(cipher: Cipher) = CipherSink(this.buffered(), cipher)
inline fun Sink.cipher(cipher: Cipher) = CipherSink(this, cipher)

inline fun RawSink.chacha20Encryt(key: ByteArray): CipherSink {
    val cipher = Chacha20Cipher()
    val [chachaCipher, Iv] = cipher.encrypt(key)
    val buff = this.buffered()
    buff.write(Iv)
    return CipherSink(buff, chachaCipher)
}