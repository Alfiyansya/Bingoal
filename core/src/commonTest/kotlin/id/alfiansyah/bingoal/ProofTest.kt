package id.alfiansyah.bingoal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProofTest {
    private val now = 1_700_000_000L
    private val photo = Mission("p1", "Find the poster", kind = MissionKind.Photo(listOf(1f, 0f, 0f), preview = ""))
    private val booth = Mission("b1", "Visit Kopi", kind = MissionKind.Booth("kopi", "Kopi Nusantara"))
    private val meet = Mission("n1", "Meet two people", kind = MissionKind.Meet(2))
    private val secrets = mapOf("ana" to "ana-secret", "budi" to "budi-secret", "me" to "my-secret")

    private fun qr(room: String = "DEVFEST", boothId: String = "kopi", secret: String = "s3cret", at: Long = now) =
        Proof.Booth(issueBoothToken(room, boothId, secret, at).encode())

    private fun check(mission: Mission, proof: Proof, boothSecret: String? = null, playerSecrets: Map<String, String>? = null) =
        rejectionOf(mission, proof, roomCode = "DEVFEST", completedAt = now, playerId = "me", boothSecret, playerSecrets)

    private fun playerQr(id: String, room: String = "DEVFEST", secret: String = secrets.getValue(id)) =
        issueBoothToken(room, id, secret, now, prefix = PLAYER_PREFIX).encode()

    @Test
    fun matchingPhotoCompletesMission() {
        assertNull(check(photo, Proof.Photo(listOf(0.9f, 0.1f, 0f))))
    }

    @Test
    fun nonMatchingPhotoIsRejected() {
        assertEquals(Rejection.PHOTO_MISMATCH, check(photo, Proof.Photo(listOf(0f, 1f, 0f))))
    }

    @Test
    fun photoDescriptorOfAnotherSizeIsRejected() {
        assertEquals(Rejection.PHOTO_MISMATCH, check(photo, Proof.Photo(listOf(1f))))
    }

    @Test
    fun freshQrFromTheRightBoothPassesTheOfflineCheck() {
        assertNull(check(booth, qr()))
    }

    @Test
    fun serverAcceptsQrSignedByTheBooth() {
        assertNull(check(booth, qr(), boothSecret = "s3cret"))
    }

    @Test
    fun serverRejectsQrNotSignedByTheBooth() {
        assertEquals(Rejection.QR_FORGED, check(booth, qr(secret = "guess"), boothSecret = "s3cret"))
    }

    @Test
    fun qrFromAnotherBoothOrRoomIsRejected() {
        assertEquals(Rejection.QR_WRONG_BOOTH, check(booth, qr(boothId = "teh")))
        assertEquals(Rejection.QR_WRONG_BOOTH, check(booth, qr(room = "OTHER")))
    }

    @Test
    fun expiredQrIsRejected() {
        assertEquals(Rejection.QR_EXPIRED, check(booth, qr(at = now - 60)))
    }

    @Test
    fun unrelatedQrIsRejected() {
        assertEquals(Rejection.QR_UNREADABLE, check(booth, Proof.Booth("https://example.com")))
    }

    @Test
    fun playersQrDoesNotOpenABooth() {
        assertEquals(Rejection.QR_UNREADABLE, check(booth, Proof.Booth(issueBoothToken("DEVFEST", "kopi", "s3cret", now, prefix = PLAYER_PREFIX).encode())))
    }

    @Test
    fun meetingEnoughDifferentPlayersCompletesTheMission() {
        val proof = Proof.Meet(listOf(playerQr("ana"), playerQr("budi")))

        assertNull(check(meet, proof))
        assertNull(check(meet, proof, playerSecrets = secrets))
    }

    @Test
    fun meetingTheSamePlayerTwiceCountsOnce() {
        assertEquals(Rejection.MEET_TOO_FEW, check(meet, Proof.Meet(listOf(playerQr("ana"), playerQr("ana")))))
    }

    @Test
    fun ownQrDoesNotCount() {
        assertEquals(Rejection.MEET_YOURSELF, check(meet, Proof.Meet(listOf(playerQr("ana"), playerQr("me")))))
    }

    @Test
    fun serverRejectsPlayerQrNotSignedByThatPlayer() {
        val forged = Proof.Meet(listOf(playerQr("ana"), playerQr("budi", secret = "guess")))
        val stranger = Proof.Meet(listOf(playerQr("ana"), playerQr("zed", secret = "zed-secret")))

        assertNull(check(meet, forged))
        assertEquals(Rejection.QR_FORGED, check(meet, forged, playerSecrets = secrets))
        assertEquals(Rejection.QR_FORGED, check(meet, stranger, playerSecrets = secrets))
    }

    @Test
    fun meetNeedsPlayerQrsFromThisRoom() {
        val booth = issueBoothToken("DEVFEST", "kopi", "s3cret", now).encode()
        assertEquals(Rejection.QR_NOT_PLAYER, check(meet, Proof.Meet(listOf(playerQr("ana"), booth))))
        assertEquals(Rejection.PLAYER_OTHER_ROOM, check(meet, Proof.Meet(listOf(playerQr("ana"), playerQr("budi", room = "OTHER")))))
    }

    @Test
    fun proofOfTheWrongKindIsRejected() {
        assertEquals(Rejection.WRONG_PROOF, check(photo, qr()))
        assertEquals(Rejection.WRONG_PROOF, check(booth, Proof.Photo(listOf(1f, 0f, 0f))))
        assertEquals(Rejection.WRONG_PROOF, check(meet, qr()))
    }

    @Test
    fun roomBundleSurvivesJson() {
        val bundle = RoomBundle("DEVFEST", "DevFest", lineBonus = 50, missions = listOf(photo, booth, meet), closed = false)

        assertEquals(bundle, protocolJson.decodeFromString<RoomBundle>(protocolJson.encodeToString(bundle)))
    }
}
