package com.tertiaryinfotech.tapcard.vm

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tertiaryinfotech.tapcard.model.AnalyticsSummary
import com.tertiaryinfotech.tapcard.model.AppScreen
import com.tertiaryinfotech.tapcard.model.Appointment
import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.DigitalCard
import com.tertiaryinfotech.tapcard.model.Lead
import com.tertiaryinfotech.tapcard.model.Task
import com.tertiaryinfotech.tapcard.model.UserSettings
import com.tertiaryinfotech.tapcard.net.AuthResult
import com.tertiaryinfotech.tapcard.net.AuthStore
import com.tertiaryinfotech.tapcard.net.SESSION_EXPIRED_MESSAGE
import com.tertiaryinfotech.tapcard.net.SessionExpiredException
import com.tertiaryinfotech.tapcard.net.TapcardApi
import com.tertiaryinfotech.tapcard.ocr.CardScanner
import com.tertiaryinfotech.tapcard.util.Appearance
import com.tertiaryinfotech.tapcard.util.AppearanceStore
import com.tertiaryinfotech.tapcard.util.CardLinks
import com.tertiaryinfotech.tapcard.util.CardParser
import com.tertiaryinfotech.tapcard.util.CardStore
import com.tertiaryinfotech.tapcard.util.QrMode
import com.tertiaryinfotech.tapcard.util.SettingsStore
import com.tertiaryinfotech.tapcard.widget.WidgetStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** A simple alert payload surfaced by the UI. */
data class AppAlert(val title: String, val message: String)

/** Which step of the passwordless email-OTP flow the auth screen is on. */
enum class AuthStep { EMAIL, CODE }

/** Why the scanner was opened: to digitize YOUR paper card, or to save a person you met. */
enum class ScanIntent { MY_CARD, CONTACT }

/**
 * Single source of truth for the app: holds the card list, the card being
 * edited/viewed, the active screen, auth state, and drives OCR + backend sync.
 *
 * When signed in, cards are backed by the shared web backend (two-way sync).
 * When signed out, the app works offline against local storage.
 */
class CardViewModel(app: Application) : AndroidViewModel(app) {

    private val store = CardStore(app)
    private val auth = AuthStore(app)
    private val settingsStore = SettingsStore(app)
    private val appearanceStore = AppearanceStore(app)
    private val json = Json { ignoreUnknownKeys = true }

    /** Light / Dark / System (Settings → Appearance). Per device, not synced. */
    var appearance by mutableStateOf(appearanceStore.load())
        private set

    fun chooseAppearance(value: Appearance) {
        appearance = value
        appearanceStore.save(value)
    }

    /**
     * Account preferences (country code, default QR). Cached locally and synced
     * with the web's /settings through `/api/mobile/settings`.
     */
    var settings by mutableStateOf(settingsStore.load())
        private set

    var screen by mutableStateOf(AppScreen.HOME)
        private set

    var cards by mutableStateOf<List<DigitalCard>>(emptyList())
        private set

    /** The card being edited (REVIEW) or shown (CARD). */
    var draft by mutableStateOf(DigitalCard())

    /** Leads captured from the user's web cards (server-backed; empty offline). */
    var leads by mutableStateOf<List<Lead>>(emptyList())
        private set

    /** People the user has saved (server-backed; empty offline). */
    var contacts by mutableStateOf<List<Contact>>(emptyList())
        private set

    var isPeopleLoading by mutableStateOf(false)
        private set

    /** Card-performance summary (server-backed; null until loaded). */
    var analytics by mutableStateOf<AnalyticsSummary?>(null)
        private set

    var isAnalyticsLoading by mutableStateOf(false)
        private set

    /** Planner: the signed-in user's tasks and appointments (server-backed). */
    var tasks by mutableStateOf<List<Task>>(emptyList())
        private set
    var appointments by mutableStateOf<List<Appointment>>(emptyList())
        private set
    var isPlannerLoading by mutableStateOf(false)
        private set

    /** Which draft field an AI request is currently generating ("bio"/"about"), or null. */
    var generatingField by mutableStateOf<String?>(null)
        private set

    var isScanning by mutableStateOf(false)
        private set

    var isPublishing by mutableStateOf(false)
        private set

    /** True while a create/update sync request is in flight. */
    var isSaving by mutableStateOf(false)
        private set

    var publishedUrl by mutableStateOf<String?>(null)

    var activeAlert by mutableStateOf<AppAlert?>(null)

