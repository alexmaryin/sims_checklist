package commonUi.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import com.svenjacobs.reveal.Reveal
import com.svenjacobs.reveal.rememberRevealState
import kotlinx.coroutines.launch

/**
 * Hosts one screen's onboarding hints.
 *
 * Wrap the root content of a screen once, then mark targets with [onboardingHint]. Each hint is
 * presented on its own as soon as its anchor appears on screen; hints are not chained into a tour
 * and do not wait for the previous hint to be dismissed. When several pending hints have their
 * anchors on screen at the same time, [OnboardingHint.order] decides which one is presented first.
 */
@Composable
fun OnboardingHost(
    controller: OnboardingController,
    screen: OnboardingScreen,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val revealState = rememberRevealState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(revealState, controller, screen) {
        snapshotFlow {
            RevealableSnapshot(
                availableKeys = revealState.revealableKeys.toSet(),
                isVisible = revealState.isVisible,
                revealedKeys = revealState.currentRevealableKeys.toList(),
            )
        }.collect { snapshot ->
            if (snapshot.isVisible && snapshot.revealedKeys.any { it !in snapshot.availableKeys }) {
                revealState.hide()
                return@collect
            }

            val next = selectHint(
                screen = screen,
                isAvailable = { it in snapshot.availableKeys },
                isShown = controller::isShown,
            ) ?: return@collect

            revealState.tryReveal(next)
        }
    }

    fun dismiss(hint: OnboardingHint) {
        controller.markShown(hint)
        scope.launch { revealState.hide() }
    }

    Reveal(
        modifier = modifier,
        revealState = revealState,
        onRevealableClick = { key -> (key as? OnboardingHint)?.let(::dismiss) },
        onOverlayClick = { key -> (key as? OnboardingHint)?.let(::dismiss) },
        overlayContent = { key ->
            val hint = key as? OnboardingHint
            if (hint != null) {
                OnboardingBalloon(
                    hint = hint,
                    onDismiss = { dismiss(hint) },
                )
            }
        },
    ) {
        CompositionLocalProvider(LocalOnboardingRevealState provides revealState) {
            content()
        }
    }
}

/** Snapshot of the Reveal state that can be observed from a snapshot flow. */
private data class RevealableSnapshot(
    val availableKeys: Set<Any>,
    val isVisible: Boolean,
    val revealedKeys: List<Any>,
)
