package id.alfiansyah.bingoal

// The use cases own these ports and the adapters implement them, so AppModel never depends on Ktor or Okio

/** The server, as the use cases see it; [Api] talks to the `bingoal` Edge Function. */
interface Backend {
    suspend fun createRoom(room: NewRoom): CreatedRoom

    suspend fun room(code: String): RoomBundle

    suspend fun boothKey(code: String): BoothKey

    suspend fun join(code: String, player: Player)

    suspend fun submit(code: String, batch: ResultBatch): List<Verdict>

    suspend fun leaderboard(code: String): Leaderboard

    /** Tells the lobby this player is ready; the Room Master sees it. */
    suspend fun ready(code: String, playerId: String)

    suspend fun start(code: String, masterKey: String)

    suspend fun close(code: String, masterKey: String)
}

/** Where [Saved] lives between launches; [Storage] keeps it in a JSON file. */
interface SavedStore {
    fun load(): Saved

    fun save(saved: Saved)
}
