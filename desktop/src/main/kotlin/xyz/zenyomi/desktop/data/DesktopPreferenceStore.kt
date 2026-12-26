package xyz.zenyomi.desktop.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

class DesktopPreferenceStore(
    private val file: Path = DesktopPaths.preferencesFile,
) : PreferenceStore {

    private val lock = Any()
    private val properties = Properties()
    private val keyEvents = MutableSharedFlow<String>(extraBufferCapacity = 64)

    init {
        if (Files.isRegularFile(file)) {
            Files.newInputStream(file).use { properties.load(it) }
        }
    }

    private fun persist() {
        Files.createDirectories(file.parent)
        Files.newOutputStream(file).use { properties.store(it, "ZenYomi Desktop Preferences") }
    }

    override fun getString(key: String, defaultValue: String): Preference<String> =
        DesktopPreference(
            key = key,
            defaultValue = defaultValue,
            reader = { properties.getProperty(key) ?: defaultValue },
            writer = { properties.setProperty(key, it) },
        )

    override fun getLong(key: String, defaultValue: Long): Preference<Long> =
        DesktopPreference(
            key = key,
            defaultValue = defaultValue,
            reader = { properties.getProperty(key)?.toLongOrNull() ?: defaultValue },
            writer = { properties.setProperty(key, it.toString()) },
        )

    override fun getInt(key: String, defaultValue: Int): Preference<Int> =
        DesktopPreference(
            key = key,
            defaultValue = defaultValue,
            reader = { properties.getProperty(key)?.toIntOrNull() ?: defaultValue },
            writer = { properties.setProperty(key, it.toString()) },
        )

    override fun getFloat(key: String, defaultValue: Float): Preference<Float> =
        DesktopPreference(
            key = key,
            defaultValue = defaultValue,
            reader = { properties.getProperty(key)?.toFloatOrNull() ?: defaultValue },
            writer = { properties.setProperty(key, it.toString()) },
        )

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> =
        DesktopPreference(
            key = key,
            defaultValue = defaultValue,
            reader = { properties.getProperty(key)?.toBooleanStrictOrNull() ?: defaultValue },
            writer = { properties.setProperty(key, it.toString()) },
        )

    override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
        DesktopPreference(
            key = key,
            defaultValue = defaultValue,
            reader = {
                val raw = properties.getProperty(key) ?: return@DesktopPreference defaultValue
                if (raw.isEmpty()) emptySet() else raw.split("\u001F").toSet()
            },
            writer = { properties.setProperty(key, it.joinToString("\u001F")) },
        )

    override fun <T> getObject(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> =
        DesktopPreference(
            key = key,
            defaultValue = defaultValue,
            reader = {
                val raw = properties.getProperty(key) ?: return@DesktopPreference defaultValue
                runCatching { deserializer(raw) }.getOrDefault(defaultValue)
            },
            writer = { properties.setProperty(key, serializer(it)) },
        )

    override fun getAll(): Map<String, *> = synchronized(lock) {
        properties.stringPropertyNames().associateWith { properties.getProperty(it) }
    }

    private inner class DesktopPreference<T>(
        private val key: String,
        private val defaultValue: T,
        private val reader: () -> T,
        private val writer: (T) -> Unit,
    ) : Preference<T> {

        override fun key(): String = key

        override fun get(): T = synchronized(lock) { reader() }

        override fun set(value: T) {
            synchronized(lock) {
                writer(value)
                persist()
            }
            keyEvents.tryEmit(key)
        }

        override fun isSet(): Boolean = synchronized(lock) {
            properties.containsKey(key)
        }

        override fun delete() {
            synchronized(lock) {
                properties.remove(key)
                persist()
            }
            keyEvents.tryEmit(key)
        }

        override fun defaultValue(): T = defaultValue

        override fun changes(): Flow<T> = keyEvents
            .filter { it == key }
            .onStart { emit(key) }
            .map { get() }

        override fun stateIn(scope: CoroutineScope): StateFlow<T> =
            changes().stateIn(scope, SharingStarted.Eagerly, get())
    }
}
