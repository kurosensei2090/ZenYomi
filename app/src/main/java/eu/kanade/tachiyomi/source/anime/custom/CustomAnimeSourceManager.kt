package eu.kanade.tachiyomi.source.anime.custom

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.io.File

class CustomAnimeSourceManager private constructor(private val context: Context) {

    private val sourcesDir = File(context.filesDir, "custom_anime_sources").apply { mkdirs() }

    private val _configsFlow = MutableStateFlow<List<CustomAnimeSourceConfig>>(emptyList())
    val configsFlow: StateFlow<List<CustomAnimeSourceConfig>> = _configsFlow.asStateFlow()

    private val _sourcesFlow = MutableStateFlow<List<ConfigurableAnimeSource>>(emptyList())
    val sourcesFlow: StateFlow<List<ConfigurableAnimeSource>> = _sourcesFlow.asStateFlow()

    init {
        reloadAll()
    }

    @Synchronized
    fun reloadAll() {
        val loaded = sourcesDir.listFiles { file ->
            file.isFile && file.extension.equals("json", ignoreCase = true)
        }?.sortedBy { it.name.lowercase() }
            ?.mapNotNull { file ->
                runCatching {
                    CustomAnimeSourceConfig.fromJsonString(file.readText())
                }.getOrNull()
            }
            .orEmpty()

        _configsFlow.value = loaded
        _sourcesFlow.value = loaded.map { ConfigurableAnimeSource(context.applicationContext, it) }
    }

    fun importJson(rawJson: String): List<CustomAnimeSourceConfig> {
        val trimmed = rawJson.trim()
        val configs = if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(CustomAnimeSourceConfig.fromJson(obj))
                }
            }
        } else {
            listOf(CustomAnimeSourceConfig.fromJsonString(trimmed))
        }
        require(configs.isNotEmpty()) { "No valid source definitions found in JSON" }
        configs.forEach { writeConfigFile(it) }
        reloadAll()
        return configs
    }

    fun saveConfig(config: CustomAnimeSourceConfig) {
        writeConfigFile(config)
        reloadAll()
    }

    fun deleteConfig(config: CustomAnimeSourceConfig) {
        fileFor(config).delete()
        reloadAll()
    }

    private fun writeConfigFile(config: CustomAnimeSourceConfig) {
        fileFor(config).writeText(config.toPrettyJson())
    }

    private fun fileFor(config: CustomAnimeSourceConfig): File {
        return File(sourcesDir, "${config.stableNumericId}.json")
    }

    companion object {
        @Volatile
        private var instance: CustomAnimeSourceManager? = null

        fun getInstance(context: Context): CustomAnimeSourceManager {
            return instance ?: synchronized(this) {
                instance ?: CustomAnimeSourceManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
