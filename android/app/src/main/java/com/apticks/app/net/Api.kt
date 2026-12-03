package com.apticks.app.net

import android.content.Context
import com.apticks.app.domain.AccountInfo
import com.apticks.app.domain.Board
import com.apticks.app.domain.BoardScope
import com.apticks.app.domain.Challenge
import com.apticks.app.domain.ChallengeStatus
import com.apticks.app.domain.College
import com.apticks.app.domain.CollegeCard
import com.apticks.app.domain.Drive
import com.apticks.app.domain.Duel
import com.apticks.app.domain.DuelRef
import com.apticks.app.domain.DuelSummary
import com.apticks.app.domain.FeedbackDraft
import com.apticks.app.domain.JoinedRoom
import com.apticks.app.domain.LiveState
import com.apticks.app.domain.MatchStart
import com.apticks.app.domain.Me
import com.apticks.app.domain.NewChallenge
import com.apticks.app.domain.PublicProfile
import com.apticks.app.domain.Question
import com.apticks.app.domain.QuestionView
import com.apticks.app.domain.RoomRef
import com.apticks.app.domain.ShareChannel
import com.apticks.app.domain.ShareCode
import com.apticks.app.domain.ShareKind
import com.apticks.app.domain.Streak
import com.apticks.app.domain.StreakInfo
import com.apticks.app.domain.Subject
import com.apticks.app.domain.SubjectRatings
import com.apticks.app.domain.AnswerResult
import com.apticks.app.domain.DailyToday
import com.apticks.app.domain.PuzzleGame
import com.apticks.app.domain.PuzzleInfo
import com.apticks.app.domain.SprintAnswer
import com.apticks.app.domain.SprintBoard
import com.apticks.app.domain.SprintState
import com.apticks.app.domain.SprintSubject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

// The same Supabase project as the website and the iPhone app. The
// publishable key is meant to ship in apps; what a player may do is
// decided by the database functions (security definer RPCs).
object Config {
    const val URL = "https://wqkmpltgbtmgrxfdczmi.supabase.co"
    const val KEY = "sb_publishable_MXLPdUlhZFICqi5FrMV6lg_ZZ-I3QTE"
}

class AppError(message: String) : Exception(message)

// The iOS app's SupabaseBackend, call for call. Every player starts as a
// guest: an anonymous account made on first use and kept on this phone.
class Api(context: Context) {
    private val prefs = context.getSharedPreferences("apticks-auth", Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    private val lock = Mutex()
    private val mediaJson = "application/json".toMediaType()

    @OptIn(ExperimentalSerializationApi::class)
    val json = Json {
        ignoreUnknownKeys = true
        namingStrategy = JsonNamingStrategy.SnakeCase
        explicitNulls = false
        coerceInputValues = true
    }
    private val raw = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Serializable
    private data class AuthUser(
        val id: String,
        val email: String? = null,
        @SerialName("is_anonymous") val isAnonymous: Boolean = true,
    )

    @Serializable
    private data class Session(
        @SerialName("access_token") val accessToken: String,
        @SerialName("refresh_token") val refreshToken: String,
        @SerialName("expires_at") val expiresAt: Long = 0,
        @SerialName("expires_in") val expiresIn: Long = 3600,
        val user: AuthUser? = null,
    )

    private var session: Session? = prefs.getString("session", null)?.let { runCatching { raw.decodeFromString<Session>(it) }.getOrNull() }

    private fun save(s: Session?) {
        session = s?.let { if (it.expiresAt > 0) it else it.copy(expiresAt = System.currentTimeMillis() / 1000 + it.expiresIn) }
        prefs.edit().apply { if (session == null) remove("session") else putString("session", raw.encodeToString(Session.serializer(), session!!)) }.apply()
    }

    private fun send(method: String, path: String, body: String?, bearer: String?): String {
        val req = Request.Builder()
            .url(Config.URL + path)
            .method(method, body?.toRequestBody(mediaJson))
            .header("apikey", Config.KEY)
            .apply { if (bearer != null) header("Authorization", "Bearer $bearer") }
            .build()
        try {
            http.newCall(req).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw AppError(errorMessage(text, res.code))
                return text
            }
        } catch (e: UnknownHostException) {
            throw AppError("You're offline. Check your connection and try again.")
        } catch (e: SocketTimeoutException) {
            throw AppError("Couldn't reach Apticks. Try again in a moment.")
        } catch (e: AppError) {
            throw e
        } catch (e: IOException) {
            throw AppError("You're offline. Check your connection and try again.")
        }
    }

