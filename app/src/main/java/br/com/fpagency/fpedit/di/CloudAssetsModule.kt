package br.com.fpagency.fpedit.di

import br.com.fpagency.fpedit.BuildConfig
import br.com.fpagency.fpedit.data.assets.AndroidStickerGraphicGenerator
import br.com.fpagency.fpedit.data.assets.CloudAssetsApi
import br.com.fpagency.fpedit.data.assets.CloudAssetsRepository
import br.com.fpagency.fpedit.data.assets.CloudAssetsRepositoryImpl
import br.com.fpagency.fpedit.data.assets.StickerGraphicGenerator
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
abstract class CloudAssetsModule {

    @Binds
    @Singleton
    abstract fun bindCloudAssetsRepository(
        impl: CloudAssetsRepositoryImpl
    ): CloudAssetsRepository

    @Binds
    @Singleton
    abstract fun bindStickerGraphicGenerator(
        impl: AndroidStickerGraphicGenerator
    ): StickerGraphicGenerator

    companion object {
        @Provides
        @Singleton
        fun provideCloudAssetsApi(client: OkHttpClient): CloudAssetsApi {
            val baseUrl = BuildConfig.GEMINI_PROXY_BASE_URL.let {
                if (it.endsWith("/")) it else "$it/"
            }
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create())
                .build()
                .create(CloudAssetsApi::class.java)
        }
    }
}
