package kotlinxIoGzip

expect class Chacha20Cipher() {
    fun encrypt(key: ByteArray): Pair<Cipher, ByteArray>
    fun decrypt(key: ByteArray, iv: ByteArray): Cipher
}