package commonUi.onboarding

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OnboardingSelectionTest {

    @Test
    fun `picks the lowest order hint among the available anchors`() {
        val available = setOf(
            OnboardingHint.FuelCalculator,
            OnboardingHint.MainMenu,
            OnboardingHint.Aircraft,
        )

        assertEquals(
            OnboardingHint.MainMenu,
            selectHint(OnboardingScreen.Main, { it in available }, { false }),
        )
    }

    @Test
    fun `skips hints whose target is not on screen yet`() {
        assertEquals(
            OnboardingHint.Aircraft,
            selectHint(
                screen = OnboardingScreen.Main,
                isAvailable = { it == OnboardingHint.Aircraft },
                isShown = { false },
            ),
        )
    }

    @Test
    fun `skips hints that were already shown`() {
        assertEquals(
            OnboardingHint.FuelCalculator,
            selectHint(
                screen = OnboardingScreen.Main,
                isAvailable = { true },
                isShown = { it != OnboardingHint.FuelCalculator },
            ),
        )
    }

    @Test
    fun `returns null when nothing is available or nothing is pending`() {
        assertNull(selectHint(OnboardingScreen.Main, { false }, { false }))
        assertNull(selectHint(OnboardingScreen.Main, { true }, { true }))
    }
}
