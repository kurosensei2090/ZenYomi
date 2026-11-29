package eu.kanade.tachiyomi.ui.player.loader

import android.content.Context
import eu.kanade.tachiyomi.animesource.model.Hoster

object PreferredServerPreferences {
    private const val PREFS_NAME = "preferred_server_by_source"

    fun getPreferredServer(context: Context, sourceId: Long): String? {
        if (sourceId <= 0L) return null
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(sourceId.toString(), null)
            ?.takeIf { it.isNotBlank() }
    }

    fun setPreferredServer(context: Context, sourceId: Long, hosterName: String) {
        if (sourceId <= 0L || hosterName.isBlank() || hosterName == Hoster.NO_HOSTER_LIST) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(sourceId.toString(), hosterName.trim())
            .apply()
    }

    fun findMatchingHoster(hosters: List<Hoster>, preferredName: String): Hoster? {
        val target = preferredName.trim()
        return hosters.firstOrNull { it.hosterName.equals(target, ignoreCase = true) }
            ?: hosters.firstOrNull {
                it.hosterName.contains(target, ignoreCase = true) ||
                    target.contains(it.hosterName, ignoreCase = true)
            }
    }
}
