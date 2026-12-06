package io.github.ra1nyy13.cocktailmaster.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import io.github.ra1nyy13.cocktailmaster.domain.repository.SettingsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val repository = ControlledSettings()

    @BeforeTest
    fun setupMain() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun cleanUp() {
        store.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun loadsInitialStateAndUsesOnlyConfirmedSettings() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            assertTrue(viewModel.uiState.value.loading)
            assertNull(viewModel.uiState.value.settings)
            viewModel.toggleTheme()
            runCurrent()
            assertTrue(repository.writes.isEmpty())
            repository.publish(AppSettings(darkTheme = false, dynamicColors = true))
            runCurrent()
            assertFalse(viewModel.uiState.value.loading)
            assertEquals(AppSettings(darkTheme = false, dynamicColors = true), viewModel.uiState.value.settings)
        }

    @Test
    fun savingWaitsForWriteAndDisplayedStateWaitsForObservation() =
        runTest(dispatcher) {
            val viewModel = readyViewModel()
            repository.writeGate = CompletableDeferred()
            repository.publishOnWrite = false
            viewModel.toggleTheme()
            runCurrent()
            assertTrue(viewModel.uiState.value.saving)
            assertEquals(AppSettings(), viewModel.uiState.value.settings)
            repository.writeGate?.complete(Unit)
            runCurrent()
            assertFalse(viewModel.uiState.value.saving)
            assertEquals(AppSettings(), viewModel.uiState.value.settings)
            repository.publish(AppSettings(darkTheme = false))
            runCurrent()
            assertEquals(AppSettings(darkTheme = false), viewModel.uiState.value.settings)
        }

    @Test
    fun serializesRapidChangesWithoutDroppingEitherKey() =
        runTest(dispatcher) {
            val viewModel = readyViewModel()
            repository.writeGate = CompletableDeferred()
            viewModel.toggleTheme()
            viewModel.toggleDynamicColors()
            viewModel.toggleTheme()
            runCurrent()
            assertEquals(listOf("theme"), repository.writes)
            assertEquals(3, viewModel.uiState.value.pendingWrites)
            repository.writeGate?.complete(Unit)
            runCurrent()
            assertEquals(listOf("theme", "dynamic", "theme"), repository.writes)
            assertEquals(AppSettings(darkTheme = true, dynamicColors = true), viewModel.uiState.value.settings)
            assertFalse(viewModel.uiState.value.saving)
        }

    @Test
    fun keepsConfirmedValueAfterWriteErrorAndClearsErrorAfterSuccess() =
        runTest(dispatcher) {
            val viewModel = readyViewModel()
            repository.writeError = DomainError.Storage
            viewModel.toggleTheme()
            runCurrent()
            assertEquals(AppSettings(), viewModel.uiState.value.settings)
            assertEquals(DomainError.Storage, viewModel.uiState.value.writeError)
            assertFalse(viewModel.uiState.value.saving)
            repository.writeError = null
            viewModel.toggleTheme()
            runCurrent()
            assertEquals(AppSettings(darkTheme = false), viewModel.uiState.value.settings)
            assertNull(viewModel.uiState.value.writeError)
        }

    @Test
    fun showsReadErrorAndResubscribesWithoutInventingDefaults() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            repository.reads.emit(DomainResult.Failure(DomainError.Storage))
            runCurrent()
            assertEquals(DomainError.Storage, viewModel.uiState.value.readError)
            assertNull(viewModel.uiState.value.settings)
            assertFalse(viewModel.uiState.value.canChange)
            repository.publish(AppSettings(darkTheme = false))
            viewModel.retryRead()
            runCurrent()
            assertEquals(2, repository.readSubscriptions)
            assertNull(viewModel.uiState.value.readError)
            assertEquals(AppSettings(darkTheme = false), viewModel.uiState.value.settings)
        }

    private fun viewModel(): SettingsViewModel {
        val factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T = checkNotNull(modelClass.cast(SettingsViewModel(repository)))
            }
        return ViewModelProvider(store, factory)[SettingsViewModel::class.java]
    }

    private fun TestScope.readyViewModel(): SettingsViewModel {
        val viewModel = viewModel()
        repository.publish(AppSettings())
        runCurrent()
        return viewModel
    }
}

private class ControlledSettings : SettingsRepository {
    val reads = MutableSharedFlow<DomainResult<AppSettings>>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val writes = mutableListOf<String>()
    var writeGate: CompletableDeferred<Unit>? = null
    var writeError: DomainError? = null
    var publishOnWrite = true
    var readSubscriptions = 0
        private set
    private var persisted = AppSettings()

    override fun observe() =
        flow {
            readSubscriptions++
            emitAll(reads)
        }

    override suspend fun toggleDarkTheme(): DomainResult<Unit> = write("theme") { copy(darkTheme = !darkTheme) }

    override suspend fun toggleDynamicColors(): DomainResult<Unit> = write("dynamic") { copy(dynamicColors = !dynamicColors) }

    fun publish(settings: AppSettings) {
        persisted = settings
        check(reads.tryEmit(DomainResult.Success(settings)))
    }

    private suspend fun write(
        key: String,
        change: AppSettings.() -> AppSettings,
    ): DomainResult<Unit> {
        writes += key
        writeGate?.await()
        writeError?.let { return DomainResult.Failure(it) }
        persisted = persisted.change()
        if (publishOnWrite) publish(persisted)
        return DomainResult.Success(Unit)
    }
}
