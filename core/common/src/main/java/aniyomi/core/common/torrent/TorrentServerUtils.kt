package aniyomi.core.common.torrent

import aniyomi.core.common.torrent.model.Torrent
import xyz.secozzi.torrserver.TorrServer
import java.io.File
import java.net.URLEncoder
import kotlin.text.split

class TorrentServerUtils(
    preferences: TorrentPreferences,
    private val api: TorrentServerApi,
) {
    private val animeTrackers = preferences.torrServerTrackers().get()
        .split("\n")
        .joinToString(",\n")

    fun setTrackersList() {
        TorrServer.addTrackers(animeTrackers)
    }

    private val videoExtensions = setOf(
        "mkv", "mp4", "avi", "mov", "wmv", "flv", "webm", "m4v", "ts", "m2ts",
    )

    fun selectBestFileIndex(torr: Torrent, requestedIndex: Int?): Int {
        if (requestedIndex != null) return requestedIndex
        val stats = torr.fileStats.orEmpty()
        if (stats.isEmpty()) return 0
        val bestVideo = stats
            .filter { File(it.path).extension.lowercase() in videoExtensions }
            .maxByOrNull { it.length }
        val chosen = bestVideo ?: stats.maxByOrNull { it.length }
        return chosen?.id ?: 0
    }

    fun getTorrentPlayLink(torr: Torrent, index: Int? = null): String {
        val resolvedIndex = selectBestFileIndex(torr, index)
        val file = torr.fileStats?.firstOrNull {
            it.id == resolvedIndex
        }
        val name = file?.let { File(it.path).name } ?: torr.title
        return "http://127.0.0.1:${api.getPort()}/stream/${name.urlEncode()}?link=${torr.hash}&index=$resolvedIndex&play"
    }

    private fun String.urlEncode(): String = URLEncoder.encode(this, "utf8")
}
