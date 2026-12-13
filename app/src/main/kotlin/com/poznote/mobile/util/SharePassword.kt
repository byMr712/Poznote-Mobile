package com.poznote.mobile.util

/** Poznote 7.2 requires at least this many characters for a new share password. */
const val MIN_SHARE_PASSWORD_LENGTH = 8

/**
 * A new password must reach the server minimum. An existing short password is
 * accepted again when it is sent back unchanged, so editing other settings of
 * that share does not lock its owner out.
 */
fun isSharePasswordTooShort(value: String, existing: String? = null): Boolean {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return false
    if (existing != null && trimmed == existing.trim()) return false
    return trimmed.codePointCount(0, trimmed.length) < MIN_SHARE_PASSWORD_LENGTH
}
