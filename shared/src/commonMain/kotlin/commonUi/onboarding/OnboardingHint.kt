package commonUi.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.svenjacobs.reveal.RevealOverlayArrangement
import com.svenjacobs.reveal.shapes.balloon.Arrow

/** Screens that can own an onboarding hint sequence. */
enum class OnboardingScreen {
    Main,
    Checklists,
}

/** Where the hint balloon is placed relative to its highlighted target. */
enum class OnboardingPlacement {
    Top,
    Bottom,
    Start,
    End,
}

/**
 * Single catalog of onboarding hints.
 *
 * The enum constant name is the persisted identifier. Renaming a constant deliberately makes the
 * hint unshown again, which is the intended way to replay a redesigned hint.
 *
 * Each hint must have exactly one anchor on its screen, because Reveal keys are unique within a
 * [com.svenjacobs.reveal.RevealState].
 */
enum class OnboardingHint(
    val screen: OnboardingScreen,
    val order: Int,
    val text: String,
    val title: String? = null,
    val placement: OnboardingPlacement = OnboardingPlacement.Bottom,
) {
    // hints for Main screen
    MainMenu(
        screen = OnboardingScreen.Main,
        order = 10,
        text = "All helpful functions are live here",
        placement = OnboardingPlacement.Start,
    ),
    Aircraft(
        screen = OnboardingScreen.Main,
        order = 20,
        text = "Opens checklists for this aircraft",
        placement = OnboardingPlacement.Bottom,
    ),
    FuelCalculator(
        screen = OnboardingScreen.Main,
        order = 30,
        text = "Block fuel calculator for this aircraft",
        placement = OnboardingPlacement.Start,
    ),
    // hints for checklists screen
    ResetChecklist(
        screen = OnboardingScreen.Checklists,
        order = 10,
        text = "Reset all checklists state",
        placement = OnboardingPlacement.Start,
    ),
    ProceduralChecklist(
        screen = OnboardingScreen.Checklists,
        order = 20,
        text = "Read-and-do checklist for procedure training",
        placement = OnboardingPlacement.Bottom,
    ),
    EmergencyChecklist(
        screen = OnboardingScreen.Checklists,
        order = 30,
        text = "Emergency or Non-Normal checklist",
        placement = OnboardingPlacement.Top,
    )
}

/** Hints belonging to [screen], in presentation order. */
fun catalogFor(screen: OnboardingScreen): List<OnboardingHint> =
    OnboardingHint.entries
        .filter { it.screen == screen }
        .sortedBy { it.order }

/**
 * The next hint of [screen] to present, or `null` when nothing is pending.
 *
 * A hint is eligible when it has not been shown and its anchor is currently on screen. The lowest
 * [OnboardingHint.order] wins when several anchors are available, so hints added earlier in the
 * catalog appear first without requiring the user to advance through the previous ones.
 */
internal fun selectHint(
    screen: OnboardingScreen,
    isAvailable: (OnboardingHint) -> Boolean,
    isShown: (OnboardingHint) -> Boolean,
): OnboardingHint? = catalogFor(screen).firstOrNull { !isShown(it) && isAvailable(it) }

/** Direction the balloon arrow points to, derived from where the balloon is placed. */
internal enum class OnboardingArrowSide {
    Top,
    Bottom,
    Start,
    End,
}

internal fun OnboardingPlacement.arrowSide(): OnboardingArrowSide = when (this) {
    // A balloon above the target has an arrow on its bottom edge pointing down.
    OnboardingPlacement.Top -> OnboardingArrowSide.Bottom
    OnboardingPlacement.Bottom -> OnboardingArrowSide.Top
    OnboardingPlacement.Start -> OnboardingArrowSide.End
    OnboardingPlacement.End -> OnboardingArrowSide.Start
}

internal fun OnboardingPlacement.horizontalArrangement(): RevealOverlayArrangement.Horizontal? =
    when (this) {
        OnboardingPlacement.Start -> RevealOverlayArrangement.Start
        OnboardingPlacement.End -> RevealOverlayArrangement.End
        OnboardingPlacement.Top, OnboardingPlacement.Bottom -> null
    }

internal fun OnboardingPlacement.verticalArrangement(): RevealOverlayArrangement.Vertical? =
    when (this) {
        OnboardingPlacement.Top -> RevealOverlayArrangement.Top
        OnboardingPlacement.Bottom -> RevealOverlayArrangement.Bottom
        OnboardingPlacement.Start, OnboardingPlacement.End -> null
    }

@Composable
@ReadOnlyComposable
internal fun OnboardingPlacement.arrow(): Arrow = when (arrowSide()) {
    OnboardingArrowSide.Top -> Arrow.top()
    OnboardingArrowSide.Bottom -> Arrow.bottom()
    OnboardingArrowSide.Start -> Arrow.start()
    OnboardingArrowSide.End -> Arrow.end()
}
