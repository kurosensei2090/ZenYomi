package eu.kanade.tachiyomi.animesource.model

import fi.iki.elonen.NanoHTTPD
import java.util.logging.Level
import java.util.logging.Logger

open class HttpServer : NanoHTTPD(0) {
    val url: String
        get() = "http://localhost:$listeningPort"

    fun isRunning(): Boolean {
        return isRunning
    }

    @Volatile
    private var isRunning = false

    override fun start() {
        try {
            super.start()
            isRunning = true
        } catch (e: Exception) {
            Logger.getLogger(HttpServer::class.java.name).log(Level.FINE, "Failed to start http server", e)
        }
    }

    override fun stop() {
        super.stop()
        isRunning = false
    }

    companion object {
        const val PLACEHOLDER_URL = "http://localhost:1"
    }
}
