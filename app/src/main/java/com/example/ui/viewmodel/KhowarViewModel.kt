package com.example.ui.viewmodel

import com.example.data.AccountSessionGuard
import com.example.account.FirebaseAccountGateway
import com.example.account.ManagedPasswordFlow
import com.example.account.PreferencesPendingSignUpStore
import com.example.account.SignUpFlow

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAssistanceService
import com.example.ai.AiSuggestionResult
import com.example.audio.AudioPlayerHelper
import com.example.audio.AudioRecorderHelper
import com.example.data.local.AppDatabase
import com.example.data.model.*
import com.example.data.repository.DatasetStatistics
import com.example.data.repository.KhowarRepository
import com.example.data.repository.RbacRemoteService
import com.example.ui.i18n.AppLanguage
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.tasks.await
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.example.data.remote.DatasetSyncWorker
import com.example.data.remote.DatasetCodec

enum class AppScreen {
    HOME,
    EXPLORE,
    CONTRIBUTE,
    CONTRIBUTE_FORM,
    VALIDATE,
    STATS,
    RESEARCH,
    DOCS,
    PROFILE,
    SYNC_CENTER,
    AUTH
}

enum class AuthMode { SIGN_IN, SIGN_UP }

/** A message for the sign-in page; [key] is a localization key. */
data class AuthMessage(val key: String, val isError: Boolean)

enum class ExploreTab {
    ALL,
    WORDS,
    SENTENCES,
    SPEECH,
    STORIES,
    KNOWLEDGE,
    IMAGES
}

enum class ContributeTab {
    WORD,
    SENTENCE,
    VOICE,
    STORY,
    KNOWLEDGE,
    IMAGE
}

class KhowarViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application, viewModelScope)
    val repository = KhowarRepository(database)
    private val rbacRemoteService by lazy { RbacRemoteService() }
    private val firebaseAuth: FirebaseAuth? = if (FirebaseApp.getApps(application).isNotEmpty()) FirebaseAuth.getInstance() else null
    private val accountGateway by lazy { firebaseAuth?.let { FirebaseAccountGateway(it, repository, rbacRemoteService) } }
    private val signUpFlow by lazy { accountGateway?.let { SignUpFlow(it, PreferencesPendingSignUpStore(application)) } }
    private var signUpRunning = false
    private val errorHandler = CoroutineExceptionHandler { _, error -> _statusMessage.value = error.message ?: "Operation failed. Please retry." }

    val audioRecorder = AudioRecorderHelper(application)
    val audioPlayer = AudioPlayerHelper()

    // Navigation & App Settings
    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()
    private val _aboutTab = MutableStateFlow("MISSION")
    val aboutTab: StateFlow<String> = _aboutTab.asStateFlow()
    private var aboutReturnScreen: AppScreen = AppScreen.HOME
    private val _contributorConsentAccepted = MutableStateFlow(false)
    val contributorConsentAccepted: StateFlow<Boolean> = _contributorConsentAccepted.asStateFlow()

    // Sign-in page
    private val _authMode = MutableStateFlow(AuthMode.SIGN_IN)
    val authMode: StateFlow<AuthMode> = _authMode.asStateFlow()
    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()
    private val _authMessage = MutableStateFlow<AuthMessage?>(null)
    val authMessage: StateFlow<AuthMessage?> = _authMessage.asStateFlow()
    private var authReturnScreen = AppScreen.HOME
    private val _managedPasswordRequired = MutableStateFlow(false)
    val managedPasswordRequired: StateFlow<Boolean> = _managedPasswordRequired.asStateFlow()
    private val _passwordChangeBusy = MutableStateFlow(false)
    val passwordChangeBusy: StateFlow<Boolean> = _passwordChangeBusy.asStateFlow()
    private val _passwordChangeErrorKey = MutableStateFlow<String?>(null)
    val passwordChangeErrorKey: StateFlow<String?> = _passwordChangeErrorKey.asStateFlow()

    private val _currentLanguage = MutableStateFlow(AppLanguage.entries.firstOrNull { it.code == application.getSharedPreferences("settings", 0).getString("language", "en") } ?: AppLanguage.ENGLISH)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(application.getSharedPreferences("settings", 0).getBoolean("dark", true))
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // User Profile & Authentication
    val currentUser: StateFlow<User?> = repository.currentUser

    // Dataset Live Calculated Stats
    val statistics: StateFlow<DatasetStatistics> = repository.datasetStatistics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DatasetStatistics())

    // Explore Screen State
    private val _exploreTab = MutableStateFlow(ExploreTab.ALL)
    val exploreTab: StateFlow<ExploreTab> = _exploreTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedDialectFilter = MutableStateFlow("All")
    val selectedDialectFilter: StateFlow<String> = _selectedDialectFilter.asStateFlow()

    private val _selectedPosFilter = MutableStateFlow<PartOfSpeech?>(null)
    val selectedPosFilter: StateFlow<PartOfSpeech?> = _selectedPosFilter.asStateFlow()

    private data class SearchOptions(val limit:Int,val query:String,val dialect:String)
    private fun pattern(text:String) = "%" + text.replace("\\","\\\\").replace("%","\\%").replace("_","\\_") + "%"
    private val visibleLimit = MutableStateFlow(200)
    private val searchOptions = combine(visibleLimit,_searchQuery,_selectedDialectFilter) { limit,query,dialect -> SearchOptions(limit,query,dialect) }

    fun loadMoreRecords() { visibleLimit.value += 200 }

    // Data streams
    /** The word-type filter only narrows the Words tab, where its chips are shown. */
    private val lexiconPartOfSpeech = combine(_exploreTab, _selectedPosFilter) { tab, pos -> pos.takeIf { tab == ExploreTab.WORDS } }
    val approvedLexicon = combine(searchOptions, lexiconPartOfSpeech, ::Pair).flatMapLatest { (options, pos) -> val latin=com.example.data.KhowarNormalizer.normalizeTransliteration(options.query); database.lexiconDao().searchApproved(pattern(com.example.data.KhowarNormalizer.normalizeKhowarText(options.query)),pattern(latin),latin.isNotEmpty(),options.dialect,pos?.name,options.limit) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val approvedSentences = searchOptions.flatMapLatest { options -> val latin=com.example.data.KhowarNormalizer.normalizeTransliteration(options.query); database.sentenceDao().searchApproved(pattern(com.example.data.KhowarNormalizer.normalizeKhowarText(options.query)),pattern(latin),latin.isNotEmpty(),options.dialect,options.limit) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val approvedSpeech = searchOptions.flatMapLatest { options -> val latin=com.example.data.KhowarNormalizer.normalizeTransliteration(options.query); database.speechDao().searchApproved(pattern(com.example.data.KhowarNormalizer.normalizeKhowarText(options.query)),pattern(latin),latin.isNotEmpty(),options.dialect,options.limit) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val approvedStories = searchOptions.flatMapLatest { options -> val latin=com.example.data.KhowarNormalizer.normalizeTransliteration(options.query); database.storyDao().searchApproved(pattern(com.example.data.KhowarNormalizer.normalizeKhowarText(options.query)),pattern(latin),latin.isNotEmpty(),options.dialect,options.limit) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val approvedKnowledge = searchOptions.flatMapLatest { options -> val latin=com.example.data.KhowarNormalizer.normalizeTransliteration(options.query); database.knowledgeDao().searchApproved(pattern(com.example.data.KhowarNormalizer.normalizeKhowarText(options.query)),pattern(latin),latin.isNotEmpty(),options.dialect,options.limit) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val approvedImages = searchOptions.flatMapLatest { options -> val latin=com.example.data.KhowarNormalizer.normalizeTransliteration(options.query); database.imageDao().searchApproved(pattern(com.example.data.KhowarNormalizer.normalizeKhowarText(options.query)),pattern(latin),latin.isNotEmpty(),options.dialect,options.limit) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Validation queues
    val lexiconQueue = combine(repository.lexiconReviewQueue, currentUser) { records, user -> if (user == null) emptyList() else records.filter { it.contributorId == user.id || com.example.data.model.RbacPolicy.can(user.role, com.example.data.model.Permission.VALIDATE_COMMUNITY) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sentenceQueue = combine(repository.sentenceReviewQueue, currentUser) { records, user -> if (user == null) emptyList() else records.filter { it.contributorId == user.id || com.example.data.model.RbacPolicy.can(user.role, com.example.data.model.Permission.VALIDATE_COMMUNITY) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val speechQueue = combine(repository.speechReviewQueue, currentUser) { records, user -> if (user == null) emptyList() else records.filter { it.contributorId == user.id || com.example.data.model.RbacPolicy.can(user.role, com.example.data.model.Permission.VALIDATE_COMMUNITY) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val storyQueue = combine(repository.storyReviewQueue, currentUser) { records, user -> if (user == null) emptyList() else records.filter { it.contributorId == user.id || com.example.data.model.RbacPolicy.can(user.role, com.example.data.model.Permission.VALIDATE_COMMUNITY) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val knowledgeQueue = combine(repository.knowledgeReviewQueue, currentUser) { records, user -> if (user == null) emptyList() else records.filter { it.contributorId == user.id || com.example.data.model.RbacPolicy.can(user.role, com.example.data.model.Permission.VALIDATE_COMMUNITY) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val imageQueue = combine(repository.imageReviewQueue, currentUser) { records, user -> if (user == null) emptyList() else records.filter { it.contributorId == user.id || com.example.data.model.RbacPolicy.can(user.role, com.example.data.model.Permission.VALIDATE_COMMUNITY) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Metadata
    val allDialects = repository.allDialects.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allRegions = repository.allRegions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Contribution Screen State
    private val _contributeTab = MutableStateFlow(ContributeTab.WORD)
    val contributeTab: StateFlow<ContributeTab> = _contributeTab.asStateFlow()

    // Duplicate suggestions
    private val _detectedDuplicates = MutableStateFlow<List<String>>(emptyList())
    val detectedDuplicates: StateFlow<List<String>> = _detectedDuplicates.asStateFlow()
    private val _detectedSentenceDuplicates = MutableStateFlow<List<String>>(emptyList())
    val detectedSentenceDuplicates: StateFlow<List<String>> = _detectedSentenceDuplicates.asStateFlow()
    private var sentenceDuplicateCheck: Job? = null

    // AI suggestions
    private val _aiSuggestion = MutableStateFlow<AiSuggestionResult?>(null)
    val aiSuggestion: StateFlow<AiSuggestionResult?> = _aiSuggestion.asStateFlow()

    // Export Data Result
    private val _exportText = MutableStateFlow<String?>(null)
    val exportText: StateFlow<String?> = _exportText.asStateFlow()

    val exportFormat = MutableStateFlow("JSONL")
    fun showStatus(message: String) { _statusMessage.value = message }

    // Generated API Key
    private val _generatedApiKey = MutableStateFlow<Pair<String, ApiKey>?>(null)
    val generatedApiKey: StateFlow<Pair<String, ApiKey>?> = _generatedApiKey.asStateFlow()

    val syncOperations = currentUser.flatMapLatest { user ->
        if (user == null) flowOf(emptyList()) else database.cloudDao().observe(user.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        val signingUp = signUpRunning
        viewModelScope.launch(errorHandler) {
            cancelRecordingForSessionChange()
            val account = auth.currentUser
            _contributorConsentAccepted.value = false
            _managedPasswordRequired.value = false
            _passwordChangeErrorKey.value = null
            repository.setCurrentUser(null)
            if (account == null || account.isAnonymous) return@launch

            val uid = account.uid
            val cached = database.userDao().getById(uid)
            if (!AccountSessionGuard.isCurrent(uid, firebaseAuth?.currentUser?.uid)) return@launch
            if (cached != null) repository.setCurrentUser(cached.copy(role = UserRole.CONTRIBUTOR))
            if (signingUp) return@launch

            val rbac = rbacRemoteService.getMyRbac().getOrThrow()
            if (rbac.uid != uid || !AccountSessionGuard.isCurrent(uid, firebaseAuth?.currentUser?.uid)) return@launch
            loadTrustedUser(account, UserRole.valueOf(rbac.role), rbac.mustChangePassword)
        }
    }
    init { firebaseAuth?.addAuthStateListener(authListener) }

    /** Opens the sign-in page; after success the user returns to the screen they came from. */
    fun openAuth(mode: AuthMode = AuthMode.SIGN_IN) {
        val current = _currentScreen.value
        if (current != AppScreen.AUTH) authReturnScreen = current
        _authMode.value = mode
        _authMessage.value = null
        _currentScreen.value = AppScreen.AUTH
    }

    fun setAuthMode(mode: AuthMode) {
        _authMode.value = mode
        _authMessage.value = null
    }

    fun closeAuth() {
        _authMessage.value = null
        if (_currentScreen.value == AppScreen.AUTH) _currentScreen.value = authReturnScreen
    }

    fun authenticate(email: String, password: String, create: Boolean, name: String) {
        if (_authBusy.value) return
        viewModelScope.launch {
            _authBusy.value = true
            _authMessage.value = null
            try {
                val auth = firebaseAuth
                if (auth == null) {
                    _authMessage.value = AuthMessage("auth_error_not_configured", isError = true)
                    return@launch
                }
                require(email.isNotBlank() && if (create) password.length >= 8 else password.isNotEmpty()) { "Enter your email and password. New passwords need at least 8 characters." }
                if (create) {
                    signUpRunning = true
                    signUpFlow?.signUp(email, password, name) ?: error("Sign-up is not available in this build.")
                } else auth.signInWithEmailAndPassword(email.trim(), password).await()
                refreshTrustedRole()
                _statusMessage.value = com.example.ui.i18n.Strings.get(if (create) "auth_account_created" else "auth_signed_in", _currentLanguage.value)
                closeAuth()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _authMessage.value = AuthMessage(AuthErrorMapper.messageKey(e), isError = true)
            } finally {
                signUpRunning = false
                _authBusy.value = false
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (_authBusy.value) return
        viewModelScope.launch {
            _authBusy.value = true
            _authMessage.value = null
            try {
                val auth = firebaseAuth
                if (auth == null) {
                    _authMessage.value = AuthMessage("auth_error_not_configured", isError = true)
                    return@launch
                }
                auth.sendPasswordResetEmail(email.trim()).await()
                _authMessage.value = AuthMessage("auth_reset_sent", isError = false)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Never reveal whether an account exists for the address.
                _authMessage.value = if (e is com.google.firebase.auth.FirebaseAuthInvalidUserException) AuthMessage("auth_reset_sent", isError = false)
                else AuthMessage(AuthErrorMapper.messageKey(e), isError = true)
            } finally {
                _authBusy.value = false
            }
        }
    }

    /** Stops the microphone when the session ends, so a take cannot continue into another account. */
    private fun cancelRecordingForSessionChange() {
        if (audioRecorder.cancelRecording()) {
            _statusMessage.value = com.example.ui.i18n.Strings.get("recording_cancelled_session", _currentLanguage.value)
        }
    }

    fun signOut() {
        cancelRecordingForSessionChange()
        _contributorConsentAccepted.value = false
        _exportText.value = null
        _generatedApiKey.value = null
        audioPlayer.stopAudio()
        firebaseAuth?.signOut()
        repository.setCurrentUser(null)
        _currentScreen.value = AppScreen.PROFILE
        // Role-scoped caches (account list, reports, audit log, releases) must not outlive the session.
        viewModelScope.launch(errorHandler) { repository.pruneGovernanceCache(keepUserId = null, role = null) }
    }
    fun changeManagedPassword(newPassword: String) {
        val gateway = accountGateway ?: return
        if (_passwordChangeBusy.value) return
        viewModelScope.launch {
            _passwordChangeBusy.value = true
            _passwordChangeErrorKey.value = null
            try {
                ManagedPasswordFlow(gateway).change(newPassword)
                _managedPasswordRequired.value = false
                refreshTrustedRole()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _passwordChangeErrorKey.value = AuthErrorMapper.passwordChangeKey(e)
            } finally {
                _passwordChangeBusy.value = false
            }
        }
    }

    fun refreshTrustedRole() {
        viewModelScope.launch(errorHandler) {
            val account = firebaseAuth?.currentUser ?: return@launch
            if (account.isAnonymous) return@launch
            val rbac = rbacRemoteService.getMyRbac().getOrThrow()
            require(rbac.uid == account.uid) { "Account changed. Please retry." }
            loadTrustedUser(account, UserRole.valueOf(rbac.role), rbac.mustChangePassword)
        }
    }

    private suspend fun loadTrustedUser(account: com.google.firebase.auth.FirebaseUser, role: UserRole, mustChangePassword: Boolean) {
        val uid = account.uid
        val profileRef = FirebaseFirestore.getInstance().collection("users").document(uid)
        var remote = profileRef.get().await()
        try {
            signUpFlow?.finishProfile(account.email.orEmpty(), account.displayName)
            remote = profileRef.get().await()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            // Recovery data remains persisted and can be retried on a later sign-in.
        }
        if (!AccountSessionGuard.isCurrent(uid, firebaseAuth?.currentUser?.uid)) return
        _managedPasswordRequired.value = mustChangePassword
        _contributorConsentAccepted.value = remote.getString("contributorConsentVersion") == "1.1"
        val cached = database.userDao().getById(uid)
        val user = (cached ?: User(
            id = uid,
            email = account.email.orEmpty(),
            displayName = remote.getString("displayName") ?: account.displayName ?: "Contributor",
            username = remote.getString("username").orEmpty(),
            region = remote.getString("region") ?: "Chitral"
        )).copy(
            email = account.email.orEmpty(),
            displayName = remote.getString("displayName") ?: cached?.displayName ?: account.displayName ?: "Contributor",
            username = remote.getString("username") ?: cached?.username.orEmpty(),
            region = remote.getString("region") ?: cached?.region ?: "Chitral",
            bio = remote.getString("bio") ?: cached?.bio.orEmpty(),
            role = role
        )
        database.userDao().insert(user)
        if (!AccountSessionGuard.isCurrent(uid, firebaseAuth?.currentUser?.uid)) return
        repository.pruneGovernanceCache(keepUserId = uid, role = role, expectedAuthUid = uid)
        if (!AccountSessionGuard.isCurrent(uid, firebaseAuth?.currentUser?.uid)) return
        repository.setCurrentUser(user)
        DatasetSyncWorker.syncNow(getApplication())
    }
    private var syncCenterReturnScreen: AppScreen = AppScreen.PROFILE

    fun retrySync() { DatasetSyncWorker.syncNow(getApplication()) }

    fun retrySyncOperation(key: String) {
        val uid = currentUser.value?.id ?: return
        viewModelScope.launch(errorHandler) {
            val updated = database.cloudDao().retryAfterUserAction(key, uid)
            if (updated > 0) DatasetSyncWorker.syncNow(getApplication())
        }
    }

    fun openSyncCenter(from: AppScreen) {
        syncCenterReturnScreen = from
        _currentScreen.value = AppScreen.SYNC_CENTER
    }

    fun closeSyncCenter() {
        _currentScreen.value = syncCenterReturnScreen
    }

    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun openAbout(section: String = "MISSION") {
        if (_currentScreen.value != AppScreen.DOCS) aboutReturnScreen = _currentScreen.value
        _aboutTab.value = section
        _currentScreen.value = AppScreen.DOCS
    }

    fun setAboutTab(section: String) { _aboutTab.value = section }

    fun closeAbout() { _currentScreen.value = aboutReturnScreen }

    private fun ensureContributorConsent(): Boolean {
        if (_contributorConsentAccepted.value) return true
        _statusMessage.value = com.example.ui.i18n.Strings.get("contribute_consent_required", _currentLanguage.value)
        return false
    }

    fun acceptContributorConsent() {
        if (_contributorConsentAccepted.value) return
        viewModelScope.launch(errorHandler) {
            val account = firebaseAuth?.currentUser ?: throw IllegalStateException("Sign in to accept contributor consent.")
            FirebaseFunctions.getInstance().getHttpsCallable("acceptContributorConsent")
                .call(mapOf("consentVersion" to "1.1")).await()
            if (firebaseAuth?.currentUser?.uid == account.uid) {
                _contributorConsentAccepted.value = true
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = com.example.ui.i18n.Strings.get("contribute_consent_accepted", _currentLanguage.value)
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        _currentLanguage.value = language
        getApplication<Application>().getSharedPreferences("settings", 0).edit().putString("language", language.code).apply()
    }

    fun toggleDarkTheme() {
        _isDarkTheme.value = !_isDarkTheme.value
        getApplication<Application>().getSharedPreferences("settings", 0).edit().putBoolean("dark", _isDarkTheme.value).apply()
    }

    fun setExploreTab(tab: ExploreTab) {
        _exploreTab.value = tab
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setDialectFilter(dialect: String) {
        _selectedDialectFilter.value = dialect
    }

    fun setPosFilter(pos: PartOfSpeech?) {
        _selectedPosFilter.value = pos
    }

    fun setContributeTab(tab: ContributeTab) {
        _contributeTab.value = tab
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun submitReport(recordType: String, recordId: String, category: String, description: String) {
        viewModelScope.launch(errorHandler) {
            val res = repository.submitReport(recordType, recordId, category, description)
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = "Moderation report submitted for review."
            }.onFailure {
                _statusMessage.value = "Report error: ${it.message}"
            }
        }
    }

    fun submitImage(
        title: String,
        description: String,
        khowarLabel: String,
        englishLabel: String,
        culturalContext: String,
        localUri: String,
        photographerOrSource: String,
        regionId: String,
        licenseId: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch(errorHandler) {
            if (!ensureContributorConsent()) return@launch
            val res = repository.submitImage(title, description, khowarLabel, englishLabel, culturalContext, localUri, photographerOrSource, regionId, licenseId)
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = "Image saved locally; upload queued."
                onSuccess()
            }.onFailure {
                _statusMessage.value = "Submission failed: ${it.message}"
            }
        }
    }

    /** Sign-in/registration compatibility hook; profile creation has no client role input. */
    fun loginOrRegister(name: String, username: String, region: String) {
        viewModelScope.launch(errorHandler) {
            val user = repository.registerOrLoginUser(name, username, region)
            _statusMessage.value = "Profile saved for ${user.displayName}."
            refreshTrustedRole()
        }
    }

    fun checkWordDuplicate(khowarWord: String, englishMeaning: String) {
        viewModelScope.launch(errorHandler) {
            if (khowarWord.length >= 2) {
                val duplicates = repository.checkLexiconDuplicate(khowarWord)
                _detectedDuplicates.value = duplicates.map { "${it.khowarWord} (${it.transliteration}) - ${it.englishMeaning}" }
                _aiSuggestion.value = AiAssistanceService.suggestTransliterationAndGrammar(khowarWord, englishMeaning)
            } else {
                _detectedDuplicates.value = emptyList()
                _aiSuggestion.value = null
            }
        }
    }

    /** Looks up sentences whose normalized Khowar text matches; only the latest request may publish. */
    fun checkSentenceDuplicate(khowarText: String) {
        sentenceDuplicateCheck?.cancel()
        sentenceDuplicateCheck = viewModelScope.launch(errorHandler) {
            _detectedSentenceDuplicates.value = if (khowarText.trim().length < 4) emptyList()
            else repository.checkSentenceDuplicate(khowarText).map { entry ->
                listOf(entry.khowarText, entry.englishTranslation.ifBlank { entry.urduTranslation })
                    .filter { it.isNotBlank() }.joinToString(" — ")
            }
        }
    }

    fun submitWord(
        khowarWord: String,
        transliteration: String,
        englishMeaning: String,
        urduMeaning: String,
        partOfSpeech: PartOfSpeech,
        grammaticalCategory: String,
        definition: String,
        pronunciation: String,
        exampleKhowar: String,
        exampleEnglish: String,
        dialectId: String,
        regionId: String,
        source: String,
        licenseId: String,
        isAiAssisted: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch(errorHandler) {
            if (!ensureContributorConsent()) return@launch
            val res = repository.submitWord(
                khowarWord, transliteration, englishMeaning, urduMeaning, partOfSpeech,
                grammaticalCategory, definition, pronunciation, exampleKhowar, exampleEnglish,
                dialectId, regionId, source, licenseId, isAiAssisted,
                if (isAiAssisted) "local-heuristic-v1" else ""
            )
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = "Lexicon entry submitted successfully for human validation!"
                _detectedDuplicates.value = emptyList()
                _aiSuggestion.value = null
                onSuccess()
            }.onFailure {
                _statusMessage.value = "Submission failed: ${it.message}"
            }
        }
    }

    fun submitSentence(
        khowarText: String,
        transliteration: String,
        englishTranslation: String,
        urduTranslation: String,
        context: String,
        dialectId: String,
        regionId: String,
        source: String,
        licenseId: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch(errorHandler) {
            if (!ensureContributorConsent()) return@launch
            val res = repository.submitSentence(
                khowarText, transliteration, englishTranslation, urduTranslation,
                context, dialectId, regionId, source, licenseId
            )
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = "Sentence submitted for human validation!"
                _detectedSentenceDuplicates.value = emptyList()
                onSuccess()
            }.onFailure {
                _statusMessage.value = "Submission error: ${it.message}"
            }
        }
    }

    fun submitSpeech(
        speakerAgeGroup: String,
        speakerGender: String,
        isNativeSpeaker: Boolean,
        audioFilePath: String,
        durationSeconds: Double,
        transcriptKhowar: String,
        transliteration: String,
        englishTranslation: String,
        urduTranslation: String,
        dialectId: String,
        regionId: String,
        recordingEnvironment: String,
        licenseId: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch(errorHandler) {
            if (!ensureContributorConsent()) return@launch
            val res = repository.submitSpeech(
                speakerAgeGroup, speakerGender, isNativeSpeaker, audioFilePath,
                durationSeconds, transcriptKhowar, transliteration, englishTranslation,
                urduTranslation, dialectId, regionId, recordingEnvironment, licenseId
            )
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = "Speech recording submitted to validation queue!"
                onSuccess()
            }.onFailure {
                _statusMessage.value = "Submission failed: ${it.message}"
            }
        }
    }

    fun submitStory(
        title: String,
        khowarText: String,
        transliteration: String,
        englishTranslation: String,
        urduTranslation: String,
        category: StoryCategory,
        authorOrSpeaker: String,
        dialectId: String,
        regionId: String,
        source: String,
        licenseId: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch(errorHandler) {
            if (!ensureContributorConsent()) return@launch
            val res = repository.submitStory(
                title, khowarText, transliteration, englishTranslation, urduTranslation,
                category, authorOrSpeaker, dialectId, regionId, source, licenseId
            )
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = "Cultural text submitted for verification!"
                onSuccess()
            }.onFailure {
                _statusMessage.value = "Failed: ${it.message}"
            }
        }
    }

    fun submitKnowledge(
        type: KnowledgeType,
        title: String,
        khowarContent: String,
        transliteration: String,
        englishContent: String,
        urduContent: String,
        explanation: String,
        source: String,
        dialectId: String,
        regionId: String,
        licenseId: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch(errorHandler) {
            if (!ensureContributorConsent()) return@launch
            val res = repository.submitKnowledge(
                type, title, khowarContent, transliteration, englishContent,
                urduContent, explanation, source, dialectId, regionId, licenseId
            )
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = "Cultural knowledge entry submitted!"
                onSuccess()
            }.onFailure {
                _statusMessage.value = "Failed: ${it.message}"
            }
        }
    }

    fun submitValidationDecision(
        recordType: String,
        recordId: String,
        decision: String,
        comments: String,
        confidenceScore: Int,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch(errorHandler) {
            val res = repository.reviewRecord(recordType, recordId, decision, comments, confidenceScore)
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = "Record $decision successfully! Audit log recorded."
                onComplete()
            }.onFailure {
                _statusMessage.value = "Validation error: ${it.message}"
            }
        }
    }

    fun transitionDataStage(
        collection: String,
        recordId: String,
        targetStage: String,
        comments: String = "",
        confidenceScore: Int = 0,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch(errorHandler) {
            val res = rbacRemoteService.transitionDataStage(
                collection = DatasetCodec.collection(collection),
                recordId = recordId,
                targetStage = targetStage,
                comments = comments,
                confidenceScore = confidenceScore
            )
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = "Dataset stage advanced to ${targetStage.uppercase()}."
                onComplete()
            }.onFailure {
                _statusMessage.value = "Stage transition rejected: ${it.message}"
            }
        }
    }

    fun generateApiKey(keyName: String) {
        viewModelScope.launch(errorHandler) {
            val res = repository.generateApiKey(keyName)
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _generatedApiKey.value = it
                _statusMessage.value = "New researcher API key generated."
            }.onFailure {
                _statusMessage.value = "Failed to generate key: ${it.message}"
            }
        }
    }

    fun generateDatasetExport(format: String) {
        viewModelScope.launch(errorHandler) {
            val output = repository.generateExport(format)
            exportFormat.value = format
            _exportText.value = output
            _statusMessage.value = "Generated $format dataset package (${output.lines().size} lines)"
        }
    }

    fun clearExportText() {
        _exportText.value = null
    }

    fun withdrawConsent(subjectType: String, subjectId: String) {
        viewModelScope.launch(errorHandler) {
            val res = repository.withdrawConsent(subjectType, subjectId)
            res.onSuccess {
                DatasetSyncWorker.syncNow(getApplication())
                _statusMessage.value = "Consent withdrawn. Record unpublished and archived."
            }.onFailure {
                _statusMessage.value = "Consent withdrawal error: ${it.message}"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioRecorder.cancelRecording()
        audioPlayer.stopAudio()
        firebaseAuth?.removeAuthStateListener(authListener)
    }
}
