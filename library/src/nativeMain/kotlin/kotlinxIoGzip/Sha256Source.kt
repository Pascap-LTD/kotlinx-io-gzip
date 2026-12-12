package kotlinxIoGzip

import kotlinx.io.Source
import kotlinxIoGzip.internal.Sha256

actual class Sha256Source actual constructor(
    val source: Source
) {
    private val read = ByteArray(8192)
    actual fun compute(): ByteArray {
        val digest = Sha256()
        var readByte: Int
        while (source.exhausted().not()) {
            readByte = source.readAtMostTo(read, startIndex = 0, endIndex = read.size)
            digest.update(read, 0, readByte)
        }
        return digest.digest()
    }
}