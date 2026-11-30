package eu.kanade.tachiyomi.ui.player.loader

import android.content.Context
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.Video

object PreferredServerPreferences {
    private const val PREFS_NAME = "preferred_server_by_source"
    private val RESOLUTION_REGEX = Regex("""(?i)\b(2160p|4k|1440p|1080p|720p|480p|360p|240p)\b""")

    fun getPreferredServer(context: Context, sourceId: Long): String? {
        if (sourceId <= 0L) return null
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(sourceId.toString(), null)
            ?.takeIf { it.isNotBlank() }
    }

    fun getPreferredQuality(context: Context, sourceId: Long): String? {
        if (sourceId <= 0L) return null
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("${sourceId}_quality", null)
            ?.takeIf { it.isNotBlank() }
    }

    fun setPreferredServer(
        context: Context,
        sourceId: Long,
        hosterName: String,
        videoTitle: String? = null,
    ) {
        if (sourceId <= 0L || hosterName.isBlank() || hosterName == Hoster.NO_HOSTER_LIST) return
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(sourceId.toString(), hosterName.trim())
        val qualityTag = extractQualityTag(videoTitle)
        if (!qualityTag.isNullOrBlank()) {
            editor.putString("${sourceId}_quality", qualityTag)
        }
        editor.apply()
    }

    fun extractQualityTag(videoTitle: String?): String? {
        val raw = videoTitle?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return RESOLUTION_REGEX.find(raw)?.groupValues?.getOrNull(1)?.lowercase() ?: raw
    }

    fun findMatchingHoster(hosters: List<Hoster>, preferredName: String): Hoster? {
        val target = preferredName.trim()
        return hosters.firstOrNull { it.hosterName.equals(target, ignoreCase = true) }
            ?: hosters.firstOrNull {
                it.hosterName.contains(target, ignoreCase = true) ||
                    target.contains(it.hosterName, ignoreCase = true)
            }
    }

    fun prioritizeVideosByQuality(videos: List<Video>, preferredQuality: String?): List<Video> {
        val target = preferredQuality?.trim()?.takeIf { it.isNotBlank() } ?: return videos
        if (videos.size <= 1) return videos
        return videos.withIndex()
            .sortedWith(
                compareBy(
                    { (_, video) ->
                        when {
                            video.videoTitle.equals(target, ignoreCase = true) -> 0
                            video.videoTitle.contains(target, ignoreCase = true) ||
                                video.quality.contains(target, ignoreCase = true) -> 1
                            else -> 2
                        }
                    },
                    { (index, _) -> index },
                ),
            )
            .map { it.value }
    }

    fun findBestMatchingVideo(videos: List<Video>, preferredQuality: String?): Video? {
        return prioritizeVideosByQuality(videos, preferredQuality).firstOrNull()
    }
}
