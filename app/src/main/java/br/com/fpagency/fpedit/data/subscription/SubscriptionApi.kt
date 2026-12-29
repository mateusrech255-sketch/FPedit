package br.com.fpagency.fpedit.data.subscription

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface SubscriptionApi {

    @GET("v1/billing/status")
    suspend fun getBillingStatus(): Response<BillingStatusResponse>

    @POST("v1/billing/checkout")
    suspend fun createCheckout(
        @Body request: CreateCheckoutRequest
    ): Response<CreateCheckoutResponse>

    @POST("v1/billing/verify")
    suspend fun verifyOrder(
        @Body request: VerifyOrderRequest
    ): Response<VerifyOrderResponse>
}
