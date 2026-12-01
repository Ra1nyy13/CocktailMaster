package io.github.ra1nyy13.cocktailmaster.di

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Создаёт граф зависимостей Hilt на время жизни приложения. */
@HiltAndroidApp
class CocktailMasterApplication : Application()
