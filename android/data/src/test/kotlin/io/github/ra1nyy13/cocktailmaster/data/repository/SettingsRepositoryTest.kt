package io.github.ra1nyy13.cocktailmaster.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import app.cash.turbine.test
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class SettingsRepositoryTest {
    @TempDir
    lateinit var directory: File

    @Test
    fun usesDefaultsThenPersistsIndependentKeys() =
        runTest {
            val repository = open(backgroundScope)
            repository.observe().test {
                assertEquals(DomainResult.Success(AppSettings(darkTheme = true, dynamicColors = false)), awaitItem())
                assertEquals(DomainResult.Success(Unit), repository.toggleDarkTheme())
                assertEquals(DomainResult.Success(AppSettings(darkTheme = false, dynamicColors = false)), awaitItem())
                assertEquals(DomainResult.Success(Unit), repository.toggleDynamicColors())
                assertEquals(DomainResult.Success(AppSettings(darkTheme = false, dynamicColors = true)), awaitItem())
            }
        }

    @Test
    fun commitsConcurrentTogglesAndReopensSameFile() =
        runTest {
            val original = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]))
            val repository = open(original)
            val toggles =
                listOf(
                    async { repository.toggleDarkTheme() },
                    async { repository.toggleDynamicColors() },
                    async { repository.toggleDarkTheme() },
                ).awaitAll()
            assertEquals(List(3) { DomainResult.Success(Unit) }, toggles)
            checkNotNull(original.coroutineContext[Job]).cancelAndJoin()
            assertEquals(DomainResult.Success(AppSettings(darkTheme = true, dynamicColors = true)), open(backgroundScope).observe().first())
        }

    @Test
    fun exposesRealCorruptionAsStorageFailureOnReadAndEdit() =
        runTest {
            settingsFile.writeBytes(byteArrayOf(15))
            val repository = open(backgroundScope)
            assertEquals(DomainResult.Failure(DomainError.Storage), repository.observe().first())
            assertEquals(DomainResult.Failure(DomainError.Storage), repository.toggleDarkTheme())
            assertEquals(listOf<Byte>(15), settingsFile.readBytes().toList())
        }

    @Test
    fun exposesIoFailureAndPropagatesCancellation() =
        runTest {
            val failing = SettingsRepositoryImpl(FailingStore(IOException("Изолированный сбой записи")))
            assertEquals(DomainResult.Failure(DomainError.Storage), failing.observe().first())
            assertEquals(DomainResult.Failure(DomainError.Storage), failing.toggleDynamicColors())
            val cancelled = SettingsRepositoryImpl(FailingStore(CancellationException()))
            assertFailsWith<CancellationException> { cancelled.observe().first() }
            assertFailsWith<CancellationException> { cancelled.toggleDarkTheme() }
        }

    private val settingsFile: File get() = directory.resolve("settings.preferences_pb")

    private fun open(scope: CoroutineScope) =
        SettingsRepositoryImpl(PreferenceDataStoreFactory.create(scope = scope, produceFile = { settingsFile }))
}

private class FailingStore(
    private val failure: Exception,
) : DataStore<Preferences> {
    override val data = flow<Preferences> { throw failure }

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = throw failure
}
