package br.com.fpagency.fpedit.di

import android.content.Context
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.FirebaseAuthRepository
import br.com.fpagency.fpedit.core.auth.RecruiterProfileApi
import br.com.fpagency.fpedit.core.auth.RecruiterProfileDataSource
import br.com.fpagency.fpedit.core.auth.RetrofitRecruiterProfileDataSource
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: FirebaseAuthRepository
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindRecruiterProfileDataSource(
        impl: RetrofitRecruiterProfileDataSource
    ): RecruiterProfileDataSource

    companion object {
        private const val FP_AGENCY_BASE_URL = "https://fpagency.com.br/"

        @Provides
        @Singleton
        fun provideFirebaseAuth(
            @ApplicationContext context: Context
        ): FirebaseAuth? {
            return if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseAuth.getInstance()
            } else {
                null
            }
        }

        @Provides
        @Singleton
        fun provideRecruiterProfileApi(): RecruiterProfileApi {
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
                .create(RecruiterProfileApi::class.java)
        }
    }
}
