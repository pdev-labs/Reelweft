package com.pdevlabs.moviebox.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.pdevlabs.moviebox.BuildConfig
import kotlinx.coroutines.Dispatchers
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

    private fun apiConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "MovieBox-GUI/${BuildConfig.VERSION_NAME}")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }

    suspend fun checkForUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        val releasesUrl = "https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases?per_page=20"
        val connection = apiConnection(releasesUrl)
        try {
            val code = connection.responseCode
            if (code == 404) return@withContext null
            if (code !in 200..299) throw UpdateException("GitHub returned HTTP $code")
            val releases = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            var best: UpdateInfo? = null
            for (i in 0 until releases.length()) {
                val release = releases.optJSONObject(i) ?: continue
                if (release.optBoolean("draft", false)) continue
                val tag = release.optString("tag_name")
                if (!matchesChannel(release, tag)) continue
                val assets = release.optJSONArray("assets") ?: continue
                val manifestAsset = findAsset(assets, MANIFEST_NAME) ?: continue
                val manifest = fetchObject(manifestAsset.optString("browser_download_url"))
                val info = parseManifest(manifest) ?: continue
                if (info.versionCode <= BuildConfig.VERSION_CODE) continue
                if (best == null || info.versionCode > best!!.versionCode) best = info
            }
            best
        } finally {
            connection.disconnect()
        }
    }

    private fun matchesChannel(release: JSONObject, tag: String): Boolean = when (BuildConfig.UPDATE_CHANNEL) {
        "dev" -> release.optBoolean("prerelease", false) && tag.startsWith("dev-")
        else -> !release.optBoolean("prerelease", false) && !tag.startsWith("dev-")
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
                throw UpdateException("Update manifest returned HTTP ${connection.responseCode}")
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

    suspend fun download(info: UpdateInfo, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(app.cacheDir, "updates").apply { mkdirs() }
            val partial = File(dir, "moviebox-update.apk.part")
            val target = File(dir, "moviebox-update.apk")
            partial.delete()
            target.delete()

            val connection = apiConnection(info.apkUrl)
            try {
                if (connection.responseCode !in 200..299) {
                    throw UpdateException("APK download returned HTTP ${connection.responseCode}")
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
                    throw UpdateException("Downloaded size does not match the update manifest")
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
                connection.disconnect()
                throw e
            }
            connection.disconnect()
            verifySigner(target)
            target
        }

    private fun verifySigner(apk: File) {
        val pm = app.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archive = pm.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: throw UpdateException("The downloaded file is not a valid Android package")
        if (archive.packageName != app.packageName) {
            apk.delete()
            throw UpdateException("The update package has the wrong application ID")
        }
        val current = pm.getPackageInfo(app.packageName, flags)
        val expected = signerDigests(current)
        val actual = signerDigests(archive)
        if (expected.isEmpty() || actual.isEmpty() || expected != actual) {
            apk.delete()
            throw UpdateException("The update is not signed by the installed app's key")
        }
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

    fun downloadedApk(): File? =
        File(app.cacheDir, "updates/moviebox-update.apk").takeIf { it.isFile }

    fun canInstallPackages(): Boolean = app.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${app.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(intent)
    }

    fun launchInstaller(apk: File) {
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        app.startActivity(intent)
    }

    companion object {
        const val MANIFEST_NAME = "update-dev.json"
    }
}
