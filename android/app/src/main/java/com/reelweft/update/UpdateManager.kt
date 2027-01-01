package com.reelweft.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.reelweft.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateInfo(
    val tag: String,
    val versionCode: Int,
    val versionName: String,
    val commit: String,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val notes: String,
)

class UpdateException(message: String) : Exception(message)

class UpdateManager(private val context: Context) {
    private val app = context.applicationContext
    private val updateDir: File
        get() = File(app.cacheDir, "updates")
    private val updateFile: File
        get() = File(updateDir, "reelweft-update.apk")

    private fun apiConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            useCaches = false
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Reelweft/${BuildConfig.VERSION_NAME}")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("Cache-Control", "no-cache, no-store")
            setRequestProperty("Pragma", "no-cache")
        }

    suspend fun checkForUpdate(channel: UpdateChannel): UpdateInfo? = withContext(Dispatchers.IO) {
        val releasesUrl = "https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases?per_page=100"
        val connection = apiConnection(releasesUrl)
        try {
            val code = connection.responseCode
            if (code == 404) return@withContext null
            if (code !in 200..299) throw UpdateException("GitHub returned HTTP $code")
            val releases = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })

            // Always inspect the newest matching release first. This jumps straight to
            // the latest build instead of stopping at the next numbered release, and it
            // picks up builds published while the app is already open.
            val candidates = (0 until releases.length())
                .mapNotNull { releases.optJSONObject(it) }
                .filter { release ->
                    !release.optBoolean("draft", false) &&
                        releaseMatchesChannel(
                            channel = channel,
                            prerelease = release.optBoolean("prerelease", false),
                            tag = release.optString("tag_name"),
                        )
                }
                .sortedByDescending { release ->
                    release.optString("published_at").ifBlank { release.optString("created_at") }
                }

            for (release in candidates) {
                val assets = release.optJSONArray("assets") ?: continue
                val manifestAsset = findAsset(assets, manifestAssetName(channel)) ?: continue
                val manifest = runCatching {
                    fetchObject(manifestAsset.optString("browser_download_url"))
                }.getOrNull() ?: continue
                val info = parseManifest(manifest) ?: continue
                if (info.versionCode <= BuildConfig.VERSION_CODE) return@withContext null
                return@withContext info
            }
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun findAsset(assets: JSONArray, name: String): JSONObject? {
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.optString("name") == name) return asset
        }
        return null
    }

    private fun fetchObject(url: String): JSONObject {
        val connection = apiConnection(url)
        try {
            if (connection.responseCode !in 200..299) {
                throw UpdateException("GitHub returned HTTP ${connection.responseCode}")
            }
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun parseManifest(json: JSONObject): UpdateInfo? {
        val versionCode = json.optInt("versionCode", 0)
        val apkUrl = json.optString("apkUrl")
        if (versionCode <= 0 || apkUrl.isBlank()) return null
        return UpdateInfo(
            tag = json.optString("tag"),
            versionCode = versionCode,
            versionName = json.optString("versionName"),
            commit = json.optString("commit"),
            apkUrl = apkUrl,
            sha256 = json.optString("sha256").lowercase(),
            sizeBytes = json.optLong("sizeBytes", 0),
            notes = json.optString("notes"),
        )
    }

    /** Returns the cached APK only when it is still byte-for-byte the offered release. */
    suspend fun verifiedCachedApk(info: UpdateInfo): File? = withContext(Dispatchers.IO) {
        val cached = updateFile
        if (!cached.isFile) return@withContext null
        try {
            validateApk(cached, info)
            cached
        } catch (_: Exception) {
            cached.delete()
            null
        }
    }

    suspend fun download(info: UpdateInfo, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            var lastError: Exception? = null
            for (attempt in 0 until DOWNLOAD_ATTEMPTS) {
                try {
                    return@withContext downloadOnce(info, onProgress)
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < DOWNLOAD_ATTEMPTS - 1) {
                        delay(700L * (attempt + 1))
                    }
                }
            }
            throw lastError ?: UpdateException("Could not download the update")
        }

    private fun downloadOnce(info: UpdateInfo, onProgress: (Float) -> Unit): File {
        updateDir.mkdirs()
        val partial = File(updateDir, "reelweft-update.apk.part")
        val target = updateFile
        partial.delete()
        target.delete()

        val connection = apiConnection(info.apkUrl)
        try {
            if (connection.responseCode !in 200..299) {
                throw UpdateException("Download server returned HTTP ${connection.responseCode}")
            }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        if (total > 0) onProgress((downloaded.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            if (info.sizeBytes > 0 && downloaded != info.sizeBytes) {
                partial.delete()
                throw UpdateException("The downloaded size does not match the update manifest.")
            }
            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            if (info.sha256.isNotBlank() && actualHash != info.sha256) {
                partial.delete()
                throw UpdateException("Checksum mismatch. The update was discarded.")
            }
            if (!partial.renameTo(target)) {
                partial.delete()
                throw UpdateException("Could not save the downloaded update")
            }
        } catch (e: Exception) {
            runCatching { connection.disconnect() }
            throw e
        }
        runCatching { connection.disconnect() }
        try {
            validateApk(target, info)
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        return target
    }

    private fun validateApk(apk: File, info: UpdateInfo) {
        if (info.sizeBytes > 0 && apk.length() != info.sizeBytes) {
            throw UpdateException("The update size does not match the release manifest.")
        }
        if (info.sha256.isNotBlank() && sha256(apk) != info.sha256) {
            throw UpdateException("The update checksum does not match the release manifest.")
        }
        verifyArchive(apk, info.versionCode)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun verifyArchive(apk: File, expectedVersionCode: Int?) {
        val pm = app.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archive = pm.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: throw UpdateException("The downloaded file is not a valid APK.")
        if (archive.packageName != app.packageName) {
            throw UpdateException("The update package has the wrong application ID")
        }
        if (expectedVersionCode != null && packageVersionCode(archive) != expectedVersionCode) {
            throw UpdateException("The update package does not match the release manifest")
        }
        val current = pm.getPackageInfo(app.packageName, flags)
        val expected = signerDigests(current)
        val actual = signerDigests(archive)
        if (expected.isEmpty() || actual.isEmpty() || expected != actual) {
            throw UpdateException("The update was signed with a different key than the installed app.")
        }
    }

    private fun packageVersionCode(info: PackageInfo): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode.toInt() else {
            @Suppress("DEPRECATION")
            info.versionCode
        }

    @Suppress("DEPRECATION")
    private fun signerDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            val signing = info.signingInfo ?: return emptySet()
            if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        } else {
            info.signatures
        }
        return signatures?.map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }?.toSet() ?: emptySet()
    }

    fun canInstallPackages(): Boolean = app.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${app.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(intent)
    }

    /** Abandons staged sessions left over from earlier failed or interrupted attempts. */
    fun cleanupStaleSessions() {
        val installer = app.packageManager.packageInstaller
        runCatching {
            installer.mySessions.forEach { session ->
                runCatching { installer.abandonSession(session.sessionId) }
            }
        }
    }

    /**
     * Stages the verified APK in a PackageInstaller session. This avoids content-URI
     * handoffs to the system installer and works reliably on Android 11+.
     */
    suspend fun install(apk: File) = withContext(Dispatchers.IO) {
        val installer = app.packageManager.packageInstaller
        cleanupStaleSessions()
        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL,
        ).apply {
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                setInstallReason(PackageManager.INSTALL_REASON_USER)
            }
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                val copied = apk.inputStream().use { input ->
                    session.openWrite("reelweft-update.apk", 0L, apk.length()).use { output ->
                        val bytes = input.copyTo(output)
                        session.fsync(output)
                        bytes
                    }
                }
                if (copied != apk.length()) {
                    throw UpdateException("Could not stage the complete update package")
                }
                val statusIntent = Intent(app, UpdateInstallReceiver::class.java).apply {
                    action = UpdateInstallReceiver.ACTION_INSTALL_STATUS
                    putExtra(UpdateInstallReceiver.EXTRA_SESSION_ID, sessionId)
                }
                val pendingIntentFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_MUTABLE
                    } else {
                        0
                    }
                val pendingIntent = PendingIntent.getBroadcast(
                    app,
                    sessionId,
                    statusIntent,
                    pendingIntentFlags,
                )
                session.commit(pendingIntent.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            throw e
        }
    }

    private companion object {
        const val DOWNLOAD_ATTEMPTS = 3
    }
}
