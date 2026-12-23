package com.pasingot.app.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The update.json file published with every release. */
@Serializable
data class Release(
    val versionCode: Long,
    val versionName: String,
    val sha256: String,
    val size: Long,
    val notes: List<String> = emptyList(),
) {
    /** Built here instead of being read from the file, so a release can't point somewhere else. */
    val apkUrl: String get() = "$HOME/releases/download/v$versionName/Pasingot.apk"

    companion object {
        const val HOME = "https://github.com/P1-ng/Pasingot"
        const val LATEST = "$HOME/releases/latest/download/update.json"
        const val MAX_APK = 100L * 1024 * 1024

        private val json = Json { ignoreUnknownKeys = true }
        private val version = Regex("""\d{1,4}(\.\d{1,4}){1,3}""")
        private val hash = Regex("[0-9a-f]{64}")

        /** Null when the file is broken or makes no sense. */
        fun parse(text: String): Release? = runCatching { json.decodeFromString(serializer(), text) }.getOrNull()
            ?.takeIf { version.matches(it.versionName) && hash.matches(it.sha256) && it.size in 1..MAX_APK }
            ?.let { r -> r.copy(notes = r.notes.take(8).map { it.take(200) }) }
    }
}
