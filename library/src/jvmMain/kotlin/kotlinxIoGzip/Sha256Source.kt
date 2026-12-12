package kotlinxIoGzip

import java.security.MessageDigest
import kotlinx.io.Source

actual class Sha256Source actual constructor(
    val source: Source
) {
    private val read = ByteArray(DEFAULT_BUFFER_SIZE)
    actual fun compute(): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        var readByte: Int
        while (source.exhausted().not()) {
            readByte = source.readAtMostTo(read, startIndex = 0, endIndex = read.size)
            digest.update(read, 0, readByte)
        }
        return digest.digest()
    }
}