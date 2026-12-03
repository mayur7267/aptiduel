package com.apticks.app.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.apticks.app.core.AppRouter
import com.apticks.app.domain.AccountInfo
import com.apticks.app.domain.College
import com.apticks.app.domain.DuelSummary
import com.apticks.app.domain.Me
import com.apticks.app.domain.Subject
import com.apticks.app.domain.SubjectRatings
import com.apticks.app.net.Api
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.util.Date
import java.util.Locale

// Name, college and batch (ProfileViewModel.swift).
class ProfileModel(private val api: Api, private val router: AppRouter) {
    companion object { val YEARS = (2024..2031).toList() }

    var me by mutableStateOf<Me?>(null)
        private set
    var colleges by mutableStateOf<List<College>>(emptyList())
        private set
    var duels by mutableStateOf<List<DuelSummary>>(emptyList())
        private set
    var subjects by mutableStateOf<SubjectRatings?>(null)
        private set
    var subject by mutableStateOf(Subject.Aptitude)
    var name by mutableStateOf("")
        private set
    var collegeId by mutableStateOf<Int?>(null)
    var gradYear by mutableStateOf<Int?>(null)
    var saving by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun updateName(v: String) { name = v.take(24) }

    val collegeName: String? get() = colleges.firstOrNull { it.id == collegeId }?.name

    suspend fun searchColleges(q: String) = api.searchColleges(q, Locale.getDefault().country.ifEmpty { null })
    suspend fun addCollege(name: String, city: String?, country: String): College = College(api.addCollege(name, city, country), name, city, country, 0)
    fun remember(c: College) { if (colleges.none { it.id == c.id }) colleges = colleges + c }

    // The chosen subject's rating (Aptitude's is the one on your profile).
    val rating: Int get() = if (subject == Subject.Aptitude) me?.rating ?: 1000 else subjects?.get(subject)?.rating ?: 1000

    // Rating after each rated duel in the chosen subject, oldest first, ending at today's rating.
    val ratingHistory: List<Int> get() {
        val rated = duels.filter { it.ratingAfter != null && !it.isReplay && (it.subject ?: Subject.Aptitude) == subject }
            .sortedBy { it.created?.time ?: 0L }
        val points = mutableListOf<Int>()
        rated.firstOrNull()?.ratingBefore?.let { points += it }
        points += rated.mapNotNull { it.ratingAfter }
        if (me != null && points.lastOrNull() != rating) points += rating
        return points
    }

    // Rating gained or lost over the last 7 days.
    val weekChange: Int get() {
        val weekAgo = Date().time - 7 * 86_400_000L
        return duels.filter { (it.created?.time ?: 0L) > weekAgo && !it.isReplay && (it.subject ?: Subject.Aptitude) == subject }
            .mapNotNull { d -> d.ratingAfter?.let { a -> d.ratingBefore?.let { a - it } } }.sum()
    }

    val winRate: Int? get() { val m = me ?: return null; return if (m.gamesPlayed > 0) Math.round(m.wins.toDouble() / m.gamesPlayed * 100).toInt() else null }
    val canSave get() = !saving && name.trim().length >= 2

    suspend fun load() = coroutineScope {
        try {
            val m = async { api.me() }
            val list = async { api.colleges() }
            val recent = async { runCatching { api.myDuels(30) }.getOrNull() }
            val ratings = async { runCatching { api.mySubjects() }.getOrNull() }
            val mm = m.await()
            me = mm
            colleges = list.await()
            duels = recent.await() ?: emptyList()
            subjects = ratings.await()
            name = if (mm.hasGuestName) "" else mm.name
            collegeId = mm.collegeId
            gradYear = mm.gradYear
            saved = false
            error = null
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
    }

    suspend fun save() {
        saving = true
        error = null
        try {
            me = api.updateProfile(name.trim(), collegeId, gradYear)
            saved = true
            // Home and the leaderboard pick up the new name and college.
            delay(900)
            router.reload()
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        saving = false
    }
}

// Saving a guest under an email, signing in, signing out and deleting (AccountViewModel.swift).
class AccountModel(private val api: Api, private val router: AppRouter) {
    var info by mutableStateOf<AccountInfo?>(null)
        private set
    var signingIn by mutableStateOf(false)
        private set
    var email by mutableStateOf("")
    var code by mutableStateOf("")
        private set
    var sent by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var askingToDelete by mutableStateOf(false)

    fun updateCode(v: String) { code = v.filter { it.isDigit() }.take(10) }

    private val trimmedEmail get() = email.trim()
    val canSend get() = !busy && trimmedEmail.contains("@")
    val canConfirm get() = !busy && code.length >= 6

    suspend fun load() { info = runCatching { api.info() }.getOrNull() }

    suspend fun sendCode() = run {
        if (signingIn) api.sendSignInCode(trimmedEmail) else api.sendSaveCode(trimmedEmail)
        sent = true
    }

    suspend fun confirm() = run {
        if (signingIn) api.confirmSignInCode(trimmedEmail, code) else api.confirmSaveCode(trimmedEmail, code)
        router.accountChanged()
        load()
    }

    fun useDifferentEmail() { sent = false; code = "" }
    fun switchMode() { signingIn = !signingIn; sent = false; code = ""; error = null }
    suspend fun signOut() = run { api.signOut(); router.accountChanged(); load() }
    suspend fun deleteAccount() = run { api.deleteAccount(); router.accountChanged(); load() }

    private suspend fun run(work: suspend () -> Unit) {
        busy = true
        error = null
        try { work() } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        busy = false
    }
}
