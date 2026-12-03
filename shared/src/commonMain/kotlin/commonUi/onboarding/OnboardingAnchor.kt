package commonUi.onboarding

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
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

/**
 * Index of the first item matching [condition], but only while that item is completely inside the
 * viewport and the list is not scrolling. Otherwise -1.
 *
 * Use the result with [onboardingHintIfOnly] so a lazy list does not register an anchor for an item
 * that is composed but not actually visible. Screens can also pause the list while a hint is shown
 * so the highlighted item stays in place.
 *
 * [condition] must be a pure function of the item: it is re-evaluated only when [items] changes.
 */
@Composable
fun <T> LazyListState.rememberVisibleAnchor(
    items: List<T>,
    condition: (T) -> Boolean,
): State<Int> {
    val target = remember(items) { items.indexOfFirst(condition) }
    return remember(this, target) {
        derivedStateOf {
            if (target < 0 || isScrollInProgress) return@derivedStateOf -1
            val info = layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == target }
                ?: return@derivedStateOf -1
            val fullyVisible = item.offset >= info.viewportStartOffset &&
                item.offset + item.size <= info.viewportEndOffset
            if (fullyVisible) target else -1
        }
    }
}
