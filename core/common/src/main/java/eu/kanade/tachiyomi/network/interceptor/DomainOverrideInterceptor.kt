package eu.kanade.tachiyomi.network.interceptor

import android.content.Context
import eu.kanade.tachiyomi.network.SourceDomainOverride
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

class DomainOverrideInterceptor(
    private val context: Context,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val overrideBase = SourceDomainOverride.findOverrideForHost(context, original.url.host)
            ?: return chain.proceed(original)
        val overrideParsed = overrideBase.toHttpUrlOrNull()
            ?: return chain.proceed(original)

        val newUrl = original.url.newBuilder()
            .scheme(overrideParsed.scheme)
            .host(overrideParsed.host)
            .port(overrideParsed.port)
            .build()

        val builder = original.newBuilder().url(newUrl)

        val referer = original.header("Referer")
        if (!referer.isNullOrBlank()) {
            builder.header("Referer", SourceDomainOverride.rewriteUrl(context, referer))
        }
        val origin = original.header("Origin")
        if (!origin.isNullOrBlank()) {
            val rewrittenOrigin = SourceDomainOverride.rewriteUrl(context, origin).toHttpUrlOrNull()
            if (rewrittenOrigin != null) {
                builder.header("Origin", "${rewrittenOrigin.scheme}://${rewrittenOrigin.host}")
            }
        }

        return chain.proceed(builder.build())
    }
}
