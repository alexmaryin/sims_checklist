package feature.mainScreen

import com.arkivanov.decompose.value.Value
import commonUi.onboarding.OnboardingController

interface MainEventExecutor {
    operator fun invoke(event: MainScreenEvent)

    val state: Value<MainScreenViewState>

    val onboarding: OnboardingController
}
