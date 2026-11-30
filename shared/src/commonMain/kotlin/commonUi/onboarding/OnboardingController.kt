package commonUi.onboarding

import services.settings.AppSettingsRepository

/** Read/write view of which hints have already been shown. */
interface OnboardingProgress<T> {
    fun isShown(hint: T): Boolean
    fun markShown(hint: T)
}

/** Feature-facing onboarding API backed by the persisted settings. */
class OnboardingController(
    private val repository: AppSettingsRepository,
) : OnboardingProgress<OnboardingHint> {

    override fun isShown(hint: OnboardingHint): Boolean =
        hint.name in repository.settings.shownOnboardingHints

    override fun markShown(hint: OnboardingHint) {
        repository.markHintShown(hint.name)
    }

    /** Clears onboarding progress only; other settings are left untouched. */
    fun reset() {
        repository.resetShownHints()
    }
}
