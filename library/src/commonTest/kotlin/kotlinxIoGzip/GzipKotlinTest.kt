/*
 * Copyright (C) 2018 Square, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package kotlinxIoGzip

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.io.Buffer
import kotlinx.io.Sink
import kotlinx.io.Source
import kotlinx.io.buffered
import kotlinx.io.readByteArray
import kotlinx.io.readString
import kotlinx.io.writeShortLe
import kotlinx.io.writeString

class GzipKotlinTest {
    @Test
    fun sink() {
        val data = Buffer()
        (data as Sink).gzip().buffered().use {
            it.writeString("Hi!")
        }
        assertEquals("1f8b0800000000000000f3c8540400dac59e7903000000", data.readByteArray().toHexString())
    }

    @Test
    fun source() {
        val buffer = Buffer().apply {
            write("1f8b0800000000000000f3c8540400dac59e7903000000".hexToByteArray())
        }

        (buffer as Source).gzip().buffered().use {
            assertEquals("Hi!", it.readString())

        }

    }

    @Test
    fun extraLongXlen() {
        val xlen = 0xffff
        val buffer = Buffer().apply {
            write("1f8b0804000000000000".hexToByteArray())
            writeShortLe(xlen.toShort())
            write(ByteArray(xlen))
            write("f3c8540400dac59e7903000000".hexToByteArray())
        }
        println("coucou $buffer")
        (buffer as Source).gzip().buffered().use {
            assertEquals("Hi!", it.readString())
        }
    }
}
