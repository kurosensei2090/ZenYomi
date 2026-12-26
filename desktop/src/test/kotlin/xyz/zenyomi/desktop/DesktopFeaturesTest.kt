package xyz.zenyomi.desktop

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import xyz.zenyomi.desktop.data.DesktopPreferenceStore
import xyz.zenyomi.desktop.extension.DesktopExtensionManager
import java.nio.file.Files
import java.nio.file.Path

class DesktopFeaturesTest {

    @Test
    fun `persists preferences across store instances`(@TempDir tempDir: Path) {
        val prefsFile = tempDir.resolve("prefs.properties")
        val store1 = DesktopPreferenceStore(prefsFile)
        store1.getBoolean("amoled_dark", false).set(true)
        store1.getString("start_tab", "MANGA").set("ANIME")
        store1.getInt("library_columns", 4).set(6)

        val store2 = DesktopPreferenceStore(prefsFile)
        assertTrue(store2.getBoolean("amoled_dark", false).get())
        assertEquals("ANIME", store2.getString("start_tab", "MANGA").get())
        assertEquals(6, store2.getInt("library_columns", 4).get())
    }

    @Test
    fun `adds and removes user extension repositories`(@TempDir tempDir: Path) {
        val extDir = Files.createDirectory(tempDir.resolve("extensions"))
        val reposFile = tempDir.resolve("repos.json")
        val manager = DesktopExtensionManager(extensionsDir = extDir, reposFile = reposFile)

        assertTrue(manager.loadRepos().isEmpty())

        val added = manager.addRepo("https://example.com/repo/index.min.json").getOrThrow()
        assertEquals(1, added.size)
        assertEquals("example.com", added.first().name)

        val afterRemove = manager.removeRepo("https://example.com/repo/index.min.json")
        assertTrue(afterRemove.isEmpty())
    }
}
