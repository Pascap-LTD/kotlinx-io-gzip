package kotlinxIoGzip

actual class Chacha20Cipher {
    actual fun encrypt(key: ByteArray): Pair<Cipher, ByteArray> {
        return ChachaCipher to byteArrayOf()
    }

    actual fun decrypt(key: ByteArray, iv: ByteArray): Cipher {
        return ChachaCipher
    }
}

object ChachaCipher: Cipher {
    override fun getBlockSize(): Int {
        TODO("Not yet implemented")
    }

    override fun getOutputSize(inputLen: Int): Int {
        TODO("Not yet implemented")
    }

    override fun update(content: ByteArray): ByteArray {
        TODO("Not yet implemented")
    }

    override fun update(content: ByteArray, start: Int, end: Int): ByteArray {
        TODO("Not yet implemented")
    }

    override fun doFinal(): ByteArray {
        TODO("Not yet implemented")
    }

    override fun doFinal(input: ByteArray): ByteArray {
        TODO("Not yet implemented")
    }

}
