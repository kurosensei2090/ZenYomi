package xyz.zenyomi.desktop.data

import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.io.path.extension
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension

data class LocalMangaSeries(
    val title: String,
    val directory: Path,
    val chapters: List<LocalMangaChapter>,
)

data class LocalMangaChapter(
    val title: String,
    val path: Path,
    val isArchive: Boolean,
)

data class LocalAnimeSeries(
    val title: String,
    val directory: Path,
    val episodes: List<LocalAnimeEpisode>,
)

data class LocalAnimeEpisode(
    val title: String,
    val path: Path,
    val sizeBytes: Long,
)

object LocalLibraryScanner {

    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
    private val archiveExtensions = setOf("cbz", "zip")
    private val videoExtensions = setOf("mp4", "mkv", "webm", "avi", "mov", "m4v")

    fun scanLocalManga(rootDir: Path = DesktopPaths.localMangaDir): List<LocalMangaSeries> {
        if (!Files.isDirectory(rootDir)) return emptyList()
        return Files.list(rootDir).use { stream ->
            stream
                .filter { it.isDirectory() }
                .sorted(compareBy { it.name.lowercase() })
                .map { seriesDir ->
                    val chapters = scanMangaChapters(seriesDir)
                    LocalMangaSeries(
                        title = seriesDir.name,
                        directory = seriesDir,
                        chapters = chapters,
                    )
                }
                .toList()
        }
    }

    private fun scanMangaChapters(seriesDir: Path): List<LocalMangaChapter> {
        return Files.list(seriesDir).use { stream ->
            stream
                .filter { path ->
                    (path.isRegularFile() && path.extension.lowercase() in archiveExtensions) ||
                        (path.isDirectory() && containsImages(path))
                }
                .sorted(compareBy { it.name.lowercase() })
                .map { path ->
                    val isArchive = path.isRegularFile()
                    LocalMangaChapter(
                        title = if (isArchive) path.nameWithoutExtension else path.name,
                        path = path,
                        isArchive = isArchive,
                    )
                }
                .toList()
        }
    }

    private fun containsImages(dir: Path): Boolean {
        return Files.list(dir).use { stream ->
            stream.anyMatch { it.isRegularFile() && it.extension.lowercase() in imageExtensions }
        }
    }

    fun loadChapterPages(chapter: LocalMangaChapter): List<ByteArray> {
        return if (chapter.isArchive) {
            ZipFile(chapter.path.toFile()).use { zip ->
                zip.entries().asSequence()
                    .filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in imageExtensions }
                    .sortedBy { it.name.lowercase() }
                    .map { entry -> zip.getInputStream(entry).use { it.readBytes() } }
                    .toList()
            }
        } else {
            Files.list(chapter.path).use { stream ->
                stream
                    .filter { it.isRegularFile() && it.extension.lowercase() in imageExtensions }
                    .sorted(compareBy { it.name.lowercase() })
                    .map { Files.readAllBytes(it) }
                    .toList()
            }
        }
    }

    fun scanLocalAnime(rootDir: Path = DesktopPaths.localAnimeDir): List<LocalAnimeSeries> {
        if (!Files.isDirectory(rootDir)) return emptyList()
        return Files.list(rootDir).use { stream ->
            stream
                .filter { it.isDirectory() }
                .sorted(compareBy { it.name.lowercase() })
                .map { seriesDir ->
                    val episodes = scanAnimeEpisodes(seriesDir)
                    LocalAnimeSeries(
                        title = seriesDir.name,
                        directory = seriesDir,
                        episodes = episodes,
                    )
                }
                .toList()
        }
    }

    private fun scanAnimeEpisodes(seriesDir: Path): List<LocalAnimeEpisode> {
        return Files.list(seriesDir).use { stream ->
            stream
                .filter { it.isRegularFile() && it.extension.lowercase() in videoExtensions }
                .sorted(compareBy { it.name.lowercase() })
                .map { path ->
                    LocalAnimeEpisode(
                        title = path.nameWithoutExtension,
                        path = path,
                        sizeBytes = Files.size(path),
                    )
                }
                .toList()
        }
    }
}