    /** The card currently shown in the share bottom sheet, or null if closed. */
    var shareCard by mutableStateOf<DigitalCard?>(null)

    // ---- Auth state ----

    var token by mutableStateOf(auth.token)
        private set
    var authUserName by mutableStateOf(auth.userName)
        private set
    var authUserEmail by mutableStateOf(auth.userEmail)
        private set

    /** Whether the login/sign-up screen is showing. Defaults on when signed out. */
    var showAuth by mutableStateOf(auth.token == null)
        private set

    /**
     * While on the auth gate, whether to show the welcome landing page (vs the
     * actual sign-in / sign-up form). Blinq-style: land → choose Get started / Log in.
     */
    var authLanding by mutableStateOf(true)
        private set

    /** Whether the flow was entered via "Log in" (vs "Get started") — copy only. */
    var authStartInLogin by mutableStateOf(false)
        private set

    /** Current step of the passwordless flow: enter email → enter code. */
    var authStep by mutableStateOf(AuthStep.EMAIL)
        private set

    /** The email a code was sent to (carried into the verify step). */
    var authEmail by mutableStateOf("")
        private set

    var isAuthBusy by mutableStateOf(false)
        private set
    var authError by mutableStateOf<String?>(null)

    val isAuthenticated: Boolean get() = token != null

    /**
     * True while loading into the authenticated app — the "Hang tight!" splash is
     * shown while cards are fetched (on cold start when already signed in, and
     * right after a successful login). Logged-out users go straight to the welcome
     * page and never see it.
     */
    var isBooting by mutableStateOf(false)
        private set

    // ---- Biometric lock (Settings → Security) ----

    /** Whether the app locks behind fingerprint / face unlock on this device. */
    var biometricEnabled by mutableStateOf(auth.biometricEnabled)
        private set

    /** True while the signed-in app is hidden behind the unlock screen. */
    var isLocked by mutableStateOf(auth.biometricEnabled && auth.token != null)
        private set

    private var backgroundedAt = 0L

    /** Call only after a successful biometric prompt, so the lock can't be switched off by someone else. */
    fun setBiometricLock(enabled: Boolean) {
        auth.biometricEnabled = enabled
        biometricEnabled = enabled
        isLocked = false
    }

    fun unlock() {
        isLocked = false
    }

    fun onAppBackgrounded() {
        backgroundedAt = System.currentTimeMillis()
    }

    /**
     * Lock again once the app has been away for [LOCK_GRACE_MS]. The short grace
     * keeps the camera, photo picker and share sheet — which all leave the
     * activity for a moment — from throwing up the unlock screen mid-task.
     */
    fun onAppForegrounded() {
        val away = System.currentTimeMillis() - backgroundedAt
        if (biometricEnabled && token != null && backgroundedAt != 0L && away >= LOCK_GRACE_MS) {
            isLocked = true
        }
        backgroundedAt = 0L
    }

    // ---- Session expiry ----

    /**
     * A contact that was being saved when the session expired. Its form reopens
     * after sign-in, so a scan or anything typed is never lost.
     */
    var pendingContact by mutableStateOf(
        auth.pendingContact?.let { runCatching { json.decodeFromString<Contact>(it) }.getOrNull() },
    )
        private set

    private fun stashPendingContact(contact: Contact?) {
        pendingContact = contact
        auth.pendingContact = contact?.let { json.encodeToString(it) }
    }

    /**
     * The server answered 401: the 30-day token has expired or been revoked.
     * End the session and return to sign-in with a plain explanation. Cards and
     * settings already on screen stay cached; only the token goes.
     */
    private fun handleSessionExpired() {
        if (token == null) return
        auth.clearToken()
        token = null
        isLocked = false
        isBooting = false
        isSaving = false
        isPublishing = false
        shareCard = null
        activeAlert = null
        resetOtpFlow()
        authStartInLogin = true
        authLanding = false
        authError = SESSION_EXPIRED_MESSAGE
        showAuth = true
    }

    /** An alert for a failed call — silent when it failed because the session ended. */
    private fun alertFailure(title: String, error: Throwable, fallback: String = "Please try again.") {
        if (error is SessionExpiredException) return
        activeAlert = AppAlert(title, error.message ?: fallback)
    }

    init {
        TapcardApi.onSessionExpired = {
            viewModelScope.launch(Dispatchers.Main.immediate) { handleSessionExpired() }
        }
        val t = token
        if (t != null) enterAppWithSplash(t, renew = true) else updateCards(store.allCards())
    }

    override fun onCleared() {
        TapcardApi.onSessionExpired = null
        super.onCleared()
    }