    private fun errorMessage(text: String, code: Int): String {
        val obj = runCatching { raw.parseToJsonElement(text).jsonObject }.getOrNull()
        val msg = listOf("message", "msg", "error_description", "error").firstNotNullOfOrNull { k ->
            (obj?.get(k) as? JsonPrimitive)?.takeIf { it.isString }?.content
        }
        return msg ?: if (code >= 500) "Apticks is having trouble. Try again in a moment." else "Something went wrong ($code)."
    }

    private fun signUpGuest(): Session = raw.decodeFromString<Session>(send("POST", "/auth/v1/signup", """{"data":{}}""", null)).also { save(it) }

    // A valid access token: the saved one, refreshed when it's nearly due,
    // or a brand-new guest account.
    private suspend fun token(forceRefresh: Boolean = false): String = lock.withLock {
        withContext(Dispatchers.IO) {
            val s = session
            val now = System.currentTimeMillis() / 1000
            when {
                s == null -> signUpGuest().accessToken
                forceRefresh || s.expiresAt - now < 60 -> try {
                    raw.decodeFromString<Session>(send("POST", "/auth/v1/token?grant_type=refresh_token", """{"refresh_token":"${s.refreshToken}"}""", null)).also { save(it) }.accessToken
                } catch (e: AppError) {
                    // The refresh token is gone (signed out elsewhere): start a new guest.
                    signUpGuest().accessToken
                }
                else -> s.accessToken
            }
        }
    }

    private suspend fun call(fn: String, params: JsonObject = JsonObject(emptyMap()), retried: Boolean = false): String {
        val t = token()
        return try {
            withContext(Dispatchers.IO) { send("POST", "/rest/v1/rpc/$fn", params.toString(), t) }
        } catch (e: AppError) {
            // The account was deleted on another device: carry on as a fresh guest.
            if (e.message == "This account was deleted." && !retried) {
                save(null)
                call(fn, params, true)
            } else throw e
        }
    }

