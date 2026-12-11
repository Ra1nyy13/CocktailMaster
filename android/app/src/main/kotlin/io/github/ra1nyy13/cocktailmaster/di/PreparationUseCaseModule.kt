package io.github.ra1nyy13.cocktailmaster.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeDetector
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.BuildPreparationSequenceUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.ObserveShakingUseCase

@Module
@InstallIn(SingletonComponent::class)
internal object PreparationUseCaseModule {
    /** Предоставляет проверку и построение последовательности приготовления. */
    @Provides
    fun buildSequence(): BuildPreparationSequenceUseCase = BuildPreparationSequenceUseCase()

    /** Связывает доменное наблюдение с платформенным источником. */
    @Provides
    fun observeShaking(detector: ShakeDetector): ObserveShakingUseCase = ObserveShakingUseCase(detector)
}