    /**
     * Show the splash while the initial card fetch validates the session. On a
     * cold start ([renew]) the stored token is first swapped for a fresh one, so
     * the session slides forward instead of dying 30 days after the last login.
     */
    private fun enterAppWithSplash(startToken: String, renew: Boolean = false) {
        isBooting = true
        viewModelScope.launch {
            var active = startToken
            if (renew) {
                val renewed = try {
                    TapcardApi.refreshToken(startToken)
                } catch (_: SessionExpiredException) {
                    return@launch // handleSessionExpired() already sent us to sign-in
                }
                if (renewed != null && token == startToken) {
                    active = renewed.token
                    auth.save(active, renewed.name ?: authUserName, renewed.email ?: authUserEmail)
                    token = active
                    renewed.name?.let { authUserName = it }
                    renewed.email?.let { authUserEmail = it }
                }
            }
            refreshSettings()
            TapcardApi.fetchCards(active)
                .onSuccess { updateCards(it) }
                .onFailure { if (cards.isEmpty()) updateCards(store.allCards()) }
            // Floor the splash so a fast fetch doesn't flash the mark on/off.
            delay(BOOT_MIN_MS)
            isBooting = false
            reopenPendingContact()
        }
    }

    /** After signing back in, reopen the contact that couldn't be saved. */
    private fun reopenPendingContact() {
        val pending = pendingContact ?: return
        if (token == null) return
        contactDraft = pending
        contactRestored = true
        screen = AppScreen.CONTACT_REVIEW
    }

    private fun reload() {
        val t = token
        if (t != null) refreshFromServer() else updateCards(store.allCards())
    }

    private fun refreshFromServer() {
        val t = token ?: return
        refreshSettings()
        viewModelScope.launch {
            TapcardApi.fetchCards(t).onSuccess { updateCards(it) }
        }
    }

    // ---- Synced settings ----

    /** Pulls the latest preferences — picks up changes made on the web. */
    fun refreshSettings() {
        val t = token ?: return
        viewModelScope.launch {
            TapcardApi.fetchSettings(t).onSuccess(::applySettings)
        }
    }

    private fun applySettings(value: UserSettings) {
        settings = value
        settingsStore.save(value)
    }

    fun setCountryCode(code: String) =
        updateSettings(settings.copy(countryCode = code)) { TapcardApi.updateSettings(it, countryCode = code) }

    fun setDefaultQrMode(mode: QrMode) =
        updateSettings(settings.copy(qrMode = mode.serverValue)) { TapcardApi.updateSettings(it, qrMode = mode.serverValue) }

    /** Your own WhatsApp contact link ("https://wa.me/qr/…"), or "" to go back to the chat QR. */
    fun setWhatsappQr(link: String) =
        updateSettings(settings.copy(whatsappQr = link)) { TapcardApi.updateSettings(it, whatsappQr = link) }

    /** Optimistic: applies locally at once, then syncs; rolls back if the server refuses. */
    private fun updateSettings(next: UserSettings, push: suspend (String) -> Result<UserSettings>) {
        val previous = settings
        applySettings(next)
        val t = token ?: return
        viewModelScope.launch {
            push(t)
                .onSuccess(::applySettings)
                .onFailure {
                    applySettings(previous)
                    alertFailure("Couldn't save setting", it, "Please check your connection.")
                }
        }
    }

    /**
     * Changes a card's theme + accent straight from Settings, without opening the
     * editor. Signed in, the change syncs to the web card immediately.
     */
    fun updateCardDesign(card: DigitalCard, theme: String, accentColor: Long) =
        updateCardInPlace(card, card.copy(theme = theme, accentColor = accentColor), "Couldn't update design")

    /**
     * Saves a change to a card without opening the editor — a design tap in
     * Settings, a LinkedIn profile or WhatsApp number added from the QR panel,
     * or a custom banner removed. Applied at once, rolled back if the sync fails.
     */
    fun updateCardInPlace(card: DigitalCard, updated: DigitalCard, errorTitle: String = "Couldn't save your card") {
        if (shareCard?.id == card.id) shareCard = updated
        updateCards(cards.map { if (it.id == card.id) updated else it })
        if (draft.id == card.id) draft = updated
        val t = token
        if (t == null || updated.createdAtEpoch == 0L) {
            if (t == null) store.save(updated)
            return
        }
        viewModelScope.launch {
            TapcardApi.updateCard(t, updated)
                .onFailure {
                    updateCards(cards.map { c -> if (c.id == card.id) card else c })
                    if (draft.id == card.id) draft = card
                    alertFailure(errorTitle, it, "Please check your connection.")
                }
        }
    }

