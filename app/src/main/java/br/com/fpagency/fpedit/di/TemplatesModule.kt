package br.com.fpagency.fpedit.di

import android.content.Context
import br.com.fpagency.fpedit.data.templates.FirebaseTemplatesRepository
import br.com.fpagency.fpedit.data.templates.TemplatesRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.storage.FirebaseStorage
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TemplatesModule {

    @Binds
    @Singleton
    abstract fun bindTemplatesRepository(
        impl: FirebaseTemplatesRepository
    ): TemplatesRepository

    companion object {
        @Provides
        @Singleton
        fun provideFirebaseStorage(
            @ApplicationContext context: Context
        ): FirebaseStorage? {
            return if (FirebaseApp.getApps(context).isNotEmpty()) {
                runCatching {
                    FirebaseStorage.getInstance(FirebaseTemplatesRepository.STORAGE_BUCKET_URL)
                }.getOrElse {
                    FirebaseStorage.getInstance()
                }
            } else {
                null
            }
        }
    }
}
