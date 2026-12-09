package com.mobilerun.portal.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets

class HttpHardeningTest {

    @Test
    fun authTokenMatcher_acceptsOnlyExactToken() {
        assertTrue(AuthTokenMatcher.matches("abc-123", "abc-123"))
        assertFalse(AuthTokenMatcher.matches("abc-124", "abc-123"))
        assertFalse(AuthTokenMatcher.matches("abc-12", "abc-123"))
        assertFalse(AuthTokenMatcher.matches(null, "abc-123"))
        assertFalse(AuthTokenMatcher.matches("", "abc-123"))
        assertFalse(AuthTokenMatcher.matches("", ""))
        assertFalse(AuthTokenMatcher.matches("abc", null))
    }

    @Test
    fun readHttpLine_rejectsLineWithoutNewlinePastLimit() {
        val endless = ByteArray(MAX_HTTP_LINE_BYTES + 10) { 'a'.code.toByte() }
        try {
            readHttpLine(ByteArrayInputStream(endless))
            fail("Expected HttpLineTooLongException")
        } catch (e: HttpLineTooLongException) {
            assertTrue(e.message!!.contains("$MAX_HTTP_LINE_BYTES"))
        }
    }

    @Test
    fun readHttpLine_acceptsLineAtLimit() {
        val line = "a".repeat(MAX_HTTP_LINE_BYTES)
        val input = ByteArrayInputStream("$line\r\n".toByteArray(StandardCharsets.ISO_8859_1))
        assertEquals(line, readHttpLine(input))
    }

    @Test
    fun deadlineInputStream_readsBeforeDeadline_failsAfter() {
        var now = 0L
        val stream = DeadlineInputStream(
            input = ByteArrayInputStream("ab".toByteArray()),
            deadlineNanos = 1_000_000_000L,
            nanoTime = { now },
        )
        assertEquals('a'.code, stream.read())
        now = 2_000_000_000L
        try {
            stream.read()
            fail("Expected SocketTimeoutException")
        } catch (_: SocketTimeoutException) {
        }
    }

    @Test
    fun parseJsonPostParams_keepsNestedObjectsAndArrays() {
        val params = parseJsonPostParams(
            """{"rule":{"name":"r1","actions":[1,2]},"enabled":true,"count":3}""",
        )
        assertEquals("r1", params.optJSONObject("rule")?.optString("name"))
        assertEquals(2, params.optJSONObject("rule")?.optJSONArray("actions")?.length())
        assertTrue(params.getBoolean("enabled"))
        assertEquals(3, params.getInt("count"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseJsonPostParams_rejectsTopLevelNull() {
        parseJsonPostParams("""{"x":null}""")
    }
}