    /** Updates the card list and keeps the home-screen widget's card in sync. */
    private fun updateCards(list: List<DigitalCard>) {
        cards = list
        WidgetStore.savePrimary(getApplication(), list.firstOrNull())
    }

    /** Reloads the leads inbox + saved contacts from the backend. */
    fun refreshPeople() {
        val t = token ?: return
        isPeopleLoading = true
        viewModelScope.launch {
            TapcardApi.fetchLeads(t).onSuccess { leads = it }
            TapcardApi.fetchContacts(t).onSuccess { contacts = it }
            isPeopleLoading = false
        }
    }

    // ---- Navigation ----

    fun goHome() {
        reload()
        screen = AppScreen.HOME
    }

    /** Why the current scan was started — drives where a scanned card lands. */
    var scanIntent by mutableStateOf(ScanIntent.CONTACT)
        private set

    /** Scan tab: capture someone you met → save to Contacts. */
    fun startScan() {
        scanIntent = ScanIntent.CONTACT
        screen = AppScreen.SCAN
    }

    /** "Create your first card": scan your own paper card to prefill YOUR card. */
    fun scanForMyCard() {
        scanIntent = ScanIntent.MY_CARD
        screen = AppScreen.SCAN
    }

    /** Where a scanned card should land, based on why the scanner was opened. */
    private fun scanDestination(): AppScreen =
        if (scanIntent == ScanIntent.MY_CARD) AppScreen.REVIEW else AppScreen.CONTACT_REVIEW

    /** Home's camera button, once you have a card: "whose card is this?" → the chosen scan. */
    fun scanFor(intent: ScanIntent) {
        scanIntent = intent
        screen = AppScreen.SCAN
    }

    fun startManualEntry() {
        draft = DigitalCard()
        screen = AppScreen.REVIEW
    }

    /**
     * True when the contact-review screen was opened for MANUAL entry (blank,
     * editable) rather than from a scan (populated, read-only).
     */
    var contactManualEntry by mutableStateOf(false)
        private set

    /**
     * The contact on the review form: pre-filled from a scan, blank for manual
     * entry, or restored after the session expired mid-save. Always editable.
     */
    var contactDraft by mutableStateOf(Contact())

    /** True when [contactDraft] came back from an interrupted save (shows a short note). */
    var contactRestored by mutableStateOf(false)
        private set

    /** Leave the contact form without saving; a restored draft is dropped for good. */
    fun discardContactDraft() {
        val wasRestored = contactRestored
        stashPendingContact(null)
        contactRestored = false
        contactDraft = Contact()
        if (wasRestored) openContacts() else startScan()
    }

    /**
     * "Enter manually" from the scanner. Manual entry needs an editable form:
     *  • MY_CARD  → the card editor (build your own card)
     *  • CONTACT  → the contact-review screen in editable mode
     * (Scanned data, by contrast, lands on the same screen read-only.)
     */
    fun enterScannedManually() {
        draft = DigitalCard()
        if (scanIntent == ScanIntent.MY_CARD) {
            screen = AppScreen.REVIEW
        } else {
            contactManualEntry = true
            contactRestored = false
            contactDraft = Contact()
            screen = AppScreen.CONTACT_REVIEW
        }
    }

    fun openCard(card: DigitalCard) {
        draft = card
        screen = AppScreen.CARD
    }

    fun editDraft() {
        screen = AppScreen.REVIEW
    }

    fun openContacts() {
        refreshPeople()
        screen = AppScreen.CONTACTS
    }

    fun openAnalytics() {
        refreshAnalytics()
        screen = AppScreen.ANALYTICS
    }

    // ---- Planner (tasks + appointments) ----

    fun openPlanner() {
        refreshPlanner()
        screen = AppScreen.PLANNER
    }

    fun refreshPlanner() {
        val t = token ?: return
        isPlannerLoading = true
        viewModelScope.launch {
            TapcardApi.fetchTasks(t).onSuccess { tasks = it }
            TapcardApi.fetchAppointments(t).onSuccess { appointments = it }
            isPlannerLoading = false
        }
    }

    fun addTask(title: String, type: String, dueAt: String?) {
        val t = token ?: return
        if (title.isBlank()) {
            activeAlert = AppAlert("Title needed", "Give the task a title first.")
            return
        }
        viewModelScope.launch {
            TapcardApi.createTask(t, title, type, dueAt)
                .onSuccess { refreshPlanner() }
                .onFailure { alertFailure("Couldn't add task", it, "Please try again.") }
        }
    }

