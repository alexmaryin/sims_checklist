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

/**
 * Like [onboardingHint], but only anchors when [predicate] is `true`.
 *
 * Use this for hints whose target repeats inside a list, where Reveal keys must stay unique. The
 * predicate should select exactly one instance (for example `{ index == 0 }`).
 */
@Composable
fun Modifier.onboardingHintIfOnly(
    hint: OnboardingHint,
    predicate: () -> Boolean
): Modifier = if (predicate()) onboardingHint(hint) else this
