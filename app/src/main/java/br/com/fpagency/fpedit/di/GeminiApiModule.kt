package br.com.fpagency.fpedit.di

import br.com.fpagency.fpedit.BuildConfig
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.feature.ai.GeminiApiService
import com.google.android.gms.tasks.Tasks
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object GeminiApiModule {

    private val creditsSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Provides
    @Singleton
    fun provideGeminiOkHttpClient(
        userPreferencesRepository: UserPreferencesRepository
    ): OkHttpClient {
        val firebaseSecurityInterceptor = Interceptor { chain ->
            val original = chain.request()
            val idToken = runCatching {
                val user = FirebaseAuth.getInstance().currentUser
                if (user != null) {
                    Tasks.await(user.getIdToken(false), 15, TimeUnit.SECONDS)?.token
                } else {
                    null
                }
            }.getOrNull()

            val appCheckToken = runCatching {
                Tasks.await(
                    FirebaseAppCheck.getInstance().getAppCheckToken(false),
                    10,
                    TimeUnit.SECONDS
                )?.token
            }.getOrNull()

            val requestBuilder = original.newBuilder()
            if (!idToken.isNullOrBlank()) {
                requestBuilder.header("Authorization", "Bearer $idToken")
            }
            if (!appCheckToken.isNullOrBlank()) {
                requestBuilder.header("X-Firebase-AppCheck", appCheckToken)
            }
            val response = chain.proceed(requestBuilder.build())
            response.header("X-Credits-Remaining")?.toIntOrNull()?.let { remaining ->
                creditsSyncScope.launch {
                    runCatching {
                        userPreferencesRepository.updateCachedCreditsBalance(remaining)
                    }
                }
            }
            response
        }

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
            redactHeader("Authorization")
            redactHeader("X-Firebase-AppCheck")
        }

        return OkHttpClient.Builder()
            .connectTimeout(90, TimeUnit.SECONDS)
            .readTimeout(300, TimeUnit.SECONDS)
            .writeTimeout(300, TimeUnit.SECONDS)
            .addInterceptor(firebaseSecurityInterceptor)
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideGeminiApiService(client: OkHttpClient): GeminiApiService {
        val baseUrl = BuildConfig.GEMINI_PROXY_BASE_URL.let {
            if (it.endsWith("/")) it else "$it/"
        }
        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()

        return retrofit.create(GeminiApiService::class.java)
    }
}
