package br.com.fpagency.fpedit.di

import br.com.fpagency.fpedit.BuildConfig
import br.com.fpagency.fpedit.data.subscription.SubscriptionApi
import br.com.fpagency.fpedit.data.subscription.SubscriptionRepository
import br.com.fpagency.fpedit.data.subscription.SubscriptionRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SubscriptionModule {

    @Binds
    @Singleton
    abstract fun bindSubscriptionRepository(
        impl: SubscriptionRepositoryImpl
    ): SubscriptionRepository

    companion object {
        @Provides
        @Singleton
        fun provideSubscriptionApi(client: OkHttpClient): SubscriptionApi {
            val baseUrl = BuildConfig.GEMINI_PROXY_BASE_URL.let {
                if (it.endsWith("/")) it else "$it/"
            }
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create())
                .build()
                .create(SubscriptionApi::class.java)
        }
    }
}
