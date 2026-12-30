package com.pokerlanka.paxsenix

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class AppleTokenTest {

    private fun token(payload: String): String {
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.toByteArray())
        return "eyJhbGciOiJFUzI1NiJ9.$encoded.signature"
    }

    @Test
    fun `token is valid until shortly before it expires`() {
        val token = token("""{"iat":0,"exp":100000}""")
        assertTrue(isTokenValid(token, nowSeconds = 50_000))
        assertFalse(isTokenValid(token, nowSeconds = 99_000))
        assertFalse(isTokenValid(token, nowSeconds = 100_001))
    }

    @Test
    fun `token without a readable expiry is not valid`() {
        assertFalse(isTokenValid(token("""{"iat":0}"""), nowSeconds = 0))
        assertFalse(isTokenValid("not a token", nowSeconds = 0))
    }
}
