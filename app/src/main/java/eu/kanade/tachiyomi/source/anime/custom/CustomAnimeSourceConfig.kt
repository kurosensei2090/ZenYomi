package eu.kanade.tachiyomi.source.anime.custom

import org.json.JSONObject
import kotlin.math.abs

data class CatalogSelectors(
    val itemSelector: String = "",
    val titleSelector: String = "",
    val titleAttr: String = "",
    val urlSelector: String = "",
    val urlAttr: String = "href",
    val coverSelector: String = "",
    val coverAttr: String = "src",
    val nextPageSelector: String = "",
)

data class DetailsSelectors(
    val titleSelector: String = "",
    val coverSelector: String = "",
    val coverAttr: String = "src",
    val descriptionSelector: String = "",
    val statusSelector: String = "",
    val genreSelector: String = "",
    val authorSelector: String = "",
)

data class EpisodeSelectors(
    val itemSelector: String = "",
    val nameSelector: String = "",
    val nameAttr: String = "",
    val urlSelector: String = "",
    val urlAttr: String = "href",
    val numberRegex: String = "(\\d+(?:\\.\\d+)?)",
    val reverseOrder: Boolean = false,
)

data class VideoExtractionConfig(
    val mode: String = "auto", // "auto", "selector", "webview"
    val iframeSelector: String = "",
    val videoSelector: String = "video source, video",
    val videoAttr: String = "src",
    val subtitleSelector: String = "video track",
    val subtitleAttr: String = "src",
    val regex: String = "",
    val webviewTimeoutSeconds: Int = 12,
)

