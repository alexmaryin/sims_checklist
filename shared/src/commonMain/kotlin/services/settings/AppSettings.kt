package services.settings

import kotlinx.serialization.Serializable

/**
 * Small user-level preferences persisted in `settings.json` under the app data root.
 *
 * New fields must have defaults so that settings written by an older version can still be read.
 */
@Serializable
data class AppSettings(
    val shownOnboardingHints: Set<String> = emptySet(),
)
