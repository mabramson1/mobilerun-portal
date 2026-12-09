package com.mobilerun.portal.service

import java.io.FilterInputStream
import java.io.InputStream
import java.net.Socket
import java.net.SocketTimeoutException

/**
 * Reads from [input] until an absolute deadline, then fails every read.
 *
 * A per-read socket timeout alone lets a client trickle one byte just under the
 * timeout forever and pin a handler thread. When [socket] is given, its read
 * timeout is also shortened so a blocked read wakes up at the deadline.
 * The stream does no buffering, so the caller may keep reading the same
 * underlying stream directly once the deadline no longer applies.
 */
internal class DeadlineInputStream(
    input: InputStream,
    private val deadlineNanos: Long,
    private val socket: Socket? = null,
    private val nanoTime: () -> Long = System::nanoTime,
) : FilterInputStream(input) {

    override fun read(): Int {
        beforeRead()
        return super.read()
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        beforeRead()
        return super.read(b, off, len)
    }

    private fun beforeRead() {
        val remainingMs = (deadlineNanos - nanoTime()) / 1_000_000L
        if (remainingMs <= 0L) {
            throw SocketTimeoutException("Deadline passed before request headers were read")
        }
        val sock = socket ?: return
        val current = sock.soTimeout
        val wanted = remainingMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        if (current == 0 || wanted < current) {
            sock.soTimeout = wanted
        }
    }
}
