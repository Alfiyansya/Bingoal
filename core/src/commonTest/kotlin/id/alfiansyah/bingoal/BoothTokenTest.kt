package id.alfiansyah.bingoal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoothTokenTest {
    private val now = 1_700_000_000L
    private val token = issueBoothToken("DEVFEST", "kopi", "s3cret", now, tokenId = "t1")

    @Test
    fun signatureMatchesStandardHmacSha256() {
        // printf 'BG1.DEVFEST.kopi.t1.1700000000' | openssl dgst -sha256 -hmac s3cret -binary | base64url
        assertEquals("BG1.DEVFEST.kopi.t1.1700000000.rdUPea14roLGsWwOVZ3G9hpx9fx8ZCfRxJPgG0GOgpI", token.encode())
    }

    @Test
    fun tokenSurvivesQrRoundTrip() {
        assertEquals(token, BoothToken.parse(token.encode()))
    }

    @Test
    fun boothSecretVerifiesItsOwnToken() {
        assertTrue(token.isSignedBy("s3cret"))
    }

    @Test
    fun anotherBoothSecretDoesNotVerify() {
        assertFalse(token.isSignedBy("other"))
    }

    @Test
    fun editedTokenDoesNotVerify() {
        assertFalse(token.copy(boothId = "teh").isSignedBy("s3cret"))
        assertFalse(token.copy(tokenId = "t2").isSignedBy("s3cret"))
        assertFalse(token.copy(issuedAt = now + 60).isSignedBy("s3cret"))
    }

    @Test
    fun malformedQrTextIsNotAToken() {
        assertNull(BoothToken.parse("https://example.com"))
        assertNull(BoothToken.parse("BG1.DEVFEST.kopi"))
        assertNull(BoothToken.parse("BG1.DEVFEST.kopi.t1.soon.sig"))
        assertNull(BoothToken.parse("XX1.DEVFEST.kopi.t1.1700000000.sig"))
    }

    @Test
    fun idsWithTheSeparatorAreRejected() {
        assertFailsWith<IllegalArgumentException> { issueBoothToken("DEV.FEST", "kopi", "s3cret", now) }
    }

    @Test
    fun eachIssueGetsANewTokenId() {
        val a = issueBoothToken("DEVFEST", "kopi", "s3cret", now)
        val b = issueBoothToken("DEVFEST", "kopi", "s3cret", now)

        assertNotEquals(a.tokenId, b.tokenId)
    }

    @Test
    fun tokenIsFreshForItsLifetimePlusClockTolerance() {
        assertTrue(token.isFresh(now))
        assertTrue(token.isFresh(now + TOKEN_LIFETIME_SECONDS + CLOCK_TOLERANCE_SECONDS))
        assertTrue(token.isFresh(now - CLOCK_TOLERANCE_SECONDS))
    }

    @Test
    fun oldOrFarFutureTokenIsStale() {
        assertFalse(token.isFresh(now + TOKEN_LIFETIME_SECONDS + CLOCK_TOLERANCE_SECONDS + 1))
        assertFalse(token.isFresh(now - CLOCK_TOLERANCE_SECONDS - 1))
    }
}
