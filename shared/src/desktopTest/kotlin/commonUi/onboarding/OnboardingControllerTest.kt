package commonUi.onboarding

import services.settings.AppSettingsRepository
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingControllerTest {

    private class Fixture(val controller: OnboardingController, val repository: AppSettingsRepository, val file: File)

    private fun newController(): Fixture {
        val dir = Files.createTempDirectory("onboarding-controller-test").toFile()
        val file = File(dir, "settings.json")
        val repository = AppSettingsRepository(file)
        return Fixture(OnboardingController(repository), repository, file)
    }

    @Test
    fun `marking a hint makes it shown and persists it`() {
        val fixture = newController()

        fixture.controller.markShown(OnboardingHint.MainMenu)

        assertTrue(fixture.controller.isShown(OnboardingHint.MainMenu))
        assertTrue(
            OnboardingHint.MainMenu.name in
                AppSettingsRepository(fixture.file).settings.shownOnboardingHints
        )
    }

    @Test
    fun `marking the same hint twice is a no-op`() {
        val fixture = newController()
        fixture.controller.markShown(OnboardingHint.MainMenu)
        val before = fixture.file.readText()

        fixture.controller.markShown(OnboardingHint.MainMenu)

        assertEquals(before, fixture.file.readText())
        assertEquals(
            setOf(OnboardingHint.MainMenu.name),
            fixture.repository.settings.shownOnboardingHints,
        )
    }

    @Test
    fun `reset clears only onboarding progress`() {
        val fixture = newController()
        fixture.controller.markShown(OnboardingHint.MainMenu)

        fixture.controller.reset()

        assertFalse(fixture.controller.isShown(OnboardingHint.MainMenu))
        assertTrue(AppSettingsRepository(fixture.file).settings.shownOnboardingHints.isEmpty())
    }
}
