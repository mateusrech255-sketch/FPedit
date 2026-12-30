package br.com.fpagency.fpedit.core.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.preferences.toCachedUserProfileOrNull
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth?,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val recruiterProfileDataSource: RecruiterProfileDataSource,
    @param:ApplicationContext private val context: Context,
) : AuthRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateMutex = Mutex()
    private val syncMutex = Mutex()
    private var initJob: Job? = null
    private var activeSyncJob: Job? = null
    private var syncedUidInSession: String? = null

    private val _authState = MutableStateFlow(resolveInitialAuthState())
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    override val lastAuthMethod: Flow<AuthMethod?>
        get() = userPreferencesRepository.lastAuthMethod

    private val _sessionNotice = MutableStateFlow<String?>(null)
    override val sessionNotice: StateFlow<String?> = _sessionNotice.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        if (user != null) {
            scope.launch {
                val mergedProfile = stateMutex.withLock {
                    if (firebaseAuth?.currentUser?.uid != user.uid) return@withLock null
                    val merged = mergeWithCachedExtras(user.toUserProfile())
                    userPreferencesRepository.saveAuthProfile(merged)
                    _authState.value = AuthState.Authenticated(merged)
                    merged
                }
                if (mergedProfile != null && syncedUidInSession != user.uid) {
                    launchSyncRecruiterProfile(user.uid, force = false)
                }
            }
        } else {
            scope.launch {
                stateMutex.withLock {
                    if (firebaseAuth?.currentUser != null) return@withLock
                    activeSyncJob?.cancel()
                    activeSyncJob = null
                    syncedUidInSession = null
                    userPreferencesRepository.clearAuthSession()
                    _authState.value = AuthState.Unauthenticated
                }
            }
        }
    }

    init {
        firebaseAuth?.addAuthStateListener(authStateListener)
        initJob = scope.launch {
            val currentUser = firebaseAuth?.currentUser
            if (currentUser != null) {
                stateMutex.withLock {
                    if (firebaseAuth.currentUser?.uid != currentUser.uid || syncedUidInSession == currentUser.uid) {
                        return@withLock
                    }
                    val merged = mergeWithCachedExtras(currentUser.toUserProfile())
                    userPreferencesRepository.saveAuthProfile(merged)
                    _authState.value = AuthState.Authenticated(merged)
                }
                if (firebaseAuth.currentUser?.uid == currentUser.uid && syncedUidInSession != currentUser.uid) {
                    launchSyncRecruiterProfile(currentUser.uid, force = false)
                }
            } else if (firebaseAuth == null) {
                val cached = runCatching {
                    userPreferencesRepository.getSnapshot().toCachedUserProfileOrNull()
                }.getOrNull()
                _authState.value = if (cached != null) {
                    AuthState.Authenticated(cached)
                } else {
                    AuthState.Unauthenticated
                }
            }
        }
    }

    override fun clearSessionNotice() {
        _sessionNotice.value = null
    }

    private fun resolveInitialAuthState(): AuthState {
        val currentUser = firebaseAuth?.currentUser
        return if (currentUser != null) {
            AuthState.Authenticated(currentUser.toUserProfile())
        } else if (firebaseAuth != null) {
            AuthState.Unauthenticated
        } else {
            AuthState.Loading
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<UserProfile> {
        val auth = firebaseAuth ?: return Result.failure(firebaseNotConfiguredException())
        val sanitizedEmail = email.trim()
        if (sanitizedEmail.isEmpty() || password.isEmpty()) {
            return Result.failure(
                AuthException(
                    kind = AuthErrorKind.Validation,
                    userMessage = "Informe seu e-mail e sua senha.",
                    diagnosticCode = "email_validation_empty",
                )
            )
        }

        return try {
            val authResult = auth.signInWithEmailAndPassword(sanitizedEmail, password).await()
            val user = authResult.user
                ?: return Result.failure(
                    AuthException(
                        kind = AuthErrorKind.Unknown,
                        userMessage = "Não foi possível concluir o acesso. Tente novamente.",
                        diagnosticCode = "email_missing_firebase_user",
                    )
                )
            val profile = stateMutex.withLock {
                _sessionNotice.value = null
                val merged = mergeWithCachedExtras(user.toUserProfile())
                userPreferencesRepository.saveAuthProfile(merged)
                userPreferencesRepository.saveLastAuthMethod(AuthMethod.EMAIL)
                _authState.value = AuthState.Authenticated(merged)
                merged
            }
            launchSyncRecruiterProfile(user.uid, force = true)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(mapAuthException(e, fallbackMethod = AuthMethod.EMAIL))
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<UserProfile> {
        val auth = firebaseAuth ?: return Result.failure(firebaseNotConfiguredException())
        if (idToken.isBlank()) {
            AuthDiagnostics.logWarning(
                diagnosticCode = "google_blank_id_token",
                kind = AuthErrorKind.Configuration,
            )
            return Result.failure(
                AuthException(
                    kind = AuthErrorKind.Configuration,
                    userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                    diagnosticCode = "google_blank_id_token",
                )
            )
        }

        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user
                ?: return Result.failure(
                    AuthException(
                        kind = AuthErrorKind.Unknown,
                        userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                        diagnosticCode = "google_missing_firebase_user",
                    )
                )
            val profile = stateMutex.withLock {
                _sessionNotice.value = null
                val merged = mergeWithCachedExtras(user.toUserProfile())
                userPreferencesRepository.saveAuthProfile(merged)
                userPreferencesRepository.saveLastAuthMethod(AuthMethod.GOOGLE)
                _authState.value = AuthState.Authenticated(merged)
                merged
            }
            launchSyncRecruiterProfile(user.uid, force = true)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(mapAuthException(e, fallbackMethod = AuthMethod.GOOGLE))
        }
    }

    override suspend fun signInWithGoogleOAuthProvider(activity: Activity): Result<UserProfile> {
        val auth = firebaseAuth ?: return Result.failure(firebaseNotConfiguredException())
        return try {
            val provider = OAuthProvider.newBuilder("google.com")
                .addCustomParameter("prompt", "select_account")
                .build()
            val pendingTask = auth.pendingAuthResult
            val authResult = if (pendingTask != null) {
                pendingTask.await()
            } else {
                auth.startActivityForSignInWithProvider(activity, provider).await()
            }
            val user = authResult.user
                ?: return Result.failure(
                    AuthException(
                        kind = AuthErrorKind.Unknown,
                        userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                        diagnosticCode = "google_oauth_missing_firebase_user",
                    )
                )
            val profile = stateMutex.withLock {
                _sessionNotice.value = null
                val merged = mergeWithCachedExtras(user.toUserProfile())
                userPreferencesRepository.saveAuthProfile(merged)
                userPreferencesRepository.saveLastAuthMethod(AuthMethod.GOOGLE)
                _authState.value = AuthState.Authenticated(merged)
                merged
            }
            launchSyncRecruiterProfile(user.uid, force = true)
            Result.success(profile)
        } catch (e: Exception) {
            val mapped = mapAuthException(e, fallbackMethod = AuthMethod.GOOGLE)
            if (mapped.kind == AuthErrorKind.Cancelled) {
                Result.failure(GoogleSignInCancelledException())
            } else {
                Result.failure(mapped)
            }
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        val auth = firebaseAuth ?: return Result.failure(firebaseNotConfiguredException())
        val sanitizedEmail = email.trim()
        if (sanitizedEmail.isEmpty()) {
            return Result.failure(
                AuthException(
                    kind = AuthErrorKind.Validation,
                    userMessage = "Informe o e-mail da sua conta.",
                    diagnosticCode = "reset_email_empty",
                )
            )
        }

        return try {
            auth.sendPasswordResetEmail(sanitizedEmail).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapAuthException(e, fallbackMethod = AuthMethod.EMAIL))
        }
    }

    override suspend fun getIdToken(forceRefresh: Boolean): Result<String> {
        val user = firebaseAuth?.currentUser
            ?: return Result.failure(
                AuthException(
                    kind = AuthErrorKind.SessionExpired,
                    userMessage = "Sua sessão expirou. Entre novamente para continuar.",
                    diagnosticCode = "token_no_current_user",
                )
            )
        return try {
            val token = user.getIdToken(forceRefresh).await().token
            if (!token.isNullOrBlank()) {
                Result.success(token)
            } else {
                AuthDiagnostics.logWarning(
                    diagnosticCode = "token_empty_result",
                    kind = AuthErrorKind.SessionExpired,
                )
                Result.failure(
                    AuthException(
                        kind = AuthErrorKind.SessionExpired,
                        userMessage = "Sua sessão expirou. Entre novamente para continuar.",
                        diagnosticCode = "token_empty_result",
                    )
                )
            }
        } catch (e: Exception) {
            val mapped = mapAuthException(e)
            if (mapped.kind == AuthErrorKind.SessionExpired || mapped.kind == AuthErrorKind.Unauthorized) {
                revokeSessionWithNotice(mapped.userMessage)
            }
            Result.failure(mapped)
        }
    }

    override suspend fun syncRecruiterProfile(): Result<UserProfile> {
        return syncMutex.withLock {
            val user = firebaseAuth?.currentUser
                ?: return@withLock Result.failure(
                    AuthException(
                        kind = AuthErrorKind.SessionExpired,
                        userMessage = "Sua sessão expirou. Entre novamente para continuar.",
                        diagnosticCode = "sync_no_current_user",
                    )
                )
            val targetUid = user.uid

            val idToken = getIdToken(forceRefresh = false).getOrElse { error ->
                return@withLock Result.failure(error)
            }

            val payload = recruiterProfileDataSource.fetchProfile(idToken).getOrElse { error ->
                if (error is RecruiterAuthorizationException) {
                    AuthDiagnostics.logWarning(
                        diagnosticCode = "recruiter_backend_forbidden_${error.httpCode}",
                        kind = AuthErrorKind.Unauthorized,
                        throwable = error,
                    )
                    val notice = if (error.httpCode == 401) {
                        "Sua sessão expirou. Entre novamente para continuar."
                    } else {
                        "Sua conta não possui acesso ao FPEdit."
                    }
                    revokeSessionWithNotice(notice)
                    return@withLock Result.failure(
                        AuthException(
                            kind = if (error.httpCode == 401) AuthErrorKind.SessionExpired else AuthErrorKind.Unauthorized,
                            userMessage = notice,
                            diagnosticCode = "recruiter_backend_http_${error.httpCode}",
                            cause = error,
                        )
                    )
                }
                return@withLock Result.failure(error)
            }

            if (isDisallowedAccountStatus(payload.status)) {
                AuthDiagnostics.logWarning(
                    diagnosticCode = "recruiter_status_disallowed",
                    kind = AuthErrorKind.Unauthorized,
                    detail = "status=${payload.status}",
                )
                val notice = "Sua conta não possui acesso ao FPEdit."
                revokeSessionWithNotice(notice)
                return@withLock Result.failure(
                    AuthException(
                        kind = AuthErrorKind.Unauthorized,
                        userMessage = notice,
                        diagnosticCode = "recruiter_status_disallowed",
                    )
                )
            }

            val updatedProfile = stateMutex.withLock {
                val activeUser = firebaseAuth.currentUser
                if (activeUser == null || activeUser.uid != targetUid) {
                    return@withLock null
                }

                val currentProfile = (_authState.value as? AuthState.Authenticated)
                    ?.profile
                    ?.takeIf { it.uid == targetUid }
                    ?: mergeWithCachedExtras(activeUser.toUserProfile())

                val nextCustomName = payload.nome ?: currentProfile.customDisplayName
                val nextProfile = currentProfile.copy(
                    displayName = payload.nome ?: currentProfile.displayName,
                    customDisplayName = nextCustomName,
                    customPhotoUrl = payload.fotoUrl ?: currentProfile.customPhotoUrl,
                    role = payload.role ?: currentProfile.role,
                    level = payload.level ?: currentProfile.level,
                    status = payload.status ?: currentProfile.status
                )

                userPreferencesRepository.saveAuthProfile(nextProfile)
                _authState.value = AuthState.Authenticated(nextProfile)
                syncedUidInSession = targetUid
                nextProfile
            } ?: return@withLock Result.failure(
                AuthException(
                    kind = AuthErrorKind.SessionExpired,
                    userMessage = "Sua sessão expirou. Entre novamente para continuar.",
                    diagnosticCode = "sync_session_ended",
                )
            )

            Result.success(updatedProfile)
        }
    }

    override suspend fun signOut() {
        performSignOut(notice = null)
    }

    private suspend fun revokeSessionWithNotice(notice: String) {
        performSignOut(notice = notice)
    }

    private suspend fun performSignOut(notice: String?) {
        stateMutex.withLock {
            initJob?.cancel()
            initJob = null
            activeSyncJob?.cancel()
            activeSyncJob = null
            syncedUidInSession = null
            runCatching { firebaseAuth?.signOut() }
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
            // Preserva projetos locais em Room e mantém LAST_AUTH_METHOD no DataStore.
            userPreferencesRepository.clearAuthSession()
            _sessionNotice.value = notice
            _authState.value = AuthState.Unauthenticated
        }
    }

    private fun launchSyncRecruiterProfile(uid: String, force: Boolean) {
        if (!force && syncedUidInSession == uid && activeSyncJob?.isActive == true) return
        if (force) {
            activeSyncJob?.cancel()
        } else if (activeSyncJob?.isActive == true) {
            return
        }
        activeSyncJob = scope.launch {
            if (firebaseAuth?.currentUser?.uid == uid) {
                syncRecruiterProfile()
            }
        }
    }

    private suspend fun mergeWithCachedExtras(baseProfile: UserProfile): UserProfile {
        val cached = runCatching {
            userPreferencesRepository.getSnapshot().toCachedUserProfileOrNull()
        }.getOrNull()

        if (cached == null || cached.uid != baseProfile.uid) {
            return baseProfile
        }

        val resolvedCustomName = cached.customDisplayName?.takeIf { it.isNotBlank() }
        return baseProfile.copy(
            displayName = resolvedCustomName ?: baseProfile.displayName,
            customDisplayName = resolvedCustomName,
            customPhotoUrl = cached.customPhotoUrl,
            role = cached.role,
            level = cached.level,
            status = cached.status
        )
    }

    private fun FirebaseUser.toUserProfile(): UserProfile {
        return UserProfile(
            uid = uid,
            email = email,
            displayName = UserProfile.resolveDisplayName(displayName, email),
            photoUrl = photoUrl?.toString(),
            emailVerified = isEmailVerified
        )
    }

    private fun firebaseNotConfiguredException(): AuthException {
        AuthDiagnostics.logWarning(
            diagnosticCode = "firebase_app_not_configured",
            kind = AuthErrorKind.Configuration,
        )
        return AuthException(
            kind = AuthErrorKind.Configuration,
            userMessage = "O serviço de acesso está temporariamente indisponível. Tente novamente.",
            diagnosticCode = "firebase_app_not_configured",
        )
    }

    private fun isDisallowedAccountStatus(status: String?): Boolean {
        val normalized = status?.trim()?.lowercase() ?: return false
        return normalized in DISALLOWED_STATUS_VALUES
    }

    private fun mapAuthException(
        error: Exception,
        fallbackMethod: AuthMethod? = null,
    ): AuthException {
        if (error is AuthException) return error

        val fallbackMessage = when (fallbackMethod) {
            AuthMethod.GOOGLE -> "Não foi possível entrar com o Google. Tente novamente."
            else -> "Não foi possível concluir o acesso. Tente novamente."
        }

        val mapped = when (error) {
            is FirebaseNetworkException -> AuthException(
                kind = AuthErrorKind.Network,
                userMessage = "Não foi possível conectar. Verifique sua internet.",
                diagnosticCode = "firebase_network",
                cause = error,
            )
            is FirebaseTooManyRequestsException -> AuthException(
                kind = AuthErrorKind.TooManyRequests,
                userMessage = "Muitas tentativas seguidas. Aguarde alguns instantes e tente novamente.",
                diagnosticCode = "firebase_too_many_requests",
                cause = error,
            )
            is FirebaseAuthInvalidUserException -> when (error.errorCode) {
                "ERROR_USER_DISABLED" -> AuthException(
                    kind = AuthErrorKind.Unauthorized,
                    userMessage = "Sua conta não possui acesso ao FPEdit.",
                    diagnosticCode = "firebase_user_disabled",
                    cause = error,
                )
                "ERROR_USER_TOKEN_EXPIRED" -> AuthException(
                    kind = AuthErrorKind.SessionExpired,
                    userMessage = "Sua sessão expirou. Entre novamente para continuar.",
                    diagnosticCode = "firebase_token_expired",
                    cause = error,
                )
                else -> AuthException(
                    kind = AuthErrorKind.AccountNotFound,
                    userMessage = "Não encontramos uma conta disponível para entrar.",
                    diagnosticCode = "firebase_invalid_user_${error.errorCode}",
                    cause = error,
                )
            }
            is FirebaseAuthInvalidCredentialsException -> when (error.errorCode) {
                "ERROR_INVALID_EMAIL" -> AuthException(
                    kind = AuthErrorKind.Validation,
                    userMessage = "Informe um e-mail válido.",
                    diagnosticCode = "firebase_invalid_email",
                    cause = error,
                )
                else -> AuthException(
                    kind = AuthErrorKind.InvalidCredentials,
                    userMessage = "Verifique seu e-mail e sua senha.",
                    diagnosticCode = "firebase_invalid_credentials_${error.errorCode}",
                    cause = error,
                )
            }
            is FirebaseAuthException -> when (error.errorCode) {
                "ERROR_INVALID_EMAIL" -> AuthException(
                    kind = AuthErrorKind.Validation,
                    userMessage = "Informe um e-mail válido.",
                    diagnosticCode = "firebase_invalid_email",
                    cause = error,
                )
                "ERROR_USER_DISABLED" -> AuthException(
                    kind = AuthErrorKind.Unauthorized,
                    userMessage = "Sua conta não possui acesso ao FPEdit.",
                    diagnosticCode = "firebase_user_disabled",
                    cause = error,
                )
                "ERROR_USER_NOT_FOUND" -> AuthException(
                    kind = AuthErrorKind.AccountNotFound,
                    userMessage = "Não encontramos uma conta disponível para entrar.",
                    diagnosticCode = "firebase_user_not_found",
                    cause = error,
                )
                "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> AuthException(
                    kind = AuthErrorKind.InvalidCredentials,
                    userMessage = "Verifique seu e-mail e sua senha.",
                    diagnosticCode = "firebase_invalid_credential",
                    cause = error,
                )
                "ERROR_USER_TOKEN_EXPIRED" -> AuthException(
                    kind = AuthErrorKind.SessionExpired,
                    userMessage = "Sua sessão expirou. Entre novamente para continuar.",
                    diagnosticCode = "firebase_token_expired",
                    cause = error,
                )
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> AuthException(
                    kind = AuthErrorKind.AccountCollision,
                    userMessage = "Este e-mail já está vinculado a outro método de acesso.",
                    diagnosticCode = "firebase_account_collision",
                    cause = error,
                )
                "ERROR_WEB_CONTEXT_CANCELED" -> AuthException(
                    kind = AuthErrorKind.Cancelled,
                    userMessage = "Login com o Google cancelado.",
                    diagnosticCode = "firebase_web_context_canceled",
                    cause = error,
                )
                "ERROR_INVALID_CERT_HASH", "ERROR_APP_NOT_AUTHORIZED" -> {
                    AuthDiagnostics.logSigningCertificateSummary(context)
                    AuthException(
                        kind = AuthErrorKind.Configuration,
                        userMessage = fallbackMessage,
                        diagnosticCode = "firebase_${error.errorCode.lowercase()}",
                        cause = error,
                    )
                }
                "ERROR_OPERATION_NOT_ALLOWED" -> AuthException(
                    kind = AuthErrorKind.Configuration,
                    userMessage = fallbackMessage,
                    diagnosticCode = "firebase_operation_not_allowed",
                    cause = error,
                )
                else -> AuthException(
                    kind = AuthErrorKind.Unknown,
                    userMessage = fallbackMessage,
                    diagnosticCode = "firebase_auth_${error.errorCode}",
                    cause = error,
                )
            }
            else -> {
                val msg = error.message.orEmpty().lowercase()
                if (msg.contains("web operation was canceled by the user") ||
                    msg.contains("canceled by the user") ||
                    msg.contains("cancelled by the user")
                ) {
                    AuthException(
                        kind = AuthErrorKind.Cancelled,
                        userMessage = "Login com o Google cancelado.",
                        diagnosticCode = "firebase_web_canceled",
                        cause = error,
                    )
                } else {
                    AuthException(
                        kind = AuthErrorKind.Unknown,
                        userMessage = fallbackMessage,
                        diagnosticCode = "firebase_unexpected",
                        cause = error,
                    )
                }
            }
        }

        AuthDiagnostics.logWarning(
            diagnosticCode = mapped.diagnosticCode,
            kind = mapped.kind,
            throwable = error,
        )
        return mapped
    }

    private companion object {
        val DISALLOWED_STATUS_VALUES = setOf(
            "disabled",
            "desativado",
            "desativada",
            "blocked",
            "bloqueado",
            "bloqueada",
            "suspended",
            "suspenso",
            "suspensa",
            "revoked",
            "revogado",
            "revogada",
            "inactive",
            "inativo",
            "inativa",
            "unauthorized",
            "denied",
        )
    }
}
