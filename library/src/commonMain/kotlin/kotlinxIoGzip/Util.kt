package kotlinxIoGzip

internal fun checkOffsetAndCount(size: Long, offset: Long, byteCount: Long) {
    if (offset or byteCount < 0 || offset > size || size - offset < byteCount) {
        throw Exception("size=$size offset=$offset byteCount=$byteCount") // TODO specific exception
    }
}