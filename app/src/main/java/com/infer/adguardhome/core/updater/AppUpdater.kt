package com.infer.adguardhome.core.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.infer.adguardhome.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("body") val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("prerelease") val prerelease: Boolean = false,
    @SerialName("draft") val draft: Boolean = false,
    @SerialName("assets") val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
data class GitHubAssetDto(
    @SerialName("name") val name: String = "",
    @SerialName("size") val size: Long = 0L,
    @SerialName("browser_download_url") val downloadUrl: String = "",
    @SerialName("content_type") val contentType: String = "",
    @SerialName("digest") val digest: String? = null,
    @SerialName("state") val state: String = "uploaded",
)

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val changelog: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val publishedAt: String,
    val prerelease: Boolean = false,
    val apkSha256: String? = null,
)

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val progress: Float, val downloadedBytes: Long, val totalBytes: Long) : UpdateDownloadState
    data class ReadyToInstall(val apkFile: File, val tagName: String) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

object VersionComparator {
    private val syntax = Regex("""^[vV]?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?(?:\+[0-9A-Za-z.-]+)?$""")
    private data class Version(val core: List<Int>, val pre: List<String>)

    fun normalize(raw: String): String = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-").substringBefore("+")

    private fun parse(raw: String): Version? {
        val match = syntax.matchEntire(raw.trim()) ?: return null
        val parts = (1..3).map { match.groupValues[it].toIntOrNull() ?: return null }
        val suffix = match.groupValues[4]
        // Accept both standard beta.2/rc.1 and common beta2/b.2 tags, with numeric order.
        val pre = if (suffix.isBlank()) emptyList() else suffix.split('.').flatMap { part ->
            Regex("[0-9]+|[^0-9]+").findAll(part).map { it.value }.toList()
        }
        return Version(parts, pre)
    }

    internal fun compare(remoteVersion: String, currentVersion: String): Int? {
        val remote = parse(remoteVersion) ?: return null
        val current = parse(currentVersion) ?: return null
        for (i in 0..2) {
            val result = remote.core[i].compareTo(current.core[i])
            if (result != 0) return result
        }
        if (remote.pre.isEmpty() || current.pre.isEmpty()) return when {
            remote.pre.isEmpty() && current.pre.isEmpty() -> 0
            remote.pre.isEmpty() -> 1
            else -> -1
        }
        for (i in 0 until minOf(remote.pre.size, current.pre.size)) {
            val a = remote.pre[i]; val b = current.pre[i]
            val aNum = a.toLongOrNull(); val bNum = b.toLongOrNull()
            val cmp = when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1
                bNum != null -> 1
                else -> a.compareTo(b, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return remote.pre.size.compareTo(current.pre.size)
    }

    fun isNewer(remoteVersion: String, currentVersion: String): Boolean = (compare(remoteVersion, currentVersion) ?: 0) > 0
    internal fun hasPrerelease(raw: String): Boolean = parse(raw)?.pre?.isNotEmpty() == true
}

/** Pick only real installable releases in the selected channel, ordered by version rather than GitHub publication date. */
internal fun selectAppUpdate(releases: List<GitHubReleaseDto>, currentVersion: String, includeBeta: Boolean, repo: String): AppUpdateInfo? {
    fun trustedAsset(asset: GitHubAssetDto): Boolean = asset.state == "uploaded" && asset.name.endsWith(".apk", ignoreCase = true) &&
        runCatching { URI(asset.downloadUrl).let { uri -> uri.scheme == "https" && uri.host.equals("github.com", true) &&
            uri.path.startsWith("/$repo/releases/download/", ignoreCase = true) } }.getOrDefault(false)
    return releases.asSequence().filter { !it.draft && (includeBeta || !(it.prerelease || VersionComparator.hasPrerelease(it.tagName))) }
        .filter { VersionComparator.isNewer(it.tagName, currentVersion) }
        .mapNotNull { release ->
            val apks = release.assets.filter(::trustedAsset)
            val apk = apks.firstOrNull { it.name.equals("AdGuardHome-OneUI-${release.tagName}.apk", ignoreCase = true) }
                ?: apks.singleOrNull() ?: return@mapNotNull null
            AppUpdateInfo(
                versionName = release.tagName.removePrefix("v").removePrefix("V"),
                tagName = release.tagName, title = release.name.ifBlank { "Версия ${release.tagName}" },
                changelog = release.body.trim(), releaseUrl = release.htmlUrl.ifBlank { "https://github.com/$repo/releases" },
                apkDownloadUrl = apk.downloadUrl, apkSizeBytes = apk.size, publishedAt = release.publishedAt,
                prerelease = release.prerelease || VersionComparator.hasPrerelease(release.tagName),
                apkSha256 = apk.digest?.takeIf { it.startsWith("sha256:", true) }?.substringAfter(":")
                    ?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) }?.lowercase(),
            )
        }.maxWithOrNull { a, b ->
            val version = VersionComparator.compare(a.tagName, b.tagName) ?: 0
            if (version != 0) version else if (a.prerelease != b.prerelease) b.prerelease.compareTo(a.prerelease)
            else a.publishedAt.compareTo(b.publishedAt)
        }
}

@Singleton
class AppUpdater @Inject constructor(
    private val json: Json,
) {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(false)
            .build()
    }

    private data class CachedCheck(val update: AppUpdateInfo?, val checkedAt: Long)
    private val cachedChecks = ConcurrentHashMap<Boolean, CachedCheck>()

    fun repoWebUrl(): String = "https://github.com/${BuildConfig.GITHUB_REPO}"

    suspend fun checkForUpdate(force: Boolean = false, includeBeta: Boolean = false): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cachedChecks[includeBeta]?.let { cached ->
            if (!force && now - cached.checkedAt in 0 until 10 * 60 * 1000L) return@withContext Result.success(cached.update)
        }
        runCatching {
            val suffix = if (includeBeta) "releases?per_page=30" else "releases/latest"
            val request = Request.Builder().url("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/$suffix")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "AdGuardHomeOneUI/${BuildConfig.VERSION_NAME}").build()
            httpClient.newCall(request).execute().use { response ->
                if (response.code == 404 && !includeBeta) {
                    cachedChecks[includeBeta] = CachedCheck(null, now)
                    return@runCatching null
                }
                if (!response.isSuccessful) throw IllegalStateException("GitHub API HTTP ${response.code}")
                val bodyStr = response.body?.string().orEmpty()
                val releases = if (includeBeta) json.decodeFromString<List<GitHubReleaseDto>>(bodyStr)
                    else listOf(json.decodeFromString<GitHubReleaseDto>(bodyStr))
                val selected = selectAppUpdate(releases, BuildConfig.VERSION_NAME, includeBeta, BuildConfig.GITHUB_REPO)
                cachedChecks[includeBeta] = CachedCheck(selected, now)
                selected
            }
        }
    }

    suspend fun downloadApk(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (progress: Float, downloaded: Long, total: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val url = update.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("В релизе не найден APK-файл"))

        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Keep each download isolated: two view models cannot erase each other's file.
            val targetFile = File.createTempFile("AdGuardHome-update-", ".apk", dir)
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "AdGuardHomeOneUI/${BuildConfig.VERSION_NAME}")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Ошибка загрузки APK (HTTP ${response.code})")
                    }
                    val body = response.body ?: throw IllegalStateException("Пустой ответ при загрузке APK")
                    val totalBytes = body.contentLength().takeIf { it > 0 } ?: update.apkSizeBytes

                    body.byteStream().use { input ->
                        targetFile.outputStream().use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            var lastReport = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReport > 80L || downloaded == totalBytes) {
                                    lastReport = now
                                    val prog = if (totalBytes > 0) (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                                    onProgress(prog, downloaded, totalBytes)
                                }
                            }
                            output.flush()
                        }
                    }
                }
                verifyDownloadedApk(context, update, targetFile)
                onProgress(1f, targetFile.length(), targetFile.length())
                targetFile
            } catch (error: Throwable) {
                targetFile.delete()
                throw error
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyDownloadedApk(context: Context, update: AppUpdateInfo, file: File) {
        require(update.apkSizeBytes <= 0 || file.length() == update.apkSizeBytes) { "Размер APK не совпадает с релизом" }
        update.apkSha256?.let { expected ->
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(32 * 1024)
                while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            require(actual.equals(expected, true)) { "Контрольная сумма APK не совпадает" }
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, flags) ?: error("APK не распознан")
        require(archive.packageName == context.packageName) { "APK предназначен для другого приложения" }
        require(PackageInfoCompat.getLongVersionCode(archive) > BuildConfig.VERSION_CODE.toLong()) { "APK не новее установленной версии" }
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) archive.signingInfo?.apkContentsSigners else archive.signatures
        val actual = signatures?.singleOrNull()?.let { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) } }
        require(actual == "43a990d6e05a100e1010ac6041e6011787afc2d5af02e2cfd3555d249af275ff") { "Подпись APK не совпадает с постоянным сертификатом" }
    }

    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
