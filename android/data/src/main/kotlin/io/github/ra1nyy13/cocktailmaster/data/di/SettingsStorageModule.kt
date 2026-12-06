package io.github.ra1nyy13.cocktailmaster.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.ra1nyy13.cocktailmaster.data.repository.SettingsRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.domain.repository.SettingsRepository
import javax.inject.Singleton

private val Context.settingsStore by preferencesDataStore(name = "settings")

@Module
@InstallIn(SingletonComponent::class)
internal object SettingsStorageModule {
    @Provides
    @Singleton
    fun dataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = context.settingsStore

    @Provides
    @Singleton
    fun settingsRepository(store: DataStore<Preferences>): SettingsRepository = SettingsRepositoryImpl(store)
}
