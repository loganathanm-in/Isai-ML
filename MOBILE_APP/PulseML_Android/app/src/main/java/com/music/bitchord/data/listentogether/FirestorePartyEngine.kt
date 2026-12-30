package com.music.bitchord.data.listentogether

import com.music.bitchord.auth.PulseMLAuthConfig
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.Http
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.SecureRandom
import java.time.Instant

/**
 * Real-time serverless Listen Together room engine powered directly by the
 * project's Firebase Spark Firestore database (`music-app-3acbb`).
 *
 * Strictly conforms to `FIREBASE/firestore.rules` for `parties/{code}` and
 * `parties/{code}/queue/{itemId}` — zero external server needed, zero 404s.
 */
internal object FirestorePartyEngine {
    private const val TAG = "ListenTogetherFS"
    private const val MAX_FS_QUEUE = 10
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val random = SecureRandom()

    @Volatile
    private var uid: String = ""

    @Volatile
    private var idToken: String = ""

    @Volatile
    private var tokenExpiresAtMs: Long = 0L

    private fun baseDocsUrl(): String =
        "https://firestore.googleapis.com/v1/projects/${PulseMLAuthConfig.FIREBASE_PROJECT_ID}/databases/(default)/documents"

    private fun commitUrl(): String = "${baseDocsUrl()}:commit"

    private fun docName(path: String): String =
        "projects/${PulseMLAuthConfig.FIREBASE_PROJECT_ID}/databases/(default)/documents/$path"

    data class SyncResult(
        val snapshot: PartySnapshot,
        val serverMs: Long,
        val updatedAtRaw: String,
    )

    data class CreateResult(
        val code: String,
        val uid: String,
        val you: PartyMember,
        val snapshot: PartySnapshot,
        val serverMs: Long,
        val updatedAtRaw: String,
    )

    fun currentUid(): String = uid

    fun probeLatencyMs(): Long? {
        val start = System.currentTimeMillis()
        val req = Request.Builder()
            .url("${baseDocsUrl()}/app_config/remote")
            .get()
            .build()
        return runCatching {
            Http.client.newCall(req).execute().use { res ->
                if (!res.isSuccessful && res.code != 404) return@use null
                (System.currentTimeMillis() - start).coerceAtLeast(1L)
            }
        }.getOrNull()
    }

