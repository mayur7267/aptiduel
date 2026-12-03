package com.apticks.app.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.apticks.app.core.AppRouter
import com.apticks.app.core.AppTab
import com.apticks.app.core.OnboardingState
import com.apticks.app.core.Screen
import com.apticks.app.domain.College
import com.apticks.app.domain.Subject
import com.apticks.app.net.Api
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.util.Locale

// The first-launch intro: six pages, the fifth asking for a name and
// college so friends know who beat them (OnboardingViewModel.swift).
class OnboardingModel(private val api: Api, private val router: AppRouter, private val onboarding: OnboardingState) {
    enum class Page { Hello, Duel, Challenge, Climb, Name, Ready }

    var page by mutableStateOf(Page.Hello)
        private set
    var name by mutableStateOf("")
        private set
    var collegeId by mutableStateOf<Int?>(null)
    var colleges by mutableStateOf<List<College>>(emptyList())
        private set
    var saving by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var savedName: String? = null
    private var savedCollege: Int? = null

    fun updateName(v: String) { name = v.take(24) }

    val nameIsValid get() = name.trim().length >= 2
    val collegeName: String? get() = colleges.firstOrNull { it.id == collegeId }?.name
    val isLast get() = page == Page.Ready

    // Search for the college picker: the world list, with the phone's country as a hint.
    suspend fun searchColleges(query: String): List<College> = api.searchColleges(query, Locale.getDefault().country.ifEmpty { null })

    suspend fun addCollege(name: String, city: String?, country: String): College {
        val id = api.addCollege(name, city, country)
        return College(id, name, city, country, 0)
    }

    // A college found by search joins the list, so its name shows.
    fun remember(college: College) { if (colleges.none { it.id == college.id }) colleges = colleges + college }

    // Loads colleges, and the name if this account already has one.
    suspend fun prepare() = coroutineScope {
        val me = async { runCatching { api.me() }.getOrNull() }
        val list = async { runCatching { api.colleges() }.getOrNull() }
        val m = me.await()
        colleges = list.await() ?: emptyList()
        if (m != null && !m.hasGuestName && name.isEmpty()) { name = m.name; savedName = m.name }
        if (m != null && collegeId == null) { collegeId = m.collegeId; savedCollege = m.collegeId }
    }

    fun go(to: Page) { error = null; page = to }

    suspend fun next() {
        if (page == Page.Name && !saveProfile()) return
        Page.entries.getOrNull(page.ordinal + 1)?.let { go(it) }
    }

    fun back() { Page.entries.getOrNull(page.ordinal - 1)?.let { go(it) } }

    // Saves the name and college if they changed. Names are optional here.
    suspend fun saveProfile(): Boolean {
        val trimmed = name.trim()
        if (!nameIsValid || (trimmed == savedName && collegeId == savedCollege)) return true
        saving = true
        error = null
        return try {
            val me = api.updateProfile(trimmed, collegeId, null)
            savedName = me.name
            savedCollege = me.collegeId
            router.reload()
            true
        } catch (e: Exception) {
            error = e.message
            false
        } finally {
            saving = false
        }
    }

    sealed interface Exit {
        // The subject the newcomer picked for their first duel.
        data class Play(val subject: Subject) : Exit
        data object Explore : Exit
        data object SignIn : Exit
    }

    suspend fun finish(exit: Exit) {
        if (exit != Exit.SignIn) saveProfile()
        onboarding.finish()
        when (exit) {
            is Exit.Play -> router.open(if (exit.subject == Subject.Aptitude) Screen.Matchmaking(null) else Screen.SubjectMatch(exit.subject))
            Exit.Explore -> router.tab = AppTab.Home
            Exit.SignIn -> router.tab = AppTab.Profile
        }
    }
}
