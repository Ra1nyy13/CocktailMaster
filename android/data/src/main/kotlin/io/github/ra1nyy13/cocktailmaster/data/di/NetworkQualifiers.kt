package io.github.ra1nyy13.cocktailmaster.data.di

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class BackendCatalog

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class BackendGeneration

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class CocktailDb
