package com.mockloc.util

import android.content.Context
import com.mockloc.R
import android.content.SharedPreferences
import android.content.pm.PackageManager
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.util.concurrent.TimeUnit

class UpdateChecker(private val context: Context) {

    companion object {
        private const val UPDATE_JSON_URL =
            "https://gitee.com/eizmme/MockLocations/raw/master/update.json"

        private const val CHECK_INTERVAL = 60 * 60 * 1000L

        private const val PREF_NAME = "update_checker"
        private const val KEY_LAST_CHECK_TIME = "last_check_time"
        private const val KEY_LAST_CHECK_RESULT = "last_check_result"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()
    private val prefs: SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val downloader = UpdateDownloader(context)

    fun getCurrentVersionInfo(): Pair<Long, String> {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            Pair(packageInfo.longVersionCode, packageInfo.versionName ?: "1.0.0")
        } catch (e: PackageManager.NameNotFoundException) {
            Timber.e(e, "Failed to get package info")
            Pair(1L, "1.0.0")
        }
    }

    suspend fun checkForUpdate(forceCheck: Boolean = false): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        try {
            if (!forceCheck) {
                val lastCheckTime = prefs.getLong(KEY_LAST_CHECK_TIME, 0L)
                val currentTime = System.currentTimeMillis()
                val timeSinceLastCheck = currentTime - lastCheckTime

                if (timeSinceLastCheck < CHECK_INTERVAL) {
                    val remainingMinutes = (CHECK_INTERVAL - timeSinceLastCheck) / 1000 / 60
                    Timber.d("⏭️ Skip update check (last checked ${remainingMinutes} minutes ago)")

                    val cachedResult = prefs.getString(KEY_LAST_CHECK_RESULT, null)
                    if (cachedResult != null) {
                        try {
                            val cachedUpdateInfo = gson.fromJson(cachedResult, UpdateInfo::class.java)
                            val (currentVersionCode, _) = getCurrentVersionInfo()

                            if (currentVersionCode >= cachedUpdateInfo.versionCode) {
                                Timber.d("✅ Version upgraded, clearing cached update info")
                                prefs.edit().remove(KEY_LAST_CHECK_RESULT).apply()
                            } else {
                                return@withContext Result.success(cachedUpdateInfo)
                            }
                        } catch (e: Exception) {
                            Timber.w(e, "Failed to parse cached update info, clearing cache")
                            prefs.edit().remove(KEY_LAST_CHECK_RESULT).apply()
                        }
                    }
                }
            }

            Timber.d("🔄 Checking for updates from: $UPDATE_JSON_URL")

            val request = Request.Builder()
                .url(UPDATE_JSON_URL)
                .get()
                .build()

            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                Timber.w("Update check failed: HTTP ${response.code}")
                return@withContext Result.failure(Exception(context.getString(R.string.update_check_failed, response.code)))
            }

            val json = response.body?.string()
            if (json.isNullOrEmpty()) {
                return@withContext Result.failure(Exception(context.getString(R.string.update_info_empty)))
            }

            Timber.d("Update info received: $json")

            val updateInfo = gson.fromJson(json, UpdateInfo::class.java)

            if (!updateInfo.isValid()) {
                return@withContext Result.failure(Exception(context.getString(R.string.update_info_incomplete)))
            }

            val (currentVersionCode, currentVersionName) = getCurrentVersionInfo()
            Timber.d("Current version: $currentVersionName ($currentVersionCode)")
            Timber.d("Remote version: ${updateInfo.versionName} (${updateInfo.versionCode})")

            val result = if (updateInfo.hasUpdate(currentVersionCode)) {
                Timber.i("✅ New version available: ${updateInfo.versionName} (${updateInfo.versionCode})")
                Result.success(updateInfo)
            } else {
                Timber.d("✓ Already up to date")
                Result.success(null)
            }

            prefs.edit().apply {
                putLong(KEY_LAST_CHECK_TIME, System.currentTimeMillis())
                if (result.isSuccess && result.getOrNull() != null) {
                    putString(KEY_LAST_CHECK_RESULT, gson.toJson(result.getOrNull()))
                } else {
                    remove(KEY_LAST_CHECK_RESULT)
                }
                apply()
            }

            result

        } catch (e: Exception) {
            Timber.e(e, "Failed to check for updates")
            Result.failure(e)
        }
    }

    suspend fun downloadApk(
        updateInfo: UpdateInfo,
        progressCallback: ((Int) -> Unit)? = null
    ): Result<File> = downloader.downloadApk(updateInfo, progressCallback)

    fun cancelDownload() {
        downloader.cancelDownload()
    }
}
