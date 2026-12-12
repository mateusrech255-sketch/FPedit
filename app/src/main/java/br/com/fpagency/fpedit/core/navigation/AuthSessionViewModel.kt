package br.com.fpagency.fpedit.core.navigation

import androidx.lifecycle.ViewModel
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class AuthSessionViewModel @Inject constructor(
    authRepository: AuthRepository
) : ViewModel() {
    val authState: StateFlow<AuthState> = authRepository.authState
}
