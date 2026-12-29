package br.com.fpagency.fpedit.data.subscription

import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

class BillingApiException(
    val httpCode: Int,
    val errorCode: String?,
    override val message: String
) : Exception(message)

interface SubscriptionRepository {
    suspend fun fetchBillingStatus(): Result<BillingStatusResponse>
    suspend fun startCheckout(
        itemId: String,
        billingCycle: String,
        customerName: String? = null
    ): Result<CreateCheckoutResponse>
    suspend fun verifyOrder(
        orderNsu: String,
        slug: String? = null,
        transactionNsu: String? = null
    ): Result<VerifyOrderResponse>
}

@Singleton
class SubscriptionRepositoryImpl @Inject constructor(
    private val api: SubscriptionApi,
    private val userPreferencesRepository: UserPreferencesRepository
) : SubscriptionRepository {

    override suspend fun fetchBillingStatus(): Result<BillingStatusResponse> {
        return try {
            val response = api.getBillingStatus()
            if (response.isSuccessful) {
                val body = response.body()
                    ?: return Result.failure(
                        BillingApiException(
                            httpCode = response.code(),
                            errorCode = "empty_body",
                            message = "Resposta vazia ao consultar planos."
                        )
                    )
                persistAccountSnapshot(body.account)
                Result.success(body)
            } else {
                Result.failure(parseApiError(response.code(), response.errorBody()?.string()))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(
                BillingApiException(
                    httpCode = -1,
                    errorCode = "network_error",
                    message = e.message ?: "Sem conexão para consultar sua assinatura."
                )
            )
        }
    }

    override suspend fun startCheckout(
        itemId: String,
        billingCycle: String,
        customerName: String?
    ): Result<CreateCheckoutResponse> {
        return try {
            val response = api.createCheckout(
                CreateCheckoutRequest(
                    itemId = itemId,
                    billingCycle = billingCycle,
                    customerName = customerName?.takeIf { it.isNotBlank() }
                )
            )
            if (response.isSuccessful) {
                val body = response.body()
                    ?: return Result.failure(
                        BillingApiException(
                            httpCode = response.code(),
                            errorCode = "empty_body",
                            message = "Resposta vazia ao criar link de pagamento."
                        )
                    )
                userPreferencesRepository.savePendingBillingOrder(
                    orderNsu = body.orderNsu,
                    checkoutUrl = body.checkoutUrl
                )
                Result.success(body)
            } else {
                Result.failure(parseApiError(response.code(), response.errorBody()?.string()))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(
                BillingApiException(
                    httpCode = -1,
                    errorCode = "network_error",
                    message = e.message ?: "Falha de conexão ao iniciar checkout InfinitePay."
                )
            )
        }
    }

    override suspend fun verifyOrder(
        orderNsu: String,
        slug: String?,
        transactionNsu: String?
    ): Result<VerifyOrderResponse> {
        return try {
            val response = api.verifyOrder(
                VerifyOrderRequest(
                    orderNsu = orderNsu,
                    slug = slug?.takeIf { it.isNotBlank() },
                    transactionNsu = transactionNsu?.takeIf { it.isNotBlank() }
                )
            )
            if (response.isSuccessful) {
                val body = response.body()
                    ?: return Result.failure(
                        BillingApiException(
                            httpCode = response.code(),
                            errorCode = "empty_body",
                            message = "Resposta vazia ao verificar pagamento."
                        )
                    )
                persistAccountSnapshot(body.account)
                if (body.paid || body.status.equals("paid", ignoreCase = true)) {
                    userPreferencesRepository.savePendingBillingOrder(null, null)
                }
                Result.success(body)
            } else {
                Result.failure(parseApiError(response.code(), response.errorBody()?.string()))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(
                BillingApiException(
                    httpCode = -1,
                    errorCode = "network_error",
                    message = e.message ?: "Não foi possível verificar seu pagamento agora."
                )
            )
        }
    }

    private suspend fun persistAccountSnapshot(account: BillingAccountDto) {
        userPreferencesRepository.saveSubscriptionStatus(
            plan = account.plan,
            creditsBalance = account.creditsBalance,
            monthlyQuota = account.monthlyQuota,
            billingCycle = account.billingCycle,
            expiresAtMs = account.expiresAt,
            isAdmin = account.isAdmin
        )
    }

    private fun parseApiError(httpCode: Int, rawErrorBody: String?): BillingApiException {
        val parsedMessage = rawErrorBody?.let { body ->
            ERROR_MESSAGE_REGEX.find(body)?.groupValues?.getOrNull(1)
        }
        val parsedCode = rawErrorBody?.let { body ->
            ERROR_CODE_REGEX.find(body)?.groupValues?.getOrNull(1)
        }
        val friendlyMessage = when {
            !parsedMessage.isNullOrBlank() -> parsedMessage
            httpCode == 401 -> "Sua sessão expirou. Faça login novamente para continuar."
            httpCode == 503 -> "Checkout InfinitePay aguardando configuração da InfiniteTag/API no servidor."
            httpCode == 429 -> "Muitas tentativas seguidas. Aguarde alguns minutos."
            httpCode == 404 -> "Serviço de assinaturas indisponível no servidor."
            else -> "Não foi possível concluir a solicitação ($httpCode)."
        }
        return BillingApiException(
            httpCode = httpCode,
            errorCode = parsedCode,
            message = friendlyMessage
        )
    }

    private companion object {
        val ERROR_MESSAGE_REGEX = Regex("\"error\"\\s*:\\s*\"([^\"]+)\"")
        val ERROR_CODE_REGEX = Regex("\"code\"\\s*:\\s*\"([^\"]+)\"")
    }
}
