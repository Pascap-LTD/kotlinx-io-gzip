package kotlinxIoGzip

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.io.Buffer
import kotlinx.io.Sink
import kotlinx.io.Source
import kotlinx.io.buffered
import kotlinx.io.writeString

class Sha256Test {
    @Test
    fun sha256() {
        val data = Buffer()
        (data as Sink).buffered().use {
            it.writeString("Hi!")
        }
        assertEquals(
            "ca51ce1fb15acc6d69b8a5700256172fcc507e02073e6f19592e341bd6508ab8",
            (data as Source).buffered().sha256().toHexString()
        )
    }

    @Test
    fun sha256LongData() {
        val data = Buffer()
        (data as Sink).buffered().use {
            it.writeString("Hi!")
            it.write("f".repeat(8192 * 10).encodeToByteArray())
        }
        assertEquals(
            "8b5942302a00409f70f4a635c87f4664c8a95a970eb55d4df2e80e282f237bea",
            (data as Source).buffered().sha256().toHexString()
        )
    }
}