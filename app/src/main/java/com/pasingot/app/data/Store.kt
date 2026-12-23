package com.pasingot.app.data

import android.content.Context
import android.util.AtomicFile
import com.pasingot.app.model.AppData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executors

/** Everything the app remembers, kept in one JSON file in the app's private storage. */
class Store private constructor(context: Context) {
    private val file = File(context.filesDir, "pasingot.json")
    private val atomic = AtomicFile(file)
    private val writer = Executors.newSingleThreadExecutor()
    private val state = MutableStateFlow(load())
    val data: StateFlow<AppData> = state

    private fun load(): AppData {
        if (!file.exists() && !File(file.path + ".bak").exists()) return AppData()
        return try {
            decode(atomic.readFully().decodeToString())
        } catch (e: Exception) {
            // Keep the unreadable file so it can be looked at, rather than overwriting it.
            runCatching { file.copyTo(File(file.path + ".unreadable"), overwrite = true) }
            AppData()
        }
    }

    @Synchronized
    fun update(change: (AppData) -> AppData) {
        val next = change(state.value)
        if (next == state.value) return
        state.value = next
        writer.execute {
            val out = atomic.startWrite()
            try {
                out.write(encode(next).encodeToByteArray())
                atomic.finishWrite(out)
            } catch (e: Exception) {
                atomic.failWrite(out)
            }
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
        fun encode(data: AppData): String = json.encodeToString(AppData.serializer(), data)
        fun decode(text: String): AppData = json.decodeFromString(AppData.serializer(), text)

        @Volatile private var instance: Store? = null
        fun get(context: Context): Store = instance ?: synchronized(this) {
            instance ?: Store(context.applicationContext).also { instance = it }
        }
    }
}
