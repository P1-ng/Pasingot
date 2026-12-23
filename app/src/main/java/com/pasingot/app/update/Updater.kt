package com.pasingot.app.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed interface UpdateState {
    data object Idle : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val part: Float) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val release: Release, val why: String) : UpdateState
}

/**
 * Finds, downloads and installs new versions from the project's GitHub releases.
 *
 * A download is only handed to Android if it is this same app, newer, and signed with the same
 * private key as the copy already installed. That key isn't on GitHub, so nobody else can publish
 * an update, even with access to the repository. Android checks the signature again itself.
 */
class Updater(private val context: Context) {
    private val installed: PackageInfo = context.packageManager.getPackageInfo(context.packageName, SIGNERS)
    val versionName: String = installed.versionName.orEmpty()

    /** The newest release if it's newer than this one, or null when up to date. Throws when offline. */
    suspend fun check(): Release? = withContext(Dispatchers.IO) {
        val c = open(Release.LATEST)
        try {
            val bytes = c.inputStream.use { it.readUpTo(64 * 1024) }
            val release = Release.parse(bytes.decodeToString()) ?: throw IOException("Unreadable update file")
            release.takeIf { it.versionCode > installed.code() }
        } finally {
            c.disconnect()
        }
    }

    suspend fun download(release: Release, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { deleteRecursively(); mkdirs() }
        val file = File(dir, "Pasingot.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        val c = open(release.apkUrl)
        var total = 0L
        try {
            c.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > release.size) throw Rejected("The download is larger than expected.")
                        digest.update(buffer, 0, n)
                        out.write(buffer, 0, n)
                        progress(total.toFloat() / release.size)
                    }
                }
            }
        } finally {
            c.disconnect()
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        if (total != release.size || hash != release.sha256) {
            file.delete()
            throw Rejected("The download was damaged. Try again.")
        }
        verify(file)
        file
    }

    /** Throws unless [file] is a newer Pasingot signed with the same key as this one. */
    private fun verify(file: File) {
        val problem = context.packageManager.getPackageArchiveInfo(file.path, SIGNERS).let { new ->
            when {
                new == null -> "The download isn't an Android app."
                new.packageName != context.packageName -> "The download is a different app."
                new.code() <= installed.code() -> "The download isn't newer than this version."
                new.signers().isEmpty() || new.signers() != installed.signers() -> "The download isn't signed by Pasingot's maker, so it was blocked."
                else -> null
            }
        } ?: return
        file.delete()
        throw Rejected(problem)
    }

    /** Hands the verified file to Android, which then asks the user to confirm. */
    suspend fun install(file: File) = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("Pasingot.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            // Android fills in the result, so this has to be mutable. It can only reach our own receiver.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            session.commit(PendingIntent.getBroadcast(context, id, Intent(context, InstallReceiver::class.java), flags).intentSender)
        }
    }

    fun mayInstall(): Boolean = context.packageManager.canRequestPackageInstalls()
    fun permissionIntent() = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    private fun open(address: String): HttpURLConnection {
        val c = URL(address).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 20_000
        c.useCaches = false
        c.setRequestProperty("User-Agent", "Pasingot")
        if (c.responseCode != 200 || c.url.protocol != "https") {
            c.disconnect()
            throw IOException("HTTP ${c.responseCode}")
        }
        return c
    }

    private fun java.io.InputStream.readUpTo(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            out.write(buffer, 0, n)
            if (out.size() > limit) throw IOException("Update file too large")
        }
    }

    /** Something about the download was wrong. The message is shown to the user. */
    class Rejected(message: String) : Exception(message)

    companion object {
        /** Problems reported by Android's installer, picked up by the app's screen. */
        val installProblem = MutableStateFlow<String?>(null)

        @Suppress("DEPRECATION")
        private val SIGNERS = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

        @Suppress("DEPRECATION")
        private fun PackageInfo.code(): Long = if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()

        @Suppress("DEPRECATION")
        private fun PackageInfo.signers(): Set<Signature> =
            (if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures).orEmpty().toSet()
    }
}

class InstallReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.installProblem.value = "The update was cancelled."
            PackageInstaller.STATUS_FAILURE_STORAGE -> Updater.installProblem.value = "There isn't enough free space on this phone."
            PackageInstaller.STATUS_FAILURE_BLOCKED -> Updater.installProblem.value = "This phone blocked the update."
            else -> Updater.installProblem.value = "Android couldn't install the update."
        }
    }
}
