package kotlinxIoGzip

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlinx.io.Buffer
import kotlinx.io.Sink
import kotlinx.io.Source
import kotlinx.io.buffered
import kotlinx.io.readByteArray
import kotlinx.io.readString
import kotlinx.io.writeString

class Chacha20Test {
    @Test
    fun endToEnd() {
        val key = "89074211a6a0238ceb7ed28bbc4d3c6396da43c2ef95dc96cbee61f5d1db662a".hexToByteArray()
        val data = Buffer()
        (data as Sink).chacha20Encryt(key).buffered().use {
            it.writeString("Hi!")
        }
        assertEquals("Hi!", data.chacha20Decrypt(key).buffered().readString())
    }

    @Test
    fun testNonceRandom() {
        val key = "42424211a6a0238ceb7ed28bbc4d3c6396da43c2ef95dc96cbee61f5d1db662a".hexToByteArray()
        val data1 = Buffer()
        (data1 as Sink).chacha20Encryt(key).buffered().use {
            it.writeString("Hi!")
        }

        val data2 = Buffer()
        (data2 as Sink).chacha20Encryt(key).buffered().use {
            it.writeString("Hi!")
        }

        assertNotEquals((data1 as Source).buffered().readByteArray(12), (data2 as Source).buffered().readByteArray(12))
    }
}