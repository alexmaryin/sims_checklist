package di

import commonUi.onboarding.OnboardingController
import org.koin.dsl.koinApplication
import services.settings.AppSettingsRepository
import kotlin.test.Test
import kotlin.test.assertNotNull

class SettingsModuleTest {

    @Test
    fun `settings module resolves the repository and controller`() {
        val koin = koinApplication { modules(settingsModule) }.koin
        try {
            assertNotNull(koin.get<AppSettingsRepository>())
            assertNotNull(koin.get<OnboardingController>())
        } finally {
            koin.close()
        }
    }
}
