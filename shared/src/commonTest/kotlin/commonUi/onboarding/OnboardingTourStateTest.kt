package commonUi.onboarding

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingTourStateTest {

    private class FakeProgress(shown: Set<String> = emptySet()) : OnboardingProgress<String> {
        val shown = shown.toMutableSet()

        override fun isShown(hint: String): Boolean = hint in shown
        override fun markShown(hint: String) {
            shown += hint
        }
    }

    private val hints = listOf("third" to 30, "first" to 10, "second" to 20)

    private fun tour(progress: FakeProgress) = OnboardingTourState(
        progress = progress,
        hints = hints.map { it.first },
        order = { id -> hints.first { it.first == id }.second },
    )

    @Test
    fun `presents the first pending hint in catalog order`() {
        val progress = FakeProgress()
        val tour = tour(progress)

        assertEquals(3, tour.total)
        assertEquals("first", tour.start())
        assertEquals(1, tour.step)
        assertFalse(tour.isLast)
        assertTrue(tour.isActive)
        assertTrue(progress.shown.isEmpty())
    }

    @Test
    fun `advancing marks the current hint and presents the next one`() {
        val progress = FakeProgress()
        val tour = tour(progress)
        tour.start()

        assertEquals("second", tour.advance())

        assertEquals(setOf("first"), progress.shown)
        assertEquals(2, tour.step)
        assertFalse(tour.isLast)
    }

    @Test
    fun `finishing the last hint marks it and ends the tour`() {
        val progress = FakeProgress()
        val tour = tour(progress)
        tour.start()
        tour.advance()
        assertFalse(tour.isLast)

        assertEquals("third", tour.advance())
        assertTrue(tour.isLast)
        assertEquals(null, tour.advance())

        assertEquals(setOf("first", "second", "third"), progress.shown)
        assertFalse(tour.isActive)
    }

    @Test
    fun `skipping marks the current and all remaining hints`() {
        val progress = FakeProgress()
        val tour = tour(progress)
        tour.start()

        tour.skip()

        assertEquals(setOf("first", "second", "third"), progress.shown)
        assertEquals(null, tour.current)
        assertFalse(tour.isActive)
    }

    @Test
    fun `starting a hint does not mark it as shown and leaving keeps it unshown`() {
        val progress = FakeProgress()
        val tour = tour(progress)
        val current = tour.start()

        tour.onTargetUnavailable()

        assertEquals("first", current)
        assertTrue(progress.shown.isEmpty())
        assertEquals(null, tour.current)
    }

    @Test
    fun `already shown hints are excluded and no pending hints means no tour`() {
        val progress = FakeProgress(shown = setOf("first"))
        val tour = tour(progress)

        assertEquals(2, tour.total)
        assertEquals("second", tour.start())

        val finished = FakeProgress(shown = setOf("first", "second", "third"))
        val finishedTour = tour(finished)
        assertEquals(0, finishedTour.total)
        assertEquals(null, finishedTour.start())
        assertFalse(finishedTour.isActive)
    }
}
