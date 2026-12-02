package io.github.ra1nyy13.cocktailmaster.domain.usecase

import app.cash.turbine.test
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeEvent
import io.github.ra1nyy13.cocktailmaster.domain.fake.FakeShakeDetector
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.ObserveShakingUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Проверяет доставку и завершение потока событий встряхивания. */
class ObserveShakingUseCaseTest {
    private val detector = FakeShakeDetector()
    private val observe = ObserveShakingUseCase(detector)

    @Test
    internal fun deliversSingleEvent() =
        runTest {
            observe().test {
                detector.listening.await()
                val shake = ShakeEvent(.5f)
                detector.emit(shake)
                assertEquals(shake, awaitItem())
            }
        }

    @Test
    internal fun preservesBurstOrder() =
        runTest {
            val batch = (1..25).map { ShakeEvent(it.toFloat()) }
            observe().test {
                detector.listening.await()
                batch.forEach { detector.emit(it) }
                assertEquals(batch, List(batch.size) { awaitItem() })
                expectNoEvents()
            }
        }

    @Test
    internal fun stopsDetectorOnCancellation() =
        runTest {
            observe().test {
                detector.listening.await()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
                detector.stopped.await()
                assertTrue(detector.stopped.isCompleted)
            }
        }

    @Test
    internal fun propagatesCompletionAfterLastEvent() =
        runTest {
            observe().test {
                detector.listening.await()
                val shake = ShakeEvent(1f)
                detector.emit(shake)
                detector.close()
                assertEquals(shake, awaitItem())
                awaitComplete()
            }
        }
}
