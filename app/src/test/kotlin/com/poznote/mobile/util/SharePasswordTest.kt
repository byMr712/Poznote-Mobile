package com.poznote.mobile.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharePasswordTest {
    @Test
    fun emptyAndLongPasswordsAreAccepted() {
        assertFalse(isSharePasswordTooShort(""))
        assertFalse(isSharePasswordTooShort("12345678"))
        assertFalse(isSharePasswordTooShort(" 12345678 "))
    }

    @Test
    fun newShortPasswordsAreRejected() {
        assertTrue(isSharePasswordTooShort("1234567"))
        assertTrue(isSharePasswordTooShort(" short "))
    }

    @Test
    fun anExistingShortPasswordCanBeSentBack() {
        assertFalse(isSharePasswordTooShort("1234", "1234"))
        assertTrue(isSharePasswordTooShort("1235", "1234"))
    }

    @Test
    fun theCountIsInCharactersNotUtf16Units() {
        assertFalse(isSharePasswordTooShort("пароль12")) // 8 Cyrillic letters/digits
    }
}