    /** Edit a task's title / type / due date. */
    fun editTask(task: Task, title: String, type: String, dueAt: String?) {
        val t = token ?: return
        if (title.isBlank()) {
            activeAlert = AppAlert("Title needed", "Give the task a title first.")
            return
        }
        viewModelScope.launch {
            TapcardApi.updateTask(t, task.id, title, type, dueAt)
                .onSuccess { refreshPlanner() }
                .onFailure { alertFailure("Couldn't update task", it, "Please try again.") }
        }
    }

    /** Optimistically flip a task between DONE and TODO. */
    fun toggleTask(task: Task) {
        val t = token ?: return
        val next = if (task.isDone) "TODO" else "DONE"
        tasks = tasks.map { if (it.id == task.id) it.copy(status = next) else it }
        viewModelScope.launch {
            TapcardApi.setTaskStatus(t, task.id, next).onFailure { refreshPlanner() }
        }
    }

    fun removeTask(task: Task) {
        val t = token ?: return
        tasks = tasks.filterNot { it.id == task.id }
        viewModelScope.launch {
            TapcardApi.deleteTask(t, task.id).onFailure { refreshPlanner() }
        }
    }

    fun addAppointment(name: String, email: String?, startAt: String, endAt: String, notes: String?) {
        val t = token ?: return
        if (name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name for this appointment.")
            return
        }
        viewModelScope.launch {
            TapcardApi.createAppointment(t, name, email, startAt, endAt, notes)
                .onSuccess { refreshPlanner() }
                .onFailure { alertFailure("Couldn't add", it, "Please try again.") }
        }
    }

    fun editAppointment(appt: Appointment, name: String, email: String?, startAt: String, endAt: String, notes: String?) {
        val t = token ?: return
        if (name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name for this appointment.")
            return
        }
        viewModelScope.launch {
            TapcardApi.updateAppointment(t, appt.id, name, email, startAt, endAt, notes)
                .onSuccess { refreshPlanner() }
                .onFailure { alertFailure("Couldn't save", it, "Please try again.") }
        }
    }

    fun removeAppointment(appt: Appointment) {
        val t = token ?: return
        appointments = appointments.filterNot { it.id == appt.id }
        viewModelScope.launch {
            TapcardApi.deleteAppointment(t, appt.id).onFailure { refreshPlanner() }
        }
    }

    fun openSettings() {
        screen = AppScreen.SETTINGS
    }

    /** Opens the share bottom sheet for [card]. */
    fun openShare(card: DigitalCard) {
        shareCard = card
    }

    fun dismissShare() {
        shareCard = null
    }

    /** Reloads the card-performance summary from the backend. */
    fun refreshAnalytics() {
        val t = token ?: return
        isAnalyticsLoading = true
        viewModelScope.launch {
            TapcardApi.fetchAnalytics(t).onSuccess { analytics = it }
            isAnalyticsLoading = false
        }
    }

    // ---- People (leads + contacts) ----

    /** Saves a contact by hand, then refreshes the list. Requires sign-in. */
    fun addContact(contact: Contact) {
        val t = token ?: return
        if (contact.name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name before saving this contact.")
            return
        }
        viewModelScope.launch {
            TapcardApi.createContact(t, contact)
                .onSuccess { refreshPeople() }
                .onFailure {
                    if (it is SessionExpiredException) stashPendingContact(contact)
                    alertFailure("Couldn't save", it, "Please try again.")
                }
        }
    }

    /** Saves edits to an existing contact (synced to the web CRM). */
    fun updateContact(contact: Contact) {
        val t = token ?: return
        if (contact.name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name before saving this contact.")
            return
        }
        viewModelScope.launch {
            TapcardApi.updateContact(t, contact)
                .onSuccess { saved ->
                    contacts = contacts.map { if (it.id == saved.id) saved else it }
                }
                .onFailure {
                    if (it is SessionExpiredException) stashPendingContact(contact)
                    alertFailure("Couldn't save", it, "Please try again.")
                }
        }
    }

    fun deleteContact(contact: Contact) {
        val t = token ?: return
        viewModelScope.launch {
            TapcardApi.deleteContact(t, contact.id)
                .onSuccess { refreshPeople() }
                .onFailure { alertFailure("Couldn't delete", it, "Please try again.") }
        }
    }

