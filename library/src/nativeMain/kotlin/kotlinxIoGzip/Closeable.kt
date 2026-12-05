package kotlinxIoGzip

import kotlinx.io.IOException

interface Closeable {
  @Throws(IOException::class)
  fun close()
}