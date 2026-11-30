package commonUi.onboarding

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OnboardingHintTest {

    @Test
    fun `enum names are unique`() {
        val names = OnboardingHint.entries.map { it.name }
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun `every hint has non blank text`() {
        OnboardingHint.entries.forEach {
            assertTrue(it.text.isNotBlank(), "${it.name} must have hint text")
        }
    }

    @Test
    fun `catalog for a screen is sorted by order with unique positions`() {
        OnboardingScreen.entries.forEach { screen ->
            val catalog = catalogFor(screen)
            assertEquals(catalog.sortedBy { it.order }, catalog)
            assertEquals(catalog.size, catalog.map { it.order }.toSet().size)
            assertTrue(catalog.all { it.screen == screen })
        }
    }

    @Test
    fun `main menu hint is present on the main screen`() {
        assertTrue(OnboardingHint.MainMenu in catalogFor(OnboardingScreen.Main))
    }
}
