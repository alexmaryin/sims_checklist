package commonUi.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.svenjacobs.reveal.Reveal
import com.svenjacobs.reveal.RevealState
import com.svenjacobs.reveal.rememberRevealState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private const val INITIAL_DELAY_MS = 350L
private const val REVEAL_RETRY_COUNT = 20
private const val REVEAL_RETRY_DELAY_MS = 100L

/**
 * Hosts one screen's onboarding hint sequence.
 *
 * Wrap the root content of a screen once, then mark targets with [onboardingHint]. The host owns a
 * single Reveal state and overlay, presents pending hints in catalog order, and records a hint as
 * shown only when it is advanced or skipped.
 */
@Composable
fun OnboardingHost(
    controller: OnboardingController,
    screen: OnboardingScreen,
    modifier: Modifier = Modifier,
    beforeReveal: suspend (OnboardingHint) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val revealState = rememberRevealState()
    val tour = remember(controller, screen) {
        OnboardingTourState(
            progress = controller,
            hints = catalogFor(screen),
            order = OnboardingHint::order,
        )
    }
    val scope = rememberCoroutineScope()

    var current by remember(tour) { mutableStateOf<OnboardingHint?>(null) }
    var revealedHint by remember(tour) { mutableStateOf<OnboardingHint?>(null) }
    val currentBeforeReveal by rememberUpdatedState(beforeReveal)

    LaunchedEffect(tour) {
        delay(INITIAL_DELAY_MS.milliseconds)
        current = tour.start()
    }

    LaunchedEffect(current) {
        val hint = current ?: return@LaunchedEffect
        revealedHint = null
        currentBeforeReveal(hint)
        val revealed = revealWithRetry(revealState, hint)
        if (revealed) {
            revealedHint = hint
        } else {
            // The target was never laid out during this visit. Stop the tour without marking the
            // hint so it is presented again the next time this screen is opened.
            tour.onTargetUnavailable()
            revealState.hide()
            current = null
        }
    }

    fun advance() {
        val shown = revealedHint ?: return
        if (shown != current) return
        revealedHint = null
        val next = tour.advance()
        current = next
        if (next == null) scope.launch { revealState.hide() }
    }

    fun skip() {
        if (revealedHint == null) return
        revealedHint = null
        tour.skip()
        current = null
        scope.launch { revealState.hide() }
    }

    Reveal(
        modifier = modifier,
        revealState = revealState,
        onRevealableClick = { advance() },
        onOverlayClick = { skip() },
        overlayContent = { key ->
            val hint = revealedHint
            if (hint != null && key == hint) {
                OnboardingBalloon(
                    hint = hint,
                    step = tour.step,
                    total = tour.total,
                    isLast = tour.isLast,
                    onAdvance = ::advance,
                    onSkip = ::skip,
                )
            }
        },
    ) {
        CompositionLocalProvider(LocalOnboardingRevealState provides revealState) {
            content()
        }
    }
}

private suspend fun revealWithRetry(
    revealState: RevealState,
    hint: OnboardingHint,
): Boolean {
    repeat(REVEAL_RETRY_COUNT) {
        if (revealState.tryReveal(hint)) return true
        delay(REVEAL_RETRY_DELAY_MS.milliseconds)
    }
    return false
}
