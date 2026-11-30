package services.settings

import kotlinx.serialization.json.Json
import services.storage.getAppDataDir
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

const val SETTINGS_FILE_NAME = "settings.json"

/**
 * Owns the local app settings file.
 *
 * Reads are served from an in-memory cache; every successful update writes the complete settings
 * object to a temporary file and atomically replaces [file], so an interrupted write can never
 * leave a partially written settings file behind.
 */
class AppSettingsRepository(
    private val file: File = File(getAppDataDir(), SETTINGS_FILE_NAME),
) {

    private val lock = Any()

    private var cache: AppSettings = load()

    /** Current settings. Always reflects the last successful write. */
    val settings: AppSettings
        get() = synchronized(lock) { cache }

    /** Adds [hintId] to the shown onboarding hints, if it is not already there. */
    fun markHintShown(hintId: String): AppSettings = update { current ->
        current.copy(shownOnboardingHints = current.shownOnboardingHints + hintId)
    }

    /** Clears onboarding progress without changing any other setting. */
    fun resetShownHints(): AppSettings = update { current ->
        current.copy(shownOnboardingHints = emptySet())
    }

    private fun update(transform: (AppSettings) -> AppSettings): AppSettings = synchronized(lock) {
        val next = transform(cache)
        if (next == cache) return cache
        write(next)
        cache = next
        next
    }

    private fun load(): AppSettings = try {
        if (!file.exists()) {
            AppSettings()
        } else {
            json.decodeFromString<AppSettings>(file.readText())
        }
    } catch (_: Exception) {
        AppSettings()
    }

    private fun write(settings: AppSettings) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeText(json.encodeToString(settings))
        try {
            Files.move(
                temp.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private companion object {
        val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
        }
    }
}