    private suspend inline fun <reified T> rpc(fn: String, params: JsonObject = JsonObject(emptyMap())): T {
        val text = call(fn, params)
        return try {
            json.decodeFromString<T>(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("Apticks", "Couldn't decode $fn: ${e.message} ${text.take(600)}")
            throw AppError("Something went wrong loading this. Try again.")
        }
    }

    private fun params(vararg pairs: Pair<String, Any?>) = buildJsonObject {
        for ((k, v) in pairs) when (v) {
            null -> put(k, JsonNull)
            is Int -> put(k, v)
            is String -> put(k, v)
            is Boolean -> put(k, v)
            is JsonElement -> put(k, v)
            else -> put(k, v.toString())
        }
    }

    private inline fun <T> fallback(block: () -> T, old: () -> T): T = try { block() } catch (e: AppError) {
        if (e.message?.contains("Could not find the function") == true) old() else throw e
    }

    // MARK: Player

    suspend fun me(): Me = rpc("get_me")
    suspend fun myDuels(limit: Int): List<DuelSummary> = try { rpc("my_duels_all", params("p_limit" to limit)) } catch (e: AppError) {
        if (e.message?.contains("Could not find the function") == true) rpc("my_duels", params("p_limit" to limit)) else throw e
    }
    suspend fun leaderboard(scope: BoardScope, limit: Int, subject: Subject): Board =
        if (subject == Subject.Aptitude) rpc("leaderboard", params("p_scope" to scope.raw, "p_limit" to limit))
        else rpc("leaderboard", params("p_scope" to scope.raw, "p_limit" to limit, "p_subject" to subject.raw))
    // The colleges people play for (older servers: every college).
    suspend fun colleges(): List<College> {
        val t = token()
        val text = withContext(Dispatchers.IO) { send("GET", "/rest/v1/colleges?select=id,name,city&order=name", null, t) }
        return json.decodeFromString(text)
    }
    suspend fun searchColleges(query: String, country: String?): List<College> =
        rpc("search_colleges", params("p_query" to query, "p_limit" to 20, "p_country" to country))
    suspend fun addCollege(name: String, city: String?, country: String): Int = rpc("add_college", params("p_name" to name, "p_city" to city, "p_country" to country))
    suspend fun updateProfile(name: String, collegeId: Int?, gradYear: Int?): Me =
        rpc("update_profile", params("p_name" to name, "p_college_id" to collegeId, "p_grad_year" to gradYear))
    suspend fun collegeCard(id: Int): CollegeCard? = rpc("college_card", params("p_id" to id))
    suspend fun joinCollege(id: Int): Me = rpc("join_college", params("p_id" to id))
    suspend fun myStreak(): StreakInfo = try { rpc("my_streak") } catch (e: AppError) {
        if (e.message?.contains("Could not find the function") != true) throw e
        val me = me()
        StreakInfo(me.streak, me.streakBest, me.playedToday, Streak.days(me.streak, me.playedToday), me.college)
    }
    suspend fun profile(id: String): PublicProfile? = rpc("get_profile", params("p_id" to id))
    suspend fun mySubjects(): SubjectRatings = rpc("my_subjects")

    // MARK: Duels

    suspend fun quickMatch(subject: Subject): MatchStart =
        if (subject == Subject.Aptitude) rpc("quick_match") else rpc("quick_match", params("p_subject" to subject.raw))
    suspend fun companyMatch(company: String): MatchStart = rpc("company_match", params("p_company" to company))
    suspend fun dailyChallenge(): DuelRef = rpc("daily_challenge")

    // Today's Dailies, one per subject (0032_daily_subjects.sql); null on an
    // older server, which has only the one Aptitude Daily.
    suspend fun dailyToday(): DailyToday? = try { rpc<DailyToday>("daily_today") } catch (e: AppError) {
        if (e.message?.contains("Could not find the function") == true) null else throw e
    }
    // Today's Daily in a subject. Aptitude uses the original call.
    suspend fun dailyChallenge(subject: Subject): DuelRef =
        if (subject == Subject.Aptitude) rpc("daily_challenge") else rpc("daily_challenge", params("p_subject" to subject.raw))
    // The Daily Puzzle: today's game and board, and posting your score (the first one counts).
    suspend fun dailyPuzzle(): PuzzleInfo = rpc("daily_puzzle")
    suspend fun submitPuzzle(game: PuzzleGame, score: Int): PuzzleInfo =
        rpc("daily_puzzle_submit", params("p_game" to game.name.lowercase(), "p_score" to maxOf(0, score)))
    // Sprint: three minutes, as many as you can, a weekly board. A null choice is a skip.
    suspend fun sprintStart(subject: SprintSubject): SprintState = rpc("sprint_start", params("p_subject" to subject.raw))
    suspend fun sprintAnswer(runId: String, idx: Int, choice: Int?): SprintAnswer =
        rpc("sprint_answer", params("p_run_id" to runId, "p_idx" to idx, "p_choice" to choice))
    suspend fun sprintFinish(runId: String): SprintState = rpc("sprint_finish", params("p_run_id" to runId))
    suspend fun sprintBoard(subject: SprintSubject): SprintBoard = rpc("sprint_board", params("p_subject" to subject.raw))
    suspend fun duel(id: String): Duel = rpc("get_duel", params("p_duel_id" to id))
    suspend fun nextQuestion(duelId: String): QuestionView {
        val obj = json.parseToJsonElement(call("next_question", params("p_duel_id" to duelId))).jsonObject
        return if (obj["done"]?.jsonPrimitive?.boolean == true) QuestionView.Done(obj["score"]?.jsonPrimitive?.int ?: 0)
        else QuestionView.Ask(json.decodeFromJsonElement<Question>(obj))
    }
    suspend fun submitAnswer(duelId: String, question: Int, choice: Int?): AnswerResult =
        rpc("submit_answer", params("p_duel_id" to duelId, "p_q_index" to question, "p_choice" to choice))

    // MARK: Challenges and live rooms

    suspend fun createChallenge(): NewChallenge = rpc("create_challenge")
    suspend fun shareCode(duelId: String): ShareCode = rpc("challenge_from_duel", params("p_duel_id" to duelId))
    suspend fun challenge(code: String): Challenge? = rpc("get_challenge", params("p_code" to code))
    suspend fun challengeStatus(code: String): ChallengeStatus? = rpc("challenge_status", params("p_code" to code))
    // p_client 2: this app shows code, so Coding duels are open to it.
    suspend fun joinChallenge(code: String): DuelRef = rpc("join_challenge", params("p_code" to code, "p_client" to 2))
    suspend fun createRoom(subject: Subject): RoomRef =
        if (subject == Subject.Aptitude) rpc("create_room") else rpc("create_room", params("p_subject" to subject.raw))
    suspend fun setRoomSubject(duelId: String, subject: Subject) { call("set_room_subject", params("p_duel_id" to duelId, "p_subject" to subject.raw)) }
    suspend fun joinRoom(code: String): JoinedRoom = rpc("join_room", params("p_code" to code, "p_client" to 2))
    suspend fun liveState(duelId: String): LiveState = rpc("live_state", params("p_duel_id" to duelId))
    suspend fun livePlayNow(duelId: String): DuelRef = rpc("live_play_now", params("p_duel_id" to duelId))
    suspend fun liveCancel(duelId: String) { call("live_cancel", params("p_duel_id" to duelId)) }
    suspend fun liveRematch(duelId: String): RoomRef = rpc("live_rematch", params("p_duel_id" to duelId))

    // MARK: Drives, Daily, sharing, feedback

    suspend fun myDrive(): Drive = rpc("my_drive")
    suspend fun setDrive(company: String?, on: String?): Drive = rpc("set_drive", params("p_company" to company, "p_drive_on" to on))
    suspend fun submitDriveResult(cleared: String, difficulty: String?): Drive =
        rpc("submit_drive_result", params("p_cleared" to cleared, "p_difficulty" to difficulty))
    suspend fun dailyDays(): List<String> = rpc("daily_days")
    suspend fun logShare(kind: ShareKind, channel: ShareChannel, duelId: String?) {
        call("log_share", params("p_kind" to kind.raw, "p_channel" to channel.raw, "p_duel_id" to duelId))
    }
    suspend fun sendFeedback(f: FeedbackDraft) {
        call("submit_feedback", params(
            "p_kind" to f.kind.raw, "p_message" to f.trimmedMessage, "p_email" to f.email, "p_platform" to "android",
            "p_context" to JsonObject(f.context.mapValues { JsonPrimitive(it.value) }),
        ))
    }

    // MARK: Account: a guest, or saved under an email (codes by email)

    private suspend fun user(): AuthUser {
        val t = token()
        return withContext(Dispatchers.IO) { raw.decodeFromString<AuthUser>(send("GET", "/auth/v1/user", null, t)) }
    }

    suspend fun info(): AccountInfo {
        val u = user()
        val email = u.email.orEmpty()
        return AccountInfo(u.isAnonymous, email.ifEmpty { null })
    }

    suspend fun sendSaveCode(email: String) {
        val t = token()
        try {
            withContext(Dispatchers.IO) { send("PUT", "/auth/v1/user", buildJsonObject { put("email", email) }.toString(), t) }
        } catch (e: AppError) {
            if (e.message?.contains("already", ignoreCase = true) == true) throw AppError("That email already has an account. Sign in with it instead.")
            throw e
        }
    }

    suspend fun confirmSaveCode(email: String, code: String) {
        val t = token()
        withContext(Dispatchers.IO) {
            send("POST", "/auth/v1/verify", buildJsonObject { put("type", "email_change"); put("email", email); put("token", code) }.toString(), t)
        }
        // A fresh token, so the server sees a saved account (friend duels).
        token(forceRefresh = true)
    }

    suspend fun sendSignInCode(email: String) {
        try {
            withContext(Dispatchers.IO) {
                send("POST", "/auth/v1/otp", buildJsonObject { put("email", email); put("create_user", false) }.toString(), null)
            }
        } catch (e: AppError) {
            if (Regex("signups not allowed|not found", RegexOption.IGNORE_CASE).containsMatchIn(e.message.orEmpty())) throw AppError("No saved account uses that email.")
            throw e
        }
    }

    suspend fun confirmSignInCode(email: String, code: String) {
        val s = withContext(Dispatchers.IO) {
            raw.decodeFromString<Session>(send("POST", "/auth/v1/verify", buildJsonObject { put("type", "email"); put("email", email); put("token", code) }.toString(), null))
        }
        lock.withLock { save(s) }
    }

    suspend fun signOut() {
        val t = session?.accessToken
        lock.withLock { save(null) }
        if (t != null) runCatching { withContext(Dispatchers.IO) { send("POST", "/auth/v1/logout", "{}", t) } }
    }

    // The session is cleared locally, since its user no longer exists.
    suspend fun deleteAccount() {
        call("delete_me")
        lock.withLock { save(null) }
    }
}