    /** Converts a captured lead into a saved contact, then dismisses the lead. */
    fun saveLeadAsContact(lead: Lead) {
        val t = token ?: return
        viewModelScope.launch {
            TapcardApi.createContact(t, lead.toContact())
                .onSuccess {
                    TapcardApi.deleteLead(t, lead.id)
                    refreshPeople()
                }
                .onFailure { alertFailure("Couldn't save", it, "Please try again.") }
        }
    }

    fun dismissLead(lead: Lead) {
        val t = token ?: return
        viewModelScope.launch {
            TapcardApi.deleteLead(t, lead.id)
                .onSuccess { refreshPeople() }
                .onFailure { alertFailure("Couldn't dismiss", it, "Please try again.") }
        }
    }

    // ---- Auth actions ----

    fun openAuth() {
        authError = null
        authLanding = true
        showAuth = true
    }

    /** From the welcome landing → open the email step (sign-up framing). */
    fun beginSignUp() {
        resetOtpFlow()
        authStartInLogin = false
        authLanding = false
    }

    /** From the welcome landing → open the email step (login framing). */
    fun beginLogin() {
        resetOtpFlow()
        authStartInLogin = true
        authLanding = false
    }

    /** From the form's back arrow → return to the welcome landing. */
    fun backToWelcome() {
        authError = null
        authLanding = true
    }

    private fun resetOtpFlow() {
        authStep = AuthStep.EMAIL
        authEmail = ""
        authError = null
        isAuthBusy = false
    }

    private val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    /** Step 1 — email a 6-digit code, then advance to the code step. */
    fun requestOtp(email: String) {
        val trimmed = email.trim()
        if (!emailRegex.matches(trimmed)) {
            authError = "Enter a valid email address."
            return
        }
        isAuthBusy = true
        authError = null
        viewModelScope.launch {
            TapcardApi.requestOtp(trimmed)
                .onSuccess {
                    authEmail = trimmed
                    authStep = AuthStep.CODE
                    isAuthBusy = false
                }
                .onFailure {
                    authError = it.message ?: "Couldn't send the code. Try again."
                    isAuthBusy = false
                }
        }
    }

    /** Step 2 — verify the code (and name for new accounts) → sign in. */
    fun verifyOtp(code: String, name: String? = null) {
        if (code.trim().length < 4) {
            authError = "Enter the code from your email."
            return
        }
        isAuthBusy = true
        authError = null
        viewModelScope.launch {
            TapcardApi.verifyOtp(authEmail, code.trim(), name?.takeIf { it.isNotBlank() })
                .onSuccess { onAuthSuccess(it) }
                .onFailure {
                    authError = it.message ?: "That code didn't work."
                    isAuthBusy = false
                }
        }
    }

    /** Re-send a fresh code to the same email. */
    fun resendOtp() {
        if (authEmail.isNotBlank()) requestOtp(authEmail)
    }

    /** Back arrow on the code step → return to the email step. */
    fun backToEmailStep() {
        authStep = AuthStep.EMAIL
        authError = null
        isAuthBusy = false
    }

    // ---- Google sign-in ----

    /**
     * Completes sign-in with a Google ID token from the system account picker
     * (see [com.tertiaryinfotech.tapcard.net.requestGoogleIdToken]). Same flow as
     * OTP/password: a new Google account is created server-side, an existing one
     * signs straight in.
     */
    fun signInWithGoogle(idToken: String) {
        isAuthBusy = true
        authError = null
        viewModelScope.launch {
            TapcardApi.googleSignIn(idToken, null)
                .onSuccess { onAuthSuccess(it) }
                .onFailure {
                    authError = it.message ?: "Google sign-in failed. Try again."
                    isAuthBusy = false
                }
        }
    }

    // ---- Password auth ----

    /** Create a new account with name + email + password. */
    fun signUpWithPassword(name: String, email: String, password: String) {
        val e = email.trim()
        if (name.isBlank()) { authError = "Enter your name."; return }
        if (!emailRegex.matches(e)) { authError = "Enter a valid email address."; return }
        if (password.length < 6) { authError = "Use a password of at least 6 characters."; return }
        isAuthBusy = true
        authError = null
        viewModelScope.launch {
            TapcardApi.register(name.trim(), e, password)
                .onSuccess { onAuthSuccess(it) }
                .onFailure {
                    authError = it.message ?: "Couldn't create your account. Try again."
                    isAuthBusy = false
                }
        }
    }

