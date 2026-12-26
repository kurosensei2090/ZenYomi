package xyz.zenyomi.desktop

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import xyz.zenyomi.desktop.data.DesktopDatabase
import xyz.zenyomi.desktop.data.LocalLibraryScanner
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class LocalLibraryScannerTest {

    @Test
    fun `scans local manga cbz archive and loads pages`(@TempDir tempDir: Path) {
        val seriesDir = Files.createDirectory(tempDir.resolve("Sample Series"))
        val cbzFile = seriesDir.resolve("Chapter 01.cbz")
        ZipOutputStream(Files.newOutputStream(cbzFile)).use { zip ->
            zip.putNextEntry(ZipEntry("001.png"))
            zip.write(byteArrayOf(1, 2, 3))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("002.jpg"))
            zip.write(byteArrayOf(4, 5, 6))
            zip.closeEntry()
        }

        val series = LocalLibraryScanner.scanLocalManga(tempDir)
        assertEquals(1, series.size)
        assertEquals("Sample Series", series.first().title)
        assertEquals(1, series.first().chapters.size)

        val chapter = series.first().chapters.first()
        assertTrue(chapter.isArchive)
        val pages = LocalLibraryScanner.loadChapterPages(chapter)
        assertEquals(2, pages.size)
    }

    @Test
    fun `scans local anime video files`(@TempDir tempDir: Path) {
        val seriesDir = Files.createDirectory(tempDir.resolve("Sample Anime"))
        Files.write(seriesDir.resolve("Episode 01.mkv"), byteArrayOf(10, 20, 30))

        val series = LocalLibraryScanner.scanLocalAnime(tempDir)
        assertEquals(1, series.size)
        assertEquals("Sample Anime", series.first().title)
        assertEquals(1, series.first().episodes.size)
        assertEquals("Episode 01", series.first().episodes.first().title)
    }

    @Test
    fun `initializes desktop sqlite databases`(@TempDir tempDir: Path) {
        val db = DesktopDatabase(
            mangaDbPath = tempDir.resolve("manga.db"),
            animeDbPath = tempDir.resolve("anime.db"),
        )
        try {
            assertTrue(Files.exists(tempDir.resolve("manga.db")))
            assertTrue(Files.exists(tempDir.resolve("anime.db")))
        } finally {
            db.close()
        }
    }
}
