package commonUi.onboarding

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class OnboardingPlacementTest {

    @Test
    fun `arrow points back to the target from every placement`() {
        assertEquals(OnboardingArrowSide.Bottom, OnboardingPlacement.Top.arrowSide())
        assertEquals(OnboardingArrowSide.Top, OnboardingPlacement.Bottom.arrowSide())
        assertEquals(OnboardingArrowSide.End, OnboardingPlacement.Start.arrowSide())
        assertEquals(OnboardingArrowSide.Start, OnboardingPlacement.End.arrowSide())
    }

    @Test
    fun `placement uses exactly one arrangement axis`() {
        val horizontal = OnboardingPlacement.entries.map { it.horizontalArrangement() }
        val vertical = OnboardingPlacement.entries.map { it.verticalArrangement() }

        OnboardingPlacement.entries.forEachIndexed { index, _ ->
            val h = horizontal[index]
            val v = vertical[index]
            if (h == null) assertNotNull(v) else assertNull(v)
        }
        assertEquals(2, horizontal.count { it != null })
        assertEquals(2, vertical.count { it != null })
    }
}
