package io.github.ra1nyy13.cocktailmaster.data.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.ra1nyy13.cocktailmaster.data.device.AndroidShakeDetector
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeDetector

@Module
@InstallIn(SingletonComponent::class)
internal object MotionModule {
    /** Предоставляет платформенный источник встряхиваний. */
    @Provides
    fun shakeDetector(
        @ApplicationContext context: Context,
    ): ShakeDetector = AndroidShakeDetector(context)
}
