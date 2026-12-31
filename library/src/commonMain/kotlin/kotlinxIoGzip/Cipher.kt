package kotlinxIoGzip

interface Cipher {
    fun getBlockSize(): Int

    fun getOutputSize(inputLen: Int): Int

    fun update(content: ByteArray): ByteArray

    fun update(content: ByteArray, start: Int, end: Int): ByteArray

    fun doFinal(): ByteArray

    fun doFinal(input: ByteArray): ByteArray
}
