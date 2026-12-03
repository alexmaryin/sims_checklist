package commonUi.onboarding

import services.settings.AppSettingsRepository

/** Feature-facing onboarding API backed by the persisted settings. */
class OnboardingController(
    private val repository: AppSettingsRepository,
) {

    fun isShown(hint: OnboardingHint): Boolean =
        hint.name in repository.settings.shownOnboardingHints

    fun markShown(hint: OnboardingHint) {
        repository.markHintShown(hint.name)
    }

    /** Clears onboarding progress only; other settings are left untouched. */
    fun reset() {
        repository.resetShownHints()
    }
}
