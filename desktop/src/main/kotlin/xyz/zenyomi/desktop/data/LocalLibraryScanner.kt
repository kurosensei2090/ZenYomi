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
    private val videoExtensions = setOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "flv")

    fun scanLocalManga(rootDir: Path = DesktopPaths.localMangaDir): List<LocalMangaSeries> {
        val roots = buildList {
            if (Files.isDirectory(rootDir)) add(rootDir)
            val parent = DesktopPaths.storageDir
            if (rootDir == DesktopPaths.localMangaDir && Files.isDirectory(parent) && parent != rootDir) {
                add(parent)
            }
        }
        if (roots.isEmpty()) return emptyList()

        val results = mutableListOf<LocalMangaSeries>()
        val seenDirs = mutableSetOf<Path>()

        for (dir in roots) {
            // Direct archives in root
            val directArchives = Files.list(dir).use { stream ->
                stream
                    .filter { it.isRegularFile() && it.extension.lowercase() in archiveExtensions }
                    .sorted(compareBy { it.name.lowercase() })
                    .map { path ->
                        LocalMangaChapter(
                            title = path.nameWithoutExtension,
                            path = path,
                            isArchive = true,
                        )
                    }
                    .toList()
            }
            if (directArchives.isNotEmpty()) {
                results.add(
                    LocalMangaSeries(
                        title = dir.name.ifBlank { "Local Manga" },
                        directory = dir,
                        chapters = directArchives,
                    ),
                )
            }

            // Subfolders
            Files.list(dir).use { stream ->
                stream
                    .filter { it.isDirectory() }
                    .filter {
                        val lower = it.name.lowercase()
                        lower != "local" && lower != "localanime" && lower != "extensions"
                    }
                    .sorted(compareBy { it.name.lowercase() })
                    .forEach { seriesDir ->
                        if (seenDirs.add(seriesDir.toAbsolutePath())) {
                            val chapters = scanMangaChapters(seriesDir)
                            if (chapters.isNotEmpty()) {
                                results.add(
                                    LocalMangaSeries(
                                        title = seriesDir.name,
                                        directory = seriesDir,
                                        chapters = chapters,
                                    ),
                                )
                            } else if (containsImages(seriesDir)) {
                                results.add(
                                    LocalMangaSeries(
                                        title = seriesDir.name,
                                        directory = seriesDir,
                                        chapters = listOf(
                                            LocalMangaChapter(
                                                title = seriesDir.name,
                                                path = seriesDir,
                                                isArchive = false,
                                            ),
                                        ),
                                    ),
                                )
                            }
                        }
                    }
            }
        }
        return results.sortedBy { it.title.lowercase() }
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
        return runCatching {
            Files.list(dir).use { stream ->
                stream.anyMatch { it.isRegularFile() && it.extension.lowercase() in imageExtensions }
            }
        }.getOrDefault(false)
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
        val roots = buildList {
            if (Files.isDirectory(rootDir)) add(rootDir)
            val parent = DesktopPaths.storageDir
            if (rootDir == DesktopPaths.localAnimeDir && Files.isDirectory(parent) && parent != rootDir) {
                add(parent)
            }
        }
        if (roots.isEmpty()) return emptyList()

        val results = mutableListOf<LocalAnimeSeries>()
        val seenDirs = mutableSetOf<Path>()

        for (dir in roots) {
            // Direct video files inside the selected folder
            val directVideos = scanAnimeEpisodes(dir)
            if (directVideos.isNotEmpty()) {
                results.add(
                    LocalAnimeSeries(
                        title = dir.name.ifBlank { "Local Videos" },
                        directory = dir,
                        episodes = directVideos,
                    ),
                )
            }

            // Subfolders
            Files.list(dir).use { stream ->
                stream
                    .filter { it.isDirectory() }
                    .filter {
                        val lower = it.name.lowercase()
                        lower != "local" && lower != "localanime" && lower != "extensions"
                    }
                    .sorted(compareBy { it.name.lowercase() })
                    .forEach { seriesDir ->
                        if (seenDirs.add(seriesDir.toAbsolutePath())) {
                            val episodes = scanAnimeEpisodes(seriesDir)
                            if (episodes.isNotEmpty()) {
                                results.add(
                                    LocalAnimeSeries(
                                        title = seriesDir.name,
                                        directory = seriesDir,
                                        episodes = episodes,
                                    ),
                                )
                            }
                        }
                    }
            }
        }
        return results.sortedBy { it.title.lowercase() }
    }

    private fun scanAnimeEpisodes(seriesDir: Path): List<LocalAnimeEpisode> {
        return runCatching {
            Files.list(seriesDir).use { stream ->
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
        }.getOrDefault(emptyList())
    }
}
