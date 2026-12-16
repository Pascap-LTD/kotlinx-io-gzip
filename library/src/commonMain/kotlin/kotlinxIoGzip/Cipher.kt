package kotlinxIoGzip

interface Cipher {
    fun blockSize(): Int

    fun getOutputSize(inputLen: Int): Int

    fun update(content: ByteArray): ByteArray

    fun doFinal(): ByteArray

    fun doFinal(input: ByteArray): ByteArray
}