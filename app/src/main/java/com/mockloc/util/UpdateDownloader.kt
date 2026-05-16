package com.mockloc.util

import android.content.Context
import com.mockloc.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class UpdateDownloader(private val context: Context) {

    companion object {
        private const val DOWNLOAD_TIMEOUT = 300L
        private const val APK_DIR_NAME = "updates"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(DOWNLOAD_TIMEOUT, TimeUnit.SECONDS)
        .writeTimeout(DOWNLOAD_TIMEOUT, TimeUnit.SECONDS)
        .build()

    suspend fun downloadApk(
        updateInfo: UpdateInfo,
        progressCallback: ((Int) -> Unit)? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (!updateInfo.downloadUrl.startsWith("https://")) {
                Timber.w("Unsafe download URL (not HTTPS): ${updateInfo.downloadUrl}")
                return@withContext Result.failure(SecurityException("Download URL must use HTTPS: ${updateInfo.downloadUrl}"))
            }

            Timber.d("Downloading APK from: ${updateInfo.downloadUrl}")

            val downloadDir = File(context.getExternalFilesDir(null), APK_DIR_NAME)
            if (!downloadDir.exists()) {
                downloadDir.mkdirs()
            }

            val apkFile = File(downloadDir, "MockLocations_v${updateInfo.versionName}.apk")

            if (apkFile.exists()) {
                apkFile.delete()
            }

            val request = Request.Builder()
                .url(updateInfo.downloadUrl)
                .get()
                .build()

            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception(context.getString(R.string.update_download_failed, response.code)))
            }

            val body = response.body ?: return@withContext Result.failure(Exception(context.getString(R.string.update_response_empty)))
            val totalBytes = body.contentLength()
            var downloadedBytes = 0L

            FileOutputStream(apkFile).use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead

                        if (totalBytes > 0 && progressCallback != null) {
                            val progress = ((downloadedBytes * 100) / totalBytes).toInt()
                            progressCallback(progress)
                        }
                    }
                }
            }

            val actualSize = apkFile.length()
            Timber.i("APK downloaded successfully: ${apkFile.absolutePath}")
            Timber.d("Expected size: ${updateInfo.fileSize}, Actual size: $actualSize")

            if (updateInfo.sha256.isNotEmpty()) {
                val actualSha256 = calculateSHA256(apkFile)
                if (actualSha256.equals(updateInfo.sha256, ignoreCase = true)) {
                    Timber.i("SHA-256 verification passed: $actualSha256")
                } else {
                    Timber.e("SHA-256 mismatch! Expected: ${updateInfo.sha256}, Actual: $actualSha256")
                    apkFile.delete()
                    return@withContext Result.failure(SecurityException("APK integrity check failed (SHA-256)"))
                }
            } else if (updateInfo.md5.isNotEmpty()) {
                val actualMd5 = calculateMD5(apkFile)
                if (actualMd5.equals(updateInfo.md5, ignoreCase = true)) {
                    Timber.i("MD5 verification passed (legacy): $actualMd5")
                    Timber.w("MD5 is deprecated, server should provide SHA-256 hash")
                } else {
                    Timber.e("MD5 mismatch! Expected: ${updateInfo.md5}, Actual: $actualMd5")
                    apkFile.delete()
                    return@withContext Result.failure(SecurityException("APK integrity check failed (MD5)"))
                }
            } else {
                Timber.w("No SHA-256 or MD5 hash provided, skipping integrity check")
            }

            Result.success(apkFile)

        } catch (e: Exception) {
            Timber.e(e, "Failed to download APK")
            Result.failure(e)
        }
    }

    fun cancelDownload() {
        client.dispatcher.cancelAll()
        Timber.d("Download cancelled")
    }

    internal fun calculateMD5(file: File): String {
        val digest = java.security.MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var bytesRead: Int
            while (input.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.uppercase()
    }

    internal fun calculateSHA256(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var bytesRead: Int
            while (input.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.uppercase()
    }
}
