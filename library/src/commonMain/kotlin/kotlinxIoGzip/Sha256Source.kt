package kotlinxIoGzip

import kotlinx.io.Source

expect class Sha256Source(source: Source) {

    fun compute(): ByteArray
}

inline fun Source.sha256() = Sha256Source(this).compute()