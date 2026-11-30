package di

import commonUi.onboarding.OnboardingController
import org.koin.dsl.module
import services.settings.AppSettingsRepository

val settingsModule = module {
    single { AppSettingsRepository() }
    single { OnboardingController(get()) }
}
