package kotlinxIoGzip

import kotlinx.io.Buffer
import kotlinx.io.RawSource
import kotlinx.io.Source
import kotlinx.io.buffered
import kotlinx.io.readByteArray

class CipherSource(
    private val source: Source,
    val cipher: Cipher
) : RawSource {

    private val blockSize = cipher.getBlockSize()
    private val buffer = Buffer()
    private var final = false
    private var closed = false
    private val buf = ByteArray(MAX_SEGMENT_SIZE)

    companion object {
        private const val MAX_SEGMENT_SIZE = 8192
    }

    override fun readAtMostTo(sink: Buffer, byteCount: Long): Long {
        require(byteCount >= 0L) { "byteCount < 0: $byteCount" }
        check(!closed) { "closed" }
        if (byteCount == 0L) return 0L

        refill()

        return buffer.readAtMostTo(sink, byteCount)
    }

    private fun refill() {
        while (buffer.size == 0L && !final) {
            if (source.exhausted()) {
                final = true
                doFinal()
                break
            } else {
                update()
            }
        }
    }

    private fun update() {
        var size = MAX_SEGMENT_SIZE
        var outputSize = cipher.getOutputSize(MAX_SEGMENT_SIZE)
        while (outputSize > MAX_SEGMENT_SIZE) {
            if (size <= blockSize) {
                // Bug: For AES-GCM on Android `update` method never outputs any data
                // As a consequence, `getOutputSize` just keeps increasing indefinitely after each update
                // When that happens, the fallback is to break the streaming implementation and just cipher the rest of the data all at once
                final = true
                buffer.write(cipher.doFinal(source.readByteArray()))
                return
            }
            size -= blockSize
            outputSize = cipher.getOutputSize(size)
        }

        val read = source.readAtMostTo(buf, 0, size)
        buffer.write(cipher.update(buf, 0, read))
    }

    private fun doFinal() {
        val outputSize = cipher.getOutputSize(0)
        if (outputSize == 0) return

        buffer.write(cipher.doFinal())
    }

    override fun close() {
        closed = true
        source.close()
    }

}

inline fun RawSource.cipher(cipher: Cipher) = CipherSource(this.buffered(), cipher)
inline fun Source.cipher(cipher: Cipher) = CipherSource(this, cipher)

inline fun RawSource.chacha20Decrypt(key: ByteArray): CipherSource {
    val chacha20Cipher = Chacha20Cipher()
    val buf = this.buffered()
    val iv = buf.readByteArray(12)
    println("coucou read ${iv.size}")
    val cipher = chacha20Cipher.decrypt(key, iv)
    return CipherSource(buf, cipher)
}