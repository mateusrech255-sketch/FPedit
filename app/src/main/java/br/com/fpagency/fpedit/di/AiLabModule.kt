package br.com.fpagency.fpedit.di

import br.com.fpagency.fpedit.feature.ai.AiVoiceSynthesizer
import br.com.fpagency.fpedit.feature.ai.AndroidTtsVoiceSynthesizer
import br.com.fpagency.fpedit.feature.ai.MlKitSmartReframeAnalyzer
import br.com.fpagency.fpedit.feature.ai.SmartReframeAnalyzer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AiLabModule {

    @Binds
    @Singleton
    abstract fun bindAiVoiceSynthesizer(
        impl: AndroidTtsVoiceSynthesizer
    ): AiVoiceSynthesizer

    @Binds
    @Singleton
    abstract fun bindSmartReframeAnalyzer(
        impl: MlKitSmartReframeAnalyzer
    ): SmartReframeAnalyzer
}