    @Synchronized
    private fun ensureAuth(forceRefresh: Boolean = false): Pair<String, String> {
        val now = System.currentTimeMillis()
        if (!forceRefresh && uid.isNotBlank() && idToken.isNotBlank() && now < tokenExpiresAtMs) {
            return uid to idToken
        }
        val url = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${PulseMLAuthConfig.FIREBASE_API_KEY}"
        val req = Request.Builder()
            .url(url)
            .post("{\"returnSecureToken\":true}".toRequestBody(jsonType))
            .build()
        Http.client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw ListenTogether.PartyException(
                    "auth_failed",
                    "Couldn't connect to Listen Together right now (${res.code}).",
                    res.code,
                )
            }
            val obj = json.parseToJsonElement(res.body.string()).jsonObject
            uid = obj["localId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            idToken = obj["idToken"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val expiresSec = obj["expiresIn"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L
            tokenExpiresAtMs = now + (expiresSec - 120L).coerceAtLeast(60L) * 1000L
        }
        if (uid.isBlank() || idToken.isBlank()) {
            throw ListenTogether.PartyException("auth_failed", "Couldn't initialize party session.")
        }
        return uid to idToken
    }

    private fun <T> withFreshAuth(block: (uid: String, token: String) -> T): T {
        val (u, t) = ensureAuth(false)
        return try {
            block(u, t)
        } catch (e: ListenTogether.PartyException) {
            if (e.statusCode == 401) {
                val (u2, t2) = ensureAuth(true)
                block(u2, t2)
            } else {
                throw e
            }
        }
    }

    private fun randomPartyCode(): String = buildString(6) {
        repeat(6) { append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)]) }
    }

    fun createParty(displayName: String, maxMembers: Int): CreateResult = withFreshAuth { myUid, token ->
        val safeName = displayName.trim().ifBlank { "Listener" }.take(60)
        val safeMax = maxMembers.coerceIn(2, 10)
        var lastError: Exception? = null
        repeat(5) {
            val code = randomPartyCode()
            val fields = buildJsonObject {
                put("code", strVal(code))
                put("hostUid", strVal(myUid))
                put("hostName", strVal(safeName))
                put("memberUids", arrStrVal(listOf(myUid)))
                put("memberNames", mapStrVal(mapOf(myUid to safeName)))
                put("maxMembers", intVal(safeMax.toLong()))
                put("status", strVal("open"))
                put("hostOnlyControl", boolVal(false))
                put("isPlaying", boolVal(false))
                put("positionMs", intVal(0L))
                put("currentTrackId", strVal(""))
                put("currentTrackTitle", strVal(""))
                put("currentTrackArtist", strVal(""))
                put("currentTrackArtUrl", strVal(""))
                put("queue", arrStrVal(emptyList()))
            }
            val commit = commitWrites(
                token = token,
                writes = listOf(
                    updateWrite(
                        docPath = "parties/$code",
                        fields = fields,
                        timeFields = listOf("createdAt", "updatedAt"),
                        createOnly = true,
                    ),
                ),
            )
            if (commit.code == 409) {
                // Code collision — retry with a new random 6-char code.
                return@repeat
            }
            if (commit.code == 401) throw ListenTogether.PartyException("unauthorized", "Auth expired", 401)
            if (!commit.ok) {
                lastError = ListenTogether.PartyException(
                    "create_failed",
                    "Couldn't start a party (${commit.code}).",
                    commit.code,
                )
                return@repeat
            }
            val serverMs = parseServerMs(commit.commitTime)
            val you = PartyMember(
                memberId = myUid,
                userId = myUid,
                displayName = safeName,
                isHost = true,
                connected = true,
                joinedAtMs = serverMs,
                lastSeenMs = serverMs,
            )
            val snapshot = PartySnapshot(
                code = code,
                createdAtMs = serverMs,
                maxMembers = safeMax,
                hostOnlyControl = false,
                members = listOf(you),
                playback = PartyPlayback(
                    seq = 1L,
                    isPlaying = false,
                    positionMs = 0L,
                    anchorMs = serverMs,
                    effectivePositionMs = 0L,
                    updatedAtMs = serverMs,
                ),
                queue = PartyQueue(seq = 1L, index = -1, items = emptyList()),
                serverMs = serverMs,
            )
            return@withFreshAuth CreateResult(
                code = code,
                uid = myUid,
                you = you,
                snapshot = snapshot,
                serverMs = serverMs,
                updatedAtRaw = commit.commitTime.ifBlank { serverMs.toString() },
            )
        }
        throw lastError ?: ListenTogether.PartyException("create_failed", "Couldn't create a party room.")
    }

    fun previewParty(code: String): PartyPreview = withFreshAuth { _, token ->
        val cleaned = code.filter(Char::isLetterOrDigit).uppercase()
        val doc = getDoc("parties/$cleaned", token)
            ?: throw ListenTogether.PartyException("no_such_party", "No live party found for code $cleaned.", 404)
        val f = doc.fields
        val status = f.str("status").orEmpty()
        if (status == "ended") {
            throw ListenTogether.PartyException("party_ended", "That party has ended.", 410)
        }
        val hostUid = f.str("hostUid").orEmpty()
        val hostName = f.str("hostName").orEmpty().ifBlank { "Host" }
        val memberUids = f.strList("memberUids")
        val memberNames = f.strMap("memberNames")
        val maxMembers = f.lng("maxMembers")?.toInt()?.coerceIn(2, 10) ?: 5
        val members = memberUids.map { mUid ->
            PartyPreviewMember(
                displayName = memberNames[mUid].orEmpty().ifBlank { if (mUid == hostUid) hostName else "Listener" },
                isHost = mUid == hostUid,
            )
        }
        PartyPreview(
            code = cleaned,
            hostName = hostName,
            memberCount = members.size,
            maxMembers = maxMembers,
            isFull = members.size >= maxMembers,
            members = members,
        )
    }

    fun joinParty(code: String, displayName: String): CreateResult = withFreshAuth { myUid, token ->
        val cleaned = code.filter(Char::isLetterOrDigit).uppercase()
        val safeName = displayName.trim().ifBlank { "Listener" }.take(60)
        val doc = getDoc("parties/$cleaned", token)
            ?: throw ListenTogether.PartyException("no_such_party", "No live party found for code $cleaned.", 404)
        val f = doc.fields
        val status = f.str("status").orEmpty()
        if (status == "ended") {
            throw ListenTogether.PartyException("party_ended", "That party has ended.", 410)
        }
        val hostUid = f.str("hostUid").orEmpty()
        val maxMembers = f.lng("maxMembers")?.toInt()?.coerceIn(2, 10) ?: 5
        val existingUids = f.strList("memberUids")
        val existingNames = f.strMap("memberNames").toMutableMap()

        var serverMs = System.currentTimeMillis()
        var commitTime = f.timestampRaw("updatedAt").orEmpty()

        if (myUid !in existingUids) {
            if (status != "open") {
                throw ListenTogether.PartyException("party_locked", "That party is locked by the host.", 403)
            }
            if (existingUids.size >= maxMembers) {
                throw ListenTogether.PartyException("party_full", "That party is full.", 409)
            }
            val nextUids = existingUids + myUid
            existingNames[myUid] = safeName
            val patchFields = buildJsonObject {
                put("memberUids", arrStrVal(nextUids))
                put("memberNames", mapStrVal(existingNames))
            }
            val commit = commitWrites(
                token = token,
                writes = listOf(
                    updateWrite(
                        docPath = "parties/$cleaned",
                        fields = patchFields,
                        timeFields = listOf("updatedAt"),
                        updateMask = listOf("memberUids", "memberNames"),
                    ),
                ),
            )
            if (commit.code == 401) throw ListenTogether.PartyException("unauthorized", "Auth expired", 401)
            if (!commit.ok) {
                throw ListenTogether.PartyException(
                    "join_failed",
                    "Couldn't join party $cleaned (${commit.code}).",
                    commit.code,
                )
            }
            serverMs = parseServerMs(commit.commitTime)
            commitTime = commit.commitTime
        } else {
            val res = fetchSnapshot(cleaned, seq = 1L, queueSeq = 1L)
            return@withFreshAuth CreateResult(
                code = cleaned,
                uid = myUid,
                you = res.snapshot.members.firstOrNull { it.memberId == myUid }
                    ?: PartyMember(myUid, myUid, safeName, isHost = myUid == hostUid, connected = true),
                snapshot = res.snapshot,
                serverMs = res.serverMs,
                updatedAtRaw = res.updatedAtRaw,
            )
        }

        val fetched = fetchSnapshot(cleaned, seq = 1L, queueSeq = 1L)
        val you = fetched.snapshot.members.firstOrNull { it.memberId == myUid }
            ?: PartyMember(myUid, myUid, safeName, isHost = myUid == hostUid, connected = true)
        CreateResult(
            code = cleaned,
            uid = myUid,
            you = you,
            snapshot = fetched.snapshot,
            serverMs = if (commitTime.isNotBlank()) serverMs else fetched.serverMs,
            updatedAtRaw = commitTime.ifBlank { fetched.updatedAtRaw },
        )
    }

    fun fetchSnapshot(code: String, seq: Long, queueSeq: Long): SyncResult = withFreshAuth { _, token ->
        val cleaned = code.filter(Char::isLetterOrDigit).uppercase()
        val doc = getDoc("parties/$cleaned", token)
            ?: throw ListenTogether.PartyException("no_such_party", "The party has ended.", 404)
        val f = doc.fields
        val status = f.str("status").orEmpty()
        if (status == "ended") {
            throw ListenTogether.PartyException("party_ended", "The host ended this party.", 410)
        }
        val hostUid = f.str("hostUid").orEmpty()
        val hostName = f.str("hostName").orEmpty().ifBlank { "Host" }
        val memberUids = f.strList("memberUids")
        val memberNames = f.strMap("memberNames")
        val maxMembers = f.lng("maxMembers")?.toInt()?.coerceIn(2, 10) ?: 5
        val hostOnly = f.bool("hostOnlyControl") ?: false
        val isPlaying = f.bool("isPlaying") ?: false
        val positionMs = (f.lng("positionMs") ?: 0L).coerceIn(0L, 86_400_000L)
        val trackId = f.str("currentTrackId").orEmpty()
        val trackTitle = f.str("currentTrackTitle").orEmpty()
        val trackArtist = f.str("currentTrackArtist").orEmpty()
        val trackArt = f.str("currentTrackArtUrl").orEmpty().takeIf { it.startsWith("https://") }
        val queueIds = f.strList("queue")
        val updatedAtRaw = f.timestampRaw("updatedAt").orEmpty()
        val updatedAtMs = parseServerMs(updatedAtRaw)
        val createdAtMs = parseServerMs(f.timestampRaw("createdAt").orEmpty())
        val serverMs = doc.responseServerMs.takeIf { it > 0L } ?: System.currentTimeMillis()

        val queueItems = if (queueIds.isEmpty()) {
            emptyList()
        } else {
            val map = fetchQueueDocs(cleaned, token)
            queueIds.mapNotNull { id ->
                map[id] ?: PartyTrack(videoId = id)
            }
        }
        val queueIndex = if (trackId.isBlank()) -1 else queueItems.indexOfFirst { it.videoId == trackId }
        val track = if (trackId.isBlank()) null else {
            val fromQ = queueItems.firstOrNull { it.videoId == trackId }
            PartyTrack(
                videoId = trackId,
                title = trackTitle.ifBlank { fromQ?.title.orEmpty() },
                artist = trackArtist.ifBlank { fromQ?.artist.orEmpty() },
                thumbnailUrl = trackArt ?: fromQ?.thumbnailUrl,
                durationMs = fromQ?.durationMs,
            )
        }
        val effectivePos = if (isPlaying && updatedAtMs > 0L) {
            val elapsed = (serverMs - updatedAtMs).coerceAtLeast(0L)
            val pos = positionMs + elapsed
            val dur = track?.durationMs
            if (dur != null && dur > 0L) minOf(pos, dur) else pos
        } else {
            positionMs
        }
        val members = memberUids.map { mUid ->
            PartyMember(
                memberId = mUid,
                userId = mUid,
                displayName = memberNames[mUid].orEmpty().ifBlank { if (mUid == hostUid) hostName else "Listener" },
                isHost = mUid == hostUid,
                connected = true,
                joinedAtMs = createdAtMs,
                lastSeenMs = updatedAtMs,
            )
        }
        SyncResult(
            snapshot = PartySnapshot(
                code = cleaned,
                createdAtMs = createdAtMs,
                maxMembers = maxMembers,
                hostOnlyControl = hostOnly,
                members = members,
                playback = PartyPlayback(
                    seq = seq,
                    track = track,
                    queueSeq = queueSeq,
                    queueLength = queueItems.size,
                    queueIndex = queueIndex,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    anchorMs = updatedAtMs,
                    effectivePositionMs = effectivePos,
                    updatedAtMs = updatedAtMs,
                ),
                queue = PartyQueue(
                    seq = queueSeq,
                    index = queueIndex,
                    items = queueItems,
                ),
                serverMs = serverMs,
            ),
            serverMs = serverMs,
            updatedAtRaw = updatedAtRaw,
        )
    }

    /**
     * Patches playback fields (`isPlaying`, `positionMs`, optional track metadata).
     * Returns the Firestore `commitTime` epoch ms for ServerClock calibration.
     */
    fun patchPlayback(
        code: String,
        isPlaying: Boolean,
        positionMs: Long,
        track: PartyTrack? = null,
        includeTrack: Boolean = false,
    ): Long? = withFreshAuth { _, token ->
        val cleaned = code.filter(Char::isLetterOrDigit).uppercase()
        val fields = buildJsonObject {
            put("isPlaying", boolVal(isPlaying))
            put("positionMs", intVal(positionMs.coerceIn(0L, 86_400_000L)))
            if (includeTrack) {
                put("currentTrackId", strVal(sanitizeId(track?.videoId.orEmpty())))
                put("currentTrackTitle", strVal(track?.title.orEmpty().take(200)))
                put("currentTrackArtist", strVal(track?.artist.orEmpty().take(200)))
                put("currentTrackArtUrl", strVal(safeHttpsUrl(track?.thumbnailUrl)))
            }
        }
        val mask = buildList {
            add("isPlaying")
            add("positionMs")
            if (includeTrack) {
                add("currentTrackId")
                add("currentTrackTitle")
                add("currentTrackArtist")
                add("currentTrackArtUrl")
            }
        }
        val commit = commitWrites(
            token = token,
            writes = listOf(
                updateWrite(
                    docPath = "parties/$cleaned",
                    fields = fields,
                    timeFields = listOf("updatedAt"),
                    updateMask = mask,
                ),
            ),
        )
        if (commit.code == 401) throw ListenTogether.PartyException("unauthorized", "Auth expired", 401)
        if (!commit.ok) {
            Log.w(TAG, "patchPlayback failed (${commit.code}): ${commit.body.take(180)}")
            return@withFreshAuth null
        }
        parseServerMs(commit.commitTime)
    }

    fun patchQueue(code: String, tracks: List<PartyTrack>): Long? = withFreshAuth { myUid, token ->
        val cleaned = code.filter(Char::isLetterOrDigit).uppercase()
        val capped = tracks.mapNotNull { t ->
            val sid = sanitizeId(t.videoId)
            if (sid.isBlank()) null else t.copy(videoId = sid)
        }.distinctBy { it.videoId }.take(MAX_FS_QUEUE)
        val existing = fetchQueueDocs(cleaned, token).keys
        val targetIds = capped.map { it.videoId }

        val writes = mutableListOf<JsonObject>()
        // 1. Update party doc queue ID list
        writes += updateWrite(
            docPath = "parties/$cleaned",
            fields = buildJsonObject { put("queue", arrStrVal(targetIds)) },
            timeFields = listOf("updatedAt"),
            updateMask = listOf("queue"),
        )
        // 2. Delete removed track docs
        for (oldId in existing) {
            if (oldId !in targetIds) {
                writes += buildJsonObject { put("delete", docName("parties/$cleaned/queue/$oldId")) }
            }
        }
        // 3. Upsert current track docs (preserve immutable addedBy/addedAt on existing docs!)
        capped.forEachIndexed { idx, t ->
            val path = "parties/$cleaned/queue/${t.videoId}"
            if (t.videoId in existing) {
                val updateFields = buildJsonObject {
                    put("title", strVal(t.title.take(200)))
                    put("artist", strVal(t.artist.take(200)))
                    put("artUrl", strVal(safeHttpsUrl(t.thumbnailUrl)))
                    put("durationMs", intVal((t.durationMs ?: 0L).coerceIn(0L, 86_400_000L)))
                    put("position", intVal(idx.toLong()))
                }
                writes += updateWrite(
                    docPath = path,
                    fields = updateFields,
                    timeFields = emptyList(),
                    updateMask = listOf("title", "artist", "artUrl", "durationMs", "position"),
                )
            } else {
                val createFields = buildJsonObject {
                    put("id", strVal(t.videoId))
                    put("title", strVal(t.title.take(200)))
                    put("artist", strVal(t.artist.take(200)))
                    put("artUrl", strVal(safeHttpsUrl(t.thumbnailUrl)))
                    put("durationMs", intVal((t.durationMs ?: 0L).coerceIn(0L, 86_400_000L)))
                    put("addedBy", strVal(myUid))
                    put("position", intVal(idx.toLong()))
                }
                writes += updateWrite(
                    docPath = path,
                    fields = createFields,
                    timeFields = listOf("addedAt"),
                    createOnly = true,
                )
            }
        }
        val commit = commitWrites(token, writes)
        if (commit.code == 401) throw ListenTogether.PartyException("unauthorized", "Auth expired", 401)
        if (!commit.ok) {
            Log.w(TAG, "patchQueue failed (${commit.code}): ${commit.body.take(180)}")
            return@withFreshAuth null
        }
        parseServerMs(commit.commitTime)
    }

    fun patchHostFlag(code: String, maxMembers: Int? = null, hostOnlyControl: Boolean? = null): Long? =
        withFreshAuth { _, token ->
            val cleaned = code.filter(Char::isLetterOrDigit).uppercase()
            val fields = buildJsonObject {
                maxMembers?.let { put("maxMembers", intVal(it.coerceIn(2, 10).toLong())) }
                hostOnlyControl?.let { put("hostOnlyControl", boolVal(it)) }
            }
            val mask = buildList {
                if (maxMembers != null) add("maxMembers")
                if (hostOnlyControl != null) add("hostOnlyControl")
            }
            if (mask.isEmpty()) return@withFreshAuth null
            val commit = commitWrites(
                token = token,
                writes = listOf(updateWrite("parties/$cleaned", fields, listOf("updatedAt"), updateMask = mask)),
            )
            if (!commit.ok) return@withFreshAuth null
            parseServerMs(commit.commitTime)
        }

    fun kickMember(code: String, targetUid: String): Boolean = withFreshAuth { _, token ->
        val cleaned = code.filter(Char::isLetterOrDigit).uppercase()
        val doc = getDoc("parties/$cleaned", token) ?: return@withFreshAuth false
        val uids = doc.fields.strList("memberUids").filterNot { it == targetUid }
        val names = doc.fields.strMap("memberNames").filterKeys { it != targetUid }
        if (uids.isEmpty()) return@withFreshAuth false
        val commit = commitWrites(
            token = token,
            writes = listOf(
                updateWrite(
                    docPath = "parties/$cleaned",
                    fields = buildJsonObject {
                        put("memberUids", arrStrVal(uids))
                        put("memberNames", mapStrVal(names))
                    },
                    timeFields = listOf("updatedAt"),
                    updateMask = listOf("memberUids", "memberNames"),
                ),
            ),
        )
        commit.ok
    }

    fun leaveParty(code: String, isHost: Boolean) {
        runCatching {
            withFreshAuth { myUid, token ->
                val cleaned = code.filter(Char::isLetterOrDigit).uppercase()
                if (isHost) {
                    val commit = commitWrites(
                        token = token,
                        writes = listOf(
                            updateWrite(
                                docPath = "parties/$cleaned",
                                fields = buildJsonObject { put("status", strVal("ended")) },
                                timeFields = listOf("updatedAt"),
                                updateMask = listOf("status"),
                            ),
                        ),
                    )
                    if (!commit.ok) Log.w(TAG, "host end party returned ${commit.code}")
                } else {
                    val doc = getDoc("parties/$cleaned", token) ?: return@withFreshAuth
                    val nextUids = doc.fields.strList("memberUids").filterNot { it == myUid }
                    val nextNames = doc.fields.strMap("memberNames").filterKeys { it != myUid }
                    commitWrites(
                        token = token,
                        writes = listOf(
                            updateWrite(
                                docPath = "parties/$cleaned",
                                fields = buildJsonObject {
                                    put("memberUids", arrStrVal(nextUids))
                                    put("memberNames", mapStrVal(nextNames))
                                },
                                timeFields = listOf("updatedAt"),
                                updateMask = listOf("memberUids", "memberNames"),
                            ),
                        ),
                    )
                }
            }
        }
    }

    // ---- Low-level Firestore REST helpers ----

    private data class DocResponse(val fields: JsonObject, val responseServerMs: Long)
    private data class CommitResult(val ok: Boolean, val code: Int, val commitTime: String, val body: String)

    private fun getDoc(path: String, token: String): DocResponse? {
        val req = Request.Builder()
            .url("${baseDocsUrl()}/$path")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        return Http.client.newCall(req).execute().use { res ->
            if (res.code == 401) throw ListenTogether.PartyException("unauthorized", "Auth expired", 401)
            if (!res.isSuccessful) return@use null
            val serverMs = res.headers.getDate("Date")?.time ?: System.currentTimeMillis()
            val obj = json.parseToJsonElement(res.body.string()).jsonObject
            val fields = obj["fields"]?.jsonObject ?: return@use null
            DocResponse(fields, serverMs)
        }
    }

    private fun fetchQueueDocs(code: String, token: String): Map<String, PartyTrack> {
        val req = Request.Builder()
            .url("${baseDocsUrl()}/parties/$code/queue?pageSize=20")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        return runCatching {
            Http.client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use emptyMap()
                val root = json.parseToJsonElement(res.body.string()).jsonObject
                val docs = root["documents"]?.jsonArray ?: return@use emptyMap()
                buildMap {
                    docs.forEach { el ->
                        val f = el.jsonObject["fields"]?.jsonObject ?: return@forEach
                        val id = f.str("id").orEmpty().ifBlank { return@forEach }
                        put(
                            id,
                            PartyTrack(
                                videoId = id,
                                title = f.str("title").orEmpty(),
                                artist = f.str("artist").orEmpty(),
                                thumbnailUrl = f.str("artUrl")?.takeIf { it.startsWith("https://") },
                                durationMs = f.lng("durationMs")?.takeIf { it > 0L },
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun updateWrite(
        docPath: String,
        fields: JsonObject,
        timeFields: List<String>,
        updateMask: List<String>? = null,
        createOnly: Boolean = false,
    ): JsonObject = buildJsonObject {
        put(
            "update",
            buildJsonObject {
                put("name", docName(docPath))
                put("fields", fields)
            },
        )
        if (!updateMask.isNullOrEmpty()) {
            put(
                "updateMask",
                buildJsonObject {
                    put("fieldPaths", buildJsonArray { updateMask.forEach { add(JsonPrimitive(it)) } })
                },
            )
        }
        if (createOnly) {
            put("currentDocument", buildJsonObject { put("exists", false) })
        }
        if (timeFields.isNotEmpty()) {
            put(
                "updateTransforms",
                buildJsonArray {
                    timeFields.forEach { tf ->
                        add(
                            buildJsonObject {
                                put("fieldPath", tf)
                                put("setToServerValue", "REQUEST_TIME")
                            },
                        )
                    }
                },
            )
        }
    }

    private fun commitWrites(token: String, writes: List<JsonObject>): CommitResult {
        val payload = buildJsonObject {
            put("writes", buildJsonArray { writes.forEach { add(it) } })
        }.toString()
        val req = Request.Builder()
            .url(commitUrl())
            .header("Authorization", "Bearer $token")
            .post(payload.toRequestBody(jsonType))
            .build()
        return Http.client.newCall(req).execute().use { res ->
            val body = runCatching { res.body.string() }.getOrDefault("")
            val ct = if (res.isSuccessful) {
                runCatching {
                    json.parseToJsonElement(body).jsonObject["commitTime"]?.jsonPrimitive?.contentOrNull.orEmpty()
                }.getOrDefault("")
            } else ""
            CommitResult(res.isSuccessful, res.code, ct, body)
        }
    }

    private fun parseServerMs(raw: String): Long =
        runCatching { Instant.parse(raw).toEpochMilli() }.getOrDefault(System.currentTimeMillis())

    private fun sanitizeId(raw: String): String =
        raw.filter { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' || it == ':' }.take(64)

    private fun safeHttpsUrl(raw: String?): String =
        raw?.trim()?.takeIf { it.startsWith("https://") && it.length <= 512 }.orEmpty()

    private fun strVal(v: String) = buildJsonObject { put("stringValue", v) }
    private fun boolVal(v: Boolean) = buildJsonObject { put("booleanValue", v) }
    private fun intVal(v: Long) = buildJsonObject { put("integerValue", v.toString()) }
    private fun arrStrVal(items: List<String>) = buildJsonObject {
        put("arrayValue", buildJsonObject { put("values", buildJsonArray { items.forEach { add(strVal(it)) } }) })
    }
    private fun mapStrVal(map: Map<String, String>) = buildJsonObject {
        put(
            "mapValue",
            buildJsonObject {
                put(
                    "fields",
                    buildJsonObject {
                        map.forEach { (k, v) -> put(k, strVal(v)) }
                    },
                )
            },
        )
    }

    private fun JsonObject.str(k: String): String? = this[k]?.jsonObject?.get("stringValue")?.jsonPrimitive?.contentOrNull
    private fun JsonObject.bool(k: String): Boolean? = this[k]?.jsonObject?.get("booleanValue")?.jsonPrimitive?.booleanOrNull
    private fun JsonObject.lng(k: String): Long? =
        this[k]?.jsonObject?.get("integerValue")?.jsonPrimitive?.longOrNull
            ?: this[k]?.jsonObject?.get("doubleValue")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.toLong()
    private fun JsonObject.timestampRaw(k: String): String? =
        this[k]?.jsonObject?.get("timestampValue")?.jsonPrimitive?.contentOrNull
    private fun JsonObject.strList(k: String): List<String> =
        this[k]?.jsonObject?.get("arrayValue")?.jsonObject?.get("values")?.jsonArray
            ?.mapNotNull { it.jsonObject["stringValue"]?.jsonPrimitive?.contentOrNull }
            ?: emptyList()
    private fun JsonObject.strMap(k: String): Map<String, String> =
        this[k]?.jsonObject?.get("mapValue")?.jsonObject?.get("fields")?.jsonObject
            ?.entries?.mapNotNull { (key, el) ->
                el.jsonObject["stringValue"]?.jsonPrimitive?.contentOrNull?.let { key to it }
            }?.toMap() ?: emptyMap()
}
