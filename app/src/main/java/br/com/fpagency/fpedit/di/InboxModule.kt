package br.com.fpagency.fpedit.di

import br.com.fpagency.fpedit.data.inbox.InboxApi
import br.com.fpagency.fpedit.data.inbox.InboxRepository
import br.com.fpagency.fpedit.data.inbox.InboxRepositoryImpl
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class InboxModule {

    @Binds
    @Singleton
    abstract fun bindInboxRepository(
        impl: InboxRepositoryImpl
    ): InboxRepository

    companion object {
        private const val FP_AGENCY_BASE_URL = "https://fpagency.com.br/"

        @Provides
        @Singleton
        fun provideInboxApi(): InboxApi {
            val okHttpClient = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()

            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            return Retrofit.Builder()
                .baseUrl(FP_AGENCY_BASE_URL)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(InboxApi::class.java)
        }
    }
}