data class CustomAnimeSourceConfig(
    val schemaVersion: Int = 1,
    val id: String = "",
    val name: String,
    val lang: String = "en",
    val baseUrl: String,
    val userAgent: String = "",
    val headers: Map<String, String> = emptyMap(),
    val popularUrl: String = "",
    val latestUrl: String = "",
    val searchUrl: String = "",
    val catalog: CatalogSelectors = CatalogSelectors(),
    val details: DetailsSelectors = DetailsSelectors(),
    val episodes: EpisodeSelectors = EpisodeSelectors(),
    val video: VideoExtractionConfig = VideoExtractionConfig(),
) {
    val stableNumericId: Long
        get() {
            val key = id.ifBlank { "${name.trim().lowercase()}|${baseUrl.trim().lowercase()}" }
            return abs(key.hashCode().toLong() xor 0x4A534F4EL).coerceAtLeast(1L)
        }

    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("schemaVersion", schemaVersion)
            if (id.isNotBlank()) put("id", id)
            put("name", name)
            put("lang", lang)
            put("baseUrl", baseUrl)
            if (userAgent.isNotBlank()) put("userAgent", userAgent)
            if (headers.isNotEmpty()) {
                put("headers", JSONObject(headers))
            }
            put("popularUrl", popularUrl)
            put("latestUrl", latestUrl)
            put("searchUrl", searchUrl)
            put(
                "catalog",
                JSONObject().apply {
                    put("itemSelector", catalog.itemSelector)
                    put("titleSelector", catalog.titleSelector)
                    put("titleAttr", catalog.titleAttr)
                    put("urlSelector", catalog.urlSelector)
                    put("urlAttr", catalog.urlAttr)
                    put("coverSelector", catalog.coverSelector)
                    put("coverAttr", catalog.coverAttr)
                    put("nextPageSelector", catalog.nextPageSelector)
                },
            )
            put(
                "details",
                JSONObject().apply {
                    put("titleSelector", details.titleSelector)
                    put("coverSelector", details.coverSelector)
                    put("coverAttr", details.coverAttr)
                    put("descriptionSelector", details.descriptionSelector)
                    put("statusSelector", details.statusSelector)
                    put("genreSelector", details.genreSelector)
                    put("authorSelector", details.authorSelector)
                },
            )
            put(
                "episodes",
                JSONObject().apply {
                    put("itemSelector", episodes.itemSelector)
                    put("nameSelector", episodes.nameSelector)
                    put("nameAttr", episodes.nameAttr)
                    put("urlSelector", episodes.urlSelector)
                    put("urlAttr", episodes.urlAttr)
                    put("numberRegex", episodes.numberRegex)
                    put("reverseOrder", episodes.reverseOrder)
                },
            )
            put(
                "video",
                JSONObject().apply {
                    put("mode", video.mode)
                    put("iframeSelector", video.iframeSelector)
                    put("videoSelector", video.videoSelector)
                    put("videoAttr", video.videoAttr)
                    put("subtitleSelector", video.subtitleSelector)
                    put("subtitleAttr", video.subtitleAttr)
                    put("regex", video.regex)
                    put("webviewTimeoutSeconds", video.webviewTimeoutSeconds)
                },
            )
        }
    }

    fun toPrettyJson(): String = toJson().toString(2)

    companion object {
        fun fromJsonString(raw: String): CustomAnimeSourceConfig {
            val obj = JSONObject(raw)
            return fromJson(obj)
        }

        fun fromJson(obj: JSONObject): CustomAnimeSourceConfig {
            val name = obj.optString("name", "").trim()
            val baseUrl = obj.optString("baseUrl", "").trim().trimEnd('/')
            require(name.isNotBlank()) { "Source 'name' is required" }
            require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
                "Source 'baseUrl' must start with http:// or https://"
            }

            val headersMap = mutableMapOf<String, String>()
            obj.optJSONObject("headers")?.let { hObj ->
                hObj.keys().forEach { k ->
                    val v = hObj.optString(k, "")
                    if (v.isNotBlank()) headersMap[k] = v
                }
            }

            val catObj = obj.optJSONObject("catalog") ?: JSONObject()
            val detObj = obj.optJSONObject("details") ?: JSONObject()
            val epObj = obj.optJSONObject("episodes") ?: JSONObject()
            val vidObj = obj.optJSONObject("video") ?: JSONObject()

            return CustomAnimeSourceConfig(
                schemaVersion = obj.optInt("schemaVersion", 1),
                id = obj.optString("id", "").trim(),
                name = name,
                lang = obj.optString("lang", "en").trim().ifBlank { "en" },
                baseUrl = baseUrl,
                userAgent = obj.optString("userAgent", "").trim(),
                headers = headersMap,
                popularUrl = obj.optString("popularUrl", "").trim(),
                latestUrl = obj.optString("latestUrl", "").trim(),
                searchUrl = obj.optString("searchUrl", "").trim(),
                catalog = CatalogSelectors(
                    itemSelector = catObj.optString("itemSelector", "").trim(),
                    titleSelector = catObj.optString("titleSelector", "").trim(),
                    titleAttr = catObj.optString("titleAttr", "").trim(),
                    urlSelector = catObj.optString("urlSelector", "").trim(),
                    urlAttr = catObj.optString("urlAttr", "href").trim().ifBlank { "href" },
                    coverSelector = catObj.optString("coverSelector", "").trim(),
                    coverAttr = catObj.optString("coverAttr", "src").trim().ifBlank { "src" },
                    nextPageSelector = catObj.optString("nextPageSelector", "").trim(),
                ),
                details = DetailsSelectors(
                    titleSelector = detObj.optString("titleSelector", "").trim(),
                    coverSelector = detObj.optString("coverSelector", "").trim(),
                    coverAttr = detObj.optString("coverAttr", "src").trim().ifBlank { "src" },
                    descriptionSelector = detObj.optString("descriptionSelector", "").trim(),
                    statusSelector = detObj.optString("statusSelector", "").trim(),
                    genreSelector = detObj.optString("genreSelector", "").trim(),
                    authorSelector = detObj.optString("authorSelector", "").trim(),
                ),
                episodes = EpisodeSelectors(
                    itemSelector = epObj.optString("itemSelector", "").trim(),
                    nameSelector = epObj.optString("nameSelector", "").trim(),
                    nameAttr = epObj.optString("nameAttr", "").trim(),
                    urlSelector = epObj.optString("urlSelector", "").trim(),
                    urlAttr = epObj.optString("urlAttr", "href").trim().ifBlank { "href" },
                    numberRegex = epObj.optString("numberRegex", "(\\d+(?:\\.\\d+)?)").trim(),
                    reverseOrder = epObj.optBoolean("reverseOrder", false),
                ),
                video = VideoExtractionConfig(
                    mode = vidObj.optString("mode", "auto").trim().ifBlank { "auto" },
                    iframeSelector = vidObj.optString("iframeSelector", "").trim(),
                    videoSelector = vidObj.optString("videoSelector", "video source, video").trim(),
                    videoAttr = vidObj.optString("videoAttr", "src").trim().ifBlank { "src" },
                    subtitleSelector = vidObj.optString("subtitleSelector", "video track").trim(),
                    subtitleAttr = vidObj.optString("subtitleAttr", "src").trim().ifBlank { "src" },
                    regex = vidObj.optString("regex", "").trim(),
                    webviewTimeoutSeconds = vidObj.optInt("webviewTimeoutSeconds", 12).coerceIn(5, 30),
                ),
            )
        }

        val SAMPLE_TEMPLATE_JSON: String = CustomAnimeSourceConfig(
            id = "my-custom-source",
            name = "My Custom Source",
            lang = "en",
            baseUrl = "https://example.com",
            popularUrl = "/anime?page={page}",
            latestUrl = "/latest?page={page}",
            searchUrl = "/search?q={query}&page={page}",
            catalog = CatalogSelectors(
                itemSelector = "div.anime-card",
                titleSelector = "h3.title",
                urlSelector = "a",
                urlAttr = "href",
                coverSelector = "img",
                coverAttr = "src",
                nextPageSelector = "a.next",
            ),
            details = DetailsSelectors(
                titleSelector = "h1.anime-title",
                coverSelector = "div.poster img",
                coverAttr = "src",
                descriptionSelector = "div.synopsis",
                genreSelector = "div.genres a",
            ),
            episodes = EpisodeSelectors(
                itemSelector = "ul.episodes li a",
                nameSelector = "",
                urlSelector = "",
                urlAttr = "href",
                numberRegex = "(\\d+(?:\\.\\d+)?)",
                reverseOrder = false,
            ),
            video = VideoExtractionConfig(
                mode = "auto",
                iframeSelector = "iframe",
                videoSelector = "video source, video",
                videoAttr = "src",
                subtitleSelector = "video track",
                subtitleAttr = "src",
                regex = "",
                webviewTimeoutSeconds = 12,
            ),
        ).toPrettyJson()
    }
}
