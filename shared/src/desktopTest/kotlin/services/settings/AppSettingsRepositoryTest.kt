package services.settings

import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppSettingsRepositoryTest {

    private fun settingsFile(): File {
        val dir = Files.createTempDirectory("settings-test").toFile()
        return File(dir, SETTINGS_FILE_NAME)
    }

    @Test
    fun `first run uses defaults without creating an error condition`() {
        val file = settingsFile()
        val repository = AppSettingsRepository(file)

        assertEquals(AppSettings(), repository.settings)
        assertFalse(file.exists())
    }

    @Test
    fun `written settings survive a restart`() {
        val file = settingsFile()
        AppSettingsRepository(file).markHintShown("MainMenu")

        val restarted = AppSettingsRepository(file)

        assertEquals(setOf("MainMenu"), restarted.settings.shownOnboardingHints)
    }

    @Test
    fun `missing file falls back to defaults`() {
        val repository = AppSettingsRepository(settingsFile())

        assertTrue(repository.settings.shownOnboardingHints.isEmpty())
    }

    @Test
    fun `empty file falls back to defaults`() {
        val file = settingsFile().apply {
            parentFile.mkdirs()
            writeText("")
        }

        assertTrue(AppSettingsRepository(file).settings.shownOnboardingHints.isEmpty())
    }

    @Test
    fun `corrupt file falls back to defaults`() {
        val file = settingsFile().apply {
            parentFile.mkdirs()
            writeText("{ definitely not json")
        }

        assertTrue(AppSettingsRepository(file).settings.shownOnboardingHints.isEmpty())
    }

    @Test
    fun `unknown fields are ignored and known fields are read`() {
        val file = settingsFile().apply {
            parentFile.mkdirs()
            writeText(
                """
                {
                  "shownOnboardingHints": ["MainMenu"],
                  "fieldFromTheFuture": true
                }
                """.trimIndent()
            )
        }

        assertEquals(setOf("MainMenu"), AppSettingsRepository(file).settings.shownOnboardingHints)
    }

    @Test
    fun `reset clears shown hints and keeps the file valid`() {
        val file = settingsFile()
        val repository = AppSettingsRepository(file)
        repository.markHintShown("MainMenu")
        repository.markHintShown("Other")

        repository.resetShownHints()

        assertTrue(repository.settings.shownOnboardingHints.isEmpty())
        assertTrue(AppSettingsRepository(file).settings.shownOnboardingHints.isEmpty())
    }

    @Test
    fun `concurrent marks are all persisted`() {
        val file = settingsFile()
        val repository = AppSettingsRepository(file)
        val ids = (1..50).map { "Hint$it" }
        val executor = Executors.newFixedThreadPool(8)

        ids.forEach { id ->
            executor.submit { repository.markHintShown(id) }
        }
        executor.shutdown()
        assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS))

        val expected = ids.toSet()
        assertEquals(expected, repository.settings.shownOnboardingHints)
        assertEquals(expected, AppSettingsRepository(file).settings.shownOnboardingHints)
    }

    @Test
    fun `failed write leaves the previous settings readable`() {
        val file = settingsFile()
        val repository = AppSettingsRepository(file)
        repository.markHintShown("MainMenu")

        // A directory at the temp path makes the next write fail before it can touch the real file.
        val blocker = File(file.parentFile, "${file.name}.tmp")
        assertTrue(blocker.mkdirs())

        var failed = false
        try {
            repository.markHintShown("Other")
        } catch (_: Exception) {
            failed = true
        }

        assertTrue(failed, "the write should fail while the temp path is blocked")
        assertEquals(setOf("MainMenu"), repository.settings.shownOnboardingHints)
        assertEquals(setOf("MainMenu"), AppSettingsRepository(file).settings.shownOnboardingHints)
    }
}
