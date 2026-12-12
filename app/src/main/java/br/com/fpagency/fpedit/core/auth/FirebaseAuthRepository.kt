package br.com.fpagency.fpedit.core.auth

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
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
                    if (firebaseAuth.currentUser?.uid != currentUser.uid) return@withLock
                    val merged = mergeWithCachedExtras(currentUser.toUserProfile())
                    userPreferencesRepository.saveAuthProfile(merged)
                    _authState.value = AuthState.Authenticated(merged)
                }
                if (firebaseAuth.currentUser?.uid == currentUser.uid) {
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
            return Result.failure(IllegalArgumentException("Informe seu e-mail e senha."))
        }

        return try {
            val authResult = auth.signInWithEmailAndPassword(sanitizedEmail, password).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sessão não retornada pelo Firebase."))
            val profile = stateMutex.withLock {
                val merged = mergeWithCachedExtras(user.toUserProfile())
                userPreferencesRepository.saveAuthProfile(merged)
                _authState.value = AuthState.Authenticated(merged)
                merged
            }
            launchSyncRecruiterProfile(user.uid, force = true)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapAuthError(e), e))
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<UserProfile> {
        val auth = firebaseAuth ?: return Result.failure(firebaseNotConfiguredException())
        if (idToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Token do Google inválido."))
        }

        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sessão do Google não retornada pelo Firebase."))
            val profile = stateMutex.withLock {
                val merged = mergeWithCachedExtras(user.toUserProfile())
                userPreferencesRepository.saveAuthProfile(merged)
                _authState.value = AuthState.Authenticated(merged)
                merged
            }
            launchSyncRecruiterProfile(user.uid, force = true)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapAuthError(e), e))
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        val auth = firebaseAuth ?: return Result.failure(firebaseNotConfiguredException())
        val sanitizedEmail = email.trim()
        if (sanitizedEmail.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe o e-mail da sua conta."))
        }

        return try {
            auth.sendPasswordResetEmail(sanitizedEmail).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapAuthError(e), e))
        }
    }

    override suspend fun getIdToken(forceRefresh: Boolean): Result<String> {
        val user = firebaseAuth?.currentUser
            ?: return Result.failure(IllegalStateException("Usuário não autenticado."))
        return try {
            val token = user.getIdToken(forceRefresh).await().token
            if (!token.isNullOrBlank()) {
                Result.success(token)
            } else {
                Result.failure(IllegalStateException("Token JWT vazio retornado pelo Firebase Auth."))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapAuthError(e), e))
        }
    }

    override suspend fun syncRecruiterProfile(): Result<UserProfile> {
        return syncMutex.withLock {
            val user = firebaseAuth?.currentUser
                ?: return@withLock Result.failure(IllegalStateException("Usuário não autenticado."))
            val targetUid = user.uid

            val idToken = getIdToken(forceRefresh = false).getOrElse { error ->
                return@withLock Result.failure(error)
            }

            val payload = recruiterProfileDataSource.fetchProfile(idToken).getOrElse { error ->
                return@withLock Result.failure(error)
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
            } ?: return@withLock Result.failure(IllegalStateException("Sessão encerrada durante a sincronização."))

            Result.success(updatedProfile)
        }
    }

    override suspend fun signOut() {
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
            userPreferencesRepository.clearAuthSession()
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

        if ((cached == null) || (cached.uid != baseProfile.uid)) {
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

    private fun firebaseNotConfiguredException(): IllegalStateException =
        IllegalStateException(
            "Firebase ainda não configurado neste build. Adicione o google-services.json em app/."
        )

    private fun mapAuthError(error: Exception): String {
        return when (error) {
            is FirebaseNetworkException ->
                "Sem conexão com a internet. Conecte-se para autenticar."
            is FirebaseTooManyRequestsException ->
                "Muitas tentativas seguidas. Aguarde alguns instantes e tente novamente."
            is FirebaseAuthInvalidUserException -> when (error.errorCode) {
                "ERROR_USER_DISABLED" -> "Sua conta está desativada no ecossistema FP Agency."
                else -> "Nenhuma conta encontrada com este e-mail."
            }
            is FirebaseAuthInvalidCredentialsException -> when (error.errorCode) {
                "ERROR_INVALID_EMAIL" -> "Formato de e-mail inválido."
                else -> "E-mail ou senha incorretos."
            }
            is FirebaseAuthException -> when (error.errorCode) {
                "ERROR_INVALID_EMAIL" -> "Formato de e-mail inválido."
                "ERROR_USER_DISABLED" -> "Sua conta está desativada no ecossistema FP Agency."
                "ERROR_USER_NOT_FOUND" -> "Nenhuma conta encontrada com este e-mail."
                "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "E-mail ou senha incorretos."
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                    "Este e-mail já está vinculado a outro método de login."
                else -> "Não foi possível autenticar agora (${error.errorCode})."
            }
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Não foi possível concluir a autenticação."
        }
    }
}
