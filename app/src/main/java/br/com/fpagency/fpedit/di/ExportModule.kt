package br.com.fpagency.fpedit.di

import androidx.media3.common.util.UnstableApi
import br.com.fpagency.fpedit.data.export.Media3ExportRepositoryImpl
import br.com.fpagency.fpedit.domain.export.ExportRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@UnstableApi
@Module
@InstallIn(SingletonComponent::class)
abstract class ExportModule {

    @Binds
    @Singleton
    abstract fun bindExportRepository(
        impl: Media3ExportRepositoryImpl,
    ): ExportRepository
}