    /** Log in with email + password. */
    fun logInWithPassword(email: String, password: String) {
        val e = email.trim()
        if (!emailRegex.matches(e)) { authError = "Enter a valid email address."; return }
        if (password.isBlank()) { authError = "Enter your password."; return }
        isAuthBusy = true
        authError = null
        viewModelScope.launch {
            TapcardApi.login(e, password)
                .onSuccess { onAuthSuccess(it) }
                .onFailure {
                    authError = it.message ?: "Invalid email or password."
                    isAuthBusy = false
                }
        }
    }

    private fun onAuthSuccess(result: AuthResult) {
        // A new sign-in replaces any lock set up for the previous session.
        auth.biometricEnabled = false
        biometricEnabled = false
        isLocked = false
        activeAlert = null
        auth.save(result.token, result.name, result.email)
        token = result.token
        authUserName = result.name
        authUserEmail = result.email
        isAuthBusy = false
        authError = null
        showAuth = false
        screen = AppScreen.HOME
        // Show "Hang tight!" while the freshly signed-in account's cards load.
        enterAppWithSplash(result.token)
    }

    fun logout() {
        auth.clear()
        biometricEnabled = false
        isLocked = false
        pendingContact = null
        contactRestored = false
        token = null
        authUserName = null
        authUserEmail = null
        updateCards(store.allCards())
        leads = emptyList()
        contacts = emptyList()
        analytics = null
        screen = AppScreen.HOME
        // Return to the welcome landing page, not the offline home.
        authLanding = true
        showAuth = true
    }

    /** Permanently deletes the signed-in account, then drops back to the offline home. */
    fun deleteAccount() {
        val email = authUserEmail ?: return
        val authToken = token ?: return
        viewModelScope.launch {
            TapcardApi.deleteAccount(authToken, email)
                .onSuccess { logout() }
                .onFailure { alertFailure("Couldn't delete account", it, "Please try again.") }
        }
    }

    // ---- AI text generation ----

    /**
     * Drafts the given [field] ("bio" or "about") from the current name/title/company
     * via the backend AI, writing the result straight into the draft. Requires sign-in.
     */
    fun generateField(field: String) {
        val t = token
        if (t == null) {
            activeAlert = AppAlert(
                "Sign in for AI",
                "Writing with AI needs a Tapcard account. Sign in, then try again.",
            )
            return
        }
        if (draft.name.isBlank()) {
            activeAlert = AppAlert("Add a name first", "The AI needs at least a name to write from.")
            return
        }
        if (generatingField != null) return
        generatingField = field
        viewModelScope.launch {
            val result = TapcardApi.generateText(t, field, draft.name, draft.title, draft.company)
            generatingField = null
            result.onSuccess { text ->
                draft = when (field) {
                    "about" -> draft.copy(about = text)
                    else -> draft.copy(bio = text)
                }
            }.onFailure {
                alertFailure("AI couldn't write that", it, "Please try again.")
            }
        }
    }

    // ---- Scanning ----

    /**
     * A QR / barcode was detected live from the camera stream — go straight to
     * review with its details. Guarded so late frames can't re-trigger after we
     * navigate away from the scanner.
     */
    fun onScannedCard(card: DigitalCard) {
        if (screen != AppScreen.SCAN) return
        contactManualEntry = false
        isScanning = true
        viewModelScope.launch {
            val enriched = enrichIfTapcardLink(card)
            isScanning = false
            draft = enriched
            contactRestored = false
            contactDraft = enriched.toContact()
            screen = scanDestination()
        }
    }

    /**
     * If a scanned QR was really a Tapcard web-card link (…/c/slug), pull the full
     * card from the backend so the review shows the person's real details — not
     * just the bare URL. Falls back to the original card if the lookup fails.
     */
    private suspend fun enrichIfTapcardLink(card: DigitalCard): DigitalCard {
        val slug = Regex("/c/([A-Za-z0-9_-]+)").find(card.website)?.groupValues?.get(1)
            ?: return card
        return TapcardApi.fetchPublicCard(slug).getOrNull() ?: card
    }

