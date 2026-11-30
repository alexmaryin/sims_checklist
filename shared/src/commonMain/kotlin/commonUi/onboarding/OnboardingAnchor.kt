package commonUi.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.svenjacobs.reveal.RevealState
import com.svenjacobs.reveal.revealable

/** Reveal state owned by the enclosing [OnboardingHost], or `null` outside a host. */
val LocalOnboardingRevealState = staticCompositionLocalOf<RevealState?> { null }

/**
 * Marks this element as the anchor of [hint].
 *
 * Outside an [OnboardingHost] the modifier is a no-op, so a composable can be previewed or reused
 * without onboarding wiring.
 */
@Composable
fun Modifier.onboardingHint(hint: OnboardingHint): Modifier {
    val revealState = LocalOnboardingRevealState.current ?: return this
    return revealable(key = hint, state = revealState)
}
