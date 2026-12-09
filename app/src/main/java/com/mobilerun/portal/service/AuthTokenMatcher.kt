package com.mobilerun.portal.service

import java.security.MessageDigest

/**
 * Compares a client-supplied auth token with the expected one in constant time,
 * so response timing does not reveal how many leading characters were right.
 */
internal object AuthTokenMatcher {
    fun matches(provided: String?, expected: String?): Boolean {
        if (provided.isNullOrEmpty() || expected.isNullOrEmpty()) return false
        return MessageDigest.isEqual(
            provided.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8),
        )
    }
}