    fun onImageCaptured(uri: Uri) {
        contactManualEntry = false
        isScanning = true
        viewModelScope.launch {
            val result = runCatching {
                // Universal scan: try a QR/barcode first (vCard/MECARD/profile link),
                // then fall back to reading the printed text (OCR).
                val base = CardScanner.scanCardFromQr(getApplication(), uri)
                    ?: CardParser.parse(
                        withContext(Dispatchers.Default) { CardScanner.recognize(getApplication(), uri) },
                    )
                // If it was a Tapcard link, pull the full card behind that slug.
                enrichIfTapcardLink(base)
            }
            isScanning = false
            result.onSuccess { parsed ->
                draft = if (parsed.isBlank) {
                    activeAlert = AppAlert(
                        "No text found",
                        "Couldn't read any details from that photo. Try again with better lighting, or fill the card in by hand.",
                    )
                    DigitalCard()
                } else {
                    parsed
                }
                contactRestored = false
                contactDraft = draft.toContact()
                screen = scanDestination()
            }.onFailure {
                alertFailure("Scan failed", it, "Could not process the image.")
                draft = DigitalCard()
                contactRestored = false
                contactDraft = Contact()
                screen = scanDestination()
            }
        }
    }

    /** Saves a scanned person to Contacts, then jumps to the Contacts list. */
    fun saveScannedContact(contact: Contact) {
        val t = token ?: run {
            activeAlert = AppAlert("Sign in needed", "Sign in to save contacts to your account.")
            return
        }
        if (contact.name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name before saving this contact.")
            return
        }
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            // A restored draft of an existing contact is an edit, not a second copy.
            val result = if (contact.id.isBlank()) TapcardApi.createContact(t, contact)
            else TapcardApi.updateContact(t, contact)
            result
                .onSuccess {
                    isSaving = false
                    stashPendingContact(null)
                    contactRestored = false
                    contactDraft = Contact()
                    refreshPeople()
                    screen = AppScreen.CONTACTS
                }
                .onFailure {
                    isSaving = false
                    // Keep what was scanned or typed; the form reopens after sign-in.
                    if (it is SessionExpiredException) stashPendingContact(contact)
                    alertFailure("Couldn't save", it, "Please try again.")
                }
        }
    }

    // ---- Persistence (local or synced) ----

    fun saveDraft(now: Long) {
        if (draft.isBlank) {
            activeAlert = AppAlert("Nothing to save", "Add at least a name, phone or email first.")
            return
        }

        val t = token
        if (t == null) {
            // Offline: save locally (existing behavior).
            val toSave = if (draft.createdAtEpoch == 0L) draft.copy(createdAtEpoch = now) else draft
            draft = toSave
            store.save(toSave)
            reload()
            screen = AppScreen.CARD
            return
        }

        // Signed in: sync to the backend. A name is required server-side.
        if (draft.name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name before saving this card.")
            return
        }
        if (isSaving) return
        isSaving = true
        val isNew = draft.createdAtEpoch == 0L
        viewModelScope.launch {
            val result = if (isNew) TapcardApi.createCard(t, draft) else TapcardApi.updateCard(t, draft)
            isSaving = false
            result.onSuccess { saved ->
                draft = saved
                refreshFromServer()
                screen = AppScreen.CARD
            }.onFailure {
                alertFailure("Couldn't save", it, "Please check your connection and try again.")
            }
        }
    }

    fun deleteCard(card: DigitalCard) {
        val t = token
        if (t == null) {
            store.delete(card.id)
            reload()
            if (draft.id == card.id) screen = AppScreen.HOME
            return
        }
        viewModelScope.launch {
            TapcardApi.deleteCard(t, card.id)
                .onSuccess {
                    refreshFromServer()
                    if (draft.id == card.id) screen = AppScreen.HOME
                }
                .onFailure {
                    alertFailure("Couldn't delete", it, "Please try again.")
                }
        }
    }

    // ---- Web publishing (onboard) ----

    fun publishDraft() {
        val card = draft
        if (card.name.isBlank()) {
            activeAlert = AppAlert("Name needed", "Add a name before publishing this card to the web.")
            return
        }
        if (card.email.isBlank()) {
            activeAlert = AppAlert(
                "Email needed",
                "Publishing creates a live web card and an account, which needs a valid email address. Add one to the card first.",
            )
            return
        }
        if (isPublishing) return

        isPublishing = true
        viewModelScope.launch {
            val result = TapcardApi.publish(token, card)
            isPublishing = false
            result
                .onSuccess { publishedUrl = it.url }
                .onFailure {
                    alertFailure("Couldn't publish", it, "Please check your internet connection and try again.")
                }
        }
    }

    fun dismissPublished() {
        publishedUrl = null
    }

    private companion object {
        /** Minimum time the boot splash stays up, so it never flashes on a fast path. */
        const val BOOT_MIN_MS = 800L

        /** How long the app can be in the background before the biometric lock re-engages. */
        const val LOCK_GRACE_MS = 60_000L
    }
}