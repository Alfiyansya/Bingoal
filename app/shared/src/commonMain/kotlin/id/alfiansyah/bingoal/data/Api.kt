package id.alfiansyah.bingoal.data

import id.alfiansyah.bingoal.Backend
import id.alfiansyah.bingoal.BoothKey
import id.alfiansyah.bingoal.CreatedRoom
import id.alfiansyah.bingoal.Leaderboard
import id.alfiansyah.bingoal.MASTER_KEY_HEADER
import id.alfiansyah.bingoal.NewRoom
import id.alfiansyah.bingoal.Player
import id.alfiansyah.bingoal.ResultBatch
import id.alfiansyah.bingoal.RoomBundle
import id.alfiansyah.bingoal.Verdict
import id.alfiansyah.bingoal.protocolJson
import id.alfiansyah.bingoal.serverClockOffset
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.fromHttpToGmtDate
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlin.time.Clock

/** The server refused the request and said why. Being offline surfaces as other exceptions. */
class ApiException(val status: Int, message: String) : Exception(message)

/** The `bingoal` Supabase Edge Function (supabase/functions/bingoal), reached through [httpClient]. */
class Api(private val http: HttpClient) : Backend {
    override suspend fun createRoom(room: NewRoom): CreatedRoom = http.post("rooms") { setBody(room) }.ok().body()

    override suspend fun room(code: String): RoomBundle = http.get("rooms/$code").ok().body()

    override suspend fun boothKey(code: String): BoothKey = http.get("booths/$code").ok().body()

    override suspend fun join(code: String, player: Player) {
        http.post("rooms/$code/players") { setBody(player) }.ok()
    }

    override suspend fun submit(code: String, batch: ResultBatch): List<Verdict> =
        http.post("rooms/$code/results") { setBody(batch) }.ok().body()

    override suspend fun leaderboard(code: String): Leaderboard = http.get("rooms/$code/leaderboard").ok().body()

    override suspend fun ready(code: String, playerId: String) {
        http.post("rooms/$code/players/$playerId/ready").ok()
    }

    override suspend fun start(code: String, masterKey: String) {
        http.post("rooms/$code/start") { header(MASTER_KEY_HEADER, masterKey) }.ok()
    }

    override suspend fun close(code: String, masterKey: String) {
        http.post("rooms/$code/close") { header(MASTER_KEY_HEADER, masterKey) }.ok()
    }

    private suspend fun HttpResponse.ok(): HttpResponse {
        headers[HttpHeaders.Date]?.let(::offsetTo)?.let { serverClockOffset = it }
        return if (status.isSuccess()) this else throw ApiException(status.value, bodyAsText().ifBlank { status.description })
    }
}

fun httpClient(apiUrl: String, engine: HttpClientEngine? = null): HttpClient {
    val config: HttpClientConfig<*>.() -> Unit = {
        install(ContentNegotiation) { json(protocolJson) }
        install(HttpTimeout) { requestTimeoutMillis = 15_000 }
        defaultRequest {
            url(apiUrl)
            contentType(ContentType.Application.Json)
        }
    }
    return if (engine == null) HttpClient(config) else HttpClient(engine, config)
}

/** Seconds to add to this phone's clock, read at [now], to match [date], an HTTP Date header; null if it doesn't parse. */
internal fun offsetTo(date: String, now: Long = Clock.System.now().epochSeconds): Long? =
    runCatching { date.fromHttpToGmtDate().timestamp / 1000 - now }.getOrNull()
