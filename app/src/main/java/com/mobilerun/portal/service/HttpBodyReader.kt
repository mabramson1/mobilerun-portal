package com.mobilerun.portal.service

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import org.json.JSONObject

internal const val MAX_HTTP_POST_BODY_BYTES = 1_048_576
internal const val MAX_HTTP_FILE_UPLOAD_POST_BODY_BYTES = 24 * 1024 * 1024

/** Longest request or header line accepted before the request is rejected. */
internal const val MAX_HTTP_LINE_BYTES = 8 * 1024

/** Most header lines accepted in one request. */
internal const val MAX_HTTP_HEADER_LINES = 100

/** Thrown when a request line or header line exceeds [MAX_HTTP_LINE_BYTES]. */
internal class HttpLineTooLongException(message: String) : IOException(message)

internal class HttpPayloadTooLargeException(message: String) : IllegalArgumentException(message)

internal fun maxHttpPostBodyBytesForPath(path: String): Int {
    val normalizedPath = path.substringBefore("?").removePrefix("/").removePrefix("action/")
    return if (normalizedPath == "files/upload") {
        MAX_HTTP_FILE_UPLOAD_POST_BODY_BYTES
    } else {
        MAX_HTTP_POST_BODY_BYTES
    }
}

internal fun parseHttpContentLength(
    value: String,
    maxBodyBytes: Int = MAX_HTTP_POST_BODY_BYTES,
): Int {
    val contentLength = value.trim().toLongOrNull()
        ?: throw IllegalArgumentException("Invalid Content-Length")
    if (contentLength < 0) {
        throw IllegalArgumentException("Invalid Content-Length")
    }
    if (contentLength > maxBodyBytes) {
        throw HttpPayloadTooLargeException("HTTP POST body too large: $contentLength bytes")
    }
    return contentLength.toInt()
}

internal fun httpReasonPhrase(code: Int): String = when (code) {
    400 -> "Bad Request"
    401 -> "Unauthorized"
    405 -> "Method Not Allowed"
    408 -> "Request Timeout"
    431 -> "Request Header Fields Too Large"
    413 -> "Payload Too Large"
    503 -> "Service Unavailable"
    else -> "Error"
}

internal fun readHttpLine(
    inputStream: InputStream,
    maxLineBytes: Int = MAX_HTTP_LINE_BYTES,
): String? {
    val buffer = ByteArrayOutputStream()
    while (true) {
        val byte = inputStream.read()
        if (byte == -1) {
            return if (buffer.size() == 0) null else buffer.toString(StandardCharsets.ISO_8859_1.name())
        }
        if (byte == '\n'.code) {
            return buffer.toString(StandardCharsets.ISO_8859_1.name())
        }
        if (byte != '\r'.code) {
            // Unauthenticated clients reach this before the token check, so a
            // line with no newline must not grow without bound.
            if (buffer.size() >= maxLineBytes) {
                throw HttpLineTooLongException("HTTP line exceeds $maxLineBytes bytes")
            }
            buffer.write(byte)
        }
    }
}

internal fun readHttpRequestBody(
    inputStream: InputStream,
    contentLength: Int,
    maxBodyBytes: Int = MAX_HTTP_POST_BODY_BYTES,
): String {
    if (contentLength <= 0) return ""
    if (contentLength > maxBodyBytes) {
        throw HttpPayloadTooLargeException("HTTP POST body too large: $contentLength bytes")
    }

    val buffer = ByteArray(contentLength)
    var offset = 0
    while (offset < contentLength) {
        val read = inputStream.read(buffer, offset, contentLength - offset)
        if (read == -1) {
            throw EOFException("Unexpected EOF while reading HTTP body: expected $contentLength bytes, got $offset")
        }
        offset += read
    }
    return String(buffer, 0, offset, StandardCharsets.UTF_8)
}

internal fun decodeFormComponent(value: String): String =
    URLDecoder.decode(value, StandardCharsets.UTF_8.name())

internal fun parseFormUrlEncoded(data: String): List<Pair<String, String>> {
    if (data.isBlank()) return emptyList()
    return data.split("&").filter { it.isNotEmpty() }.map { pair ->
        val parts = pair.split("=", limit = 2)
        val key = decodeFormComponent(parts[0])
        val value = if (parts.size == 2) decodeFormComponent(parts[1]) else ""
        key to value
    }
}

/**
 * Parses a JSON POST body into dispatcher params, keeping nested objects and
 * arrays intact. Top-level nulls are rejected as before.
 */
internal fun parseJsonPostParams(data: String): JSONObject {
    val json = JSONObject(data)
    json.keys().forEach { key -> normalizeJsonPostValue(key, json.get(key)) }
    return json
}

internal fun normalizeJsonPostValue(key: String, value: Any): Any {
    if (value == JSONObject.NULL) {
        throw IllegalArgumentException("JSON null is not allowed for '$key'")
    }
    return value
}
