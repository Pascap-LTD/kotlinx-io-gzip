package kotlinxIoGzip

import java.security.NoSuchAlgorithmException
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

actual class Chacha20Cipher {

    private val cipher = try {
        Cipher.getInstance("ChaCha20/Poly1305/NoPadding")
    } catch (_ : NoSuchAlgorithmException) {
        Cipher.getInstance("ChaCha20-Poly1305/None/NoPadding")
    }

    actual fun encrypt(key: ByteArray): Pair<Cipher, ByteArray> {
        val secret = SecretKeySpec(key, "Chacha20")
        cipher.init(Cipher.ENCRYPT_MODE, secret)
        return cipher to cipher.iv
    }

    actual fun decrypt(key: ByteArray, iv: ByteArray): Cipher {
        val secret = SecretKeySpec(key, "Chacha20")
        cipher.init(Cipher.DECRYPT_MODE, secret, IvParameterSpec(iv))
        return cipher
    }
}
