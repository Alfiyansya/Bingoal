package id.alfiansyah.bingoal

import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString
import kotlin.random.Random

const val TOKEN_LIFETIME_SECONDS = 15L
const val CLOCK_TOLERANCE_SECONDS = 10L

const val BOOTH_PREFIX = "BG1"

/** A player's own QR for meet missions: the same token, with the player's ID as [BoothToken.boothId]. */
const val PLAYER_PREFIX = "BP1"

/**
 * What a booth's single-use QR carries. Only the booth's phone and the server know the booth
 * secret: a player's phone reads and time-checks the token offline; the server checks the
 * signature and accepts each [tokenId] once. A [PLAYER_PREFIX] token is signed by a player
 * instead; the prefix is signed too, so one kind can't pass for the other.
 */
data class BoothToken(
    val roomId: String,
    val boothId: String,
    val tokenId: String,
    val issuedAt: Long,
    val signature: String,
    val prefix: String = BOOTH_PREFIX,
) {
    fun encode(): String = "${payload()}.$signature"

    fun isSignedBy(secret: String): Boolean = constantTimeEquals(sign(payload(), secret), signature)

    fun isFresh(now: Long): Boolean =
        now - issuedAt in -CLOCK_TOLERANCE_SECONDS..(TOKEN_LIFETIME_SECONDS + CLOCK_TOLERANCE_SECONDS)

    companion object {
        fun parse(text: String): BoothToken? {
            val parts = text.split('.')
            if (parts.size != 6 || parts[0] !in setOf(BOOTH_PREFIX, PLAYER_PREFIX)) return null
            val issuedAt = parts[4].toLongOrNull() ?: return null
            return BoothToken(parts[1], parts[2], parts[3], issuedAt, parts[5], parts[0])
        }
    }
}

fun issueBoothToken(
    roomId: String,
    boothId: String,
    secret: String,
    now: Long,
    tokenId: String = Random.nextBytes(12).toByteString().hex(),
    prefix: String = BOOTH_PREFIX,
): BoothToken {
    require(listOf(roomId, boothId, tokenId).none { '.' in it }) { "IDs must not contain '.'" }
    val unsigned = BoothToken(roomId, boothId, tokenId, now, signature = "", prefix)
    return unsigned.copy(signature = sign(unsigned.payload(), secret))
}

private fun BoothToken.payload() = "$prefix.$roomId.$boothId.$tokenId.$issuedAt"

private fun sign(payload: String, secret: String): String =
    payload.encodeUtf8().hmacSha256(secret.encodeUtf8()).base64Url().trimEnd('=')

private fun constantTimeEquals(a: String, b: String): Boolean {
    if (a.length != b.length) return false
    var diff = 0
    for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
    return diff == 0
}
