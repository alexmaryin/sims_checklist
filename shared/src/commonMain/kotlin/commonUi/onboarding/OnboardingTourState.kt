package commonUi.onboarding

/**
 * Plain sequencing state for one visit to a screen.
 *
 * Hints are marked as shown only on advance or skip. Starting a hint or leaving the screen never
 * marks it, so an unfinished hint is presented again on a later visit. If the current target is
 * unavailable, the tour stops without marking anything.
 *
 * [total] is the number of hints that were pending when the visit started.
 */
class OnboardingTourState<T>(
    private val progress: OnboardingProgress<T>,
    hints: List<T>,
    private val order: (T) -> Int,
) {

    private val pending = hints
        .filterNot(progress::isShown)
        .sortedBy(order)
        .toMutableList()

    val total: Int = pending.size

    var current: T? = null
        private set

    val isActive: Boolean
        get() = current != null

    /** Position of [current] in the pending sequence, starting at 1. */
    val step: Int
        get() = if (current == null) 0 else total - pending.size

    /** `true` when the current hint is the last pending hint of this visit. */
    val isLast: Boolean
        get() = pending.isEmpty()

    /** Presents the first pending hint, or returns `null` when there is nothing to show. */
    fun start(): T? {
        current = pending.removeFirstOrNull()
        return current
    }

    /** Marks the current hint shown and presents the next pending hint, if any. */
    fun advance(): T? {
        current?.let(progress::markShown)
        current = pending.removeFirstOrNull()
        return current
    }

    /** Marks the current and every remaining hint shown, then ends the tour. */
    fun skip() {
        current?.let(progress::markShown)
        pending.forEach(progress::markShown)
        pending.clear()
        current = null
    }

    /** Stops the tour without marking anything, so the hint is retried on a later visit. */
    fun onTargetUnavailable() {
        pending.clear()
        current = null
    }
}
