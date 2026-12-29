package br.com.fpagency.fpedit.feature.subscription

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.data.subscription.SubscriptionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Sincroniza silenciosamente o status da assinatura e saldo de créditos IA
 * sempre que o usuário está autenticado no aplicativo.
 */
@HiltViewModel
class SubscriptionSyncViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val subscriptionRepository: SubscriptionRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            authRepository.authState
                .map { state -> (state as? AuthState.Authenticated)?.profile?.uid }
                .distinctUntilChanged()
                .collect { uid ->
                    if (!uid.isNullOrBlank()) {
                        subscriptionRepository.fetchBillingStatus()
                    }
                }
        }
    }
}
