package com.etrisad.zenith.data.manager

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.etrisad.zenith.BuildConfig
import com.etrisad.zenith.data.remote.GitHubService
import com.etrisad.zenith.data.remote.model.GitHubRelease
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Dns
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.net.UnknownHostException

class GitHubUpdateManager(private val context: Context) {

    private val moshi by lazy {
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
    }

    private val retrofit by lazy {
        val safeDns = object : Dns {
            override fun lookup(hostname: String): List<java.net.InetAddress> {
                return try {
                    Dns.SYSTEM.lookup(hostname)
                } catch (e: SecurityException) {
                    throw UnknownHostException("Network permission denied for $hostname").apply {
                        initCause(e)
                    }
                }
            }
        }
        Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(OkHttpClient.Builder().dns(safeDns).build())
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }

    private val service by lazy {
        retrofit.create(GitHubService::class.java)
    }

    private val listAdapter by lazy {
        moshi.adapter<List<GitHubRelease>>(
            com.squareup.moshi.Types.newParameterizedType(List::class.java, GitHubRelease::class.java)
        )
    }

    private fun hasInternetPermission(): Boolean {
        return try {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.INTERNET
            ) == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    private fun canUseNetwork(): Boolean {
        return BuildConfig.SHOW_UPDATES && hasInternetPermission()
    }

    suspend fun fetchLatestRelease(): GitHubRelease? {
        if (!canUseNetwork()) return null
        return try {
            val response = service.getLatestRelease()
            if (response.isSuccessful) response.body() else null
        } catch (e: Exception) {
            null
        }
    }

    suspend fun fetchAllReleases(): List<GitHubRelease>? {
        val cacheFile = java.io.File(context.cacheDir, "changelog_cache.json")

        if (canUseNetwork()) {
            try {
                val response = service.getAllReleases()
                if (response.isSuccessful) {
                    val body = response.body()
                    if (!body.isNullOrEmpty()) {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            try {
                                cacheFile.writeText(listAdapter.toJson(body))
                            } catch (_: Exception) {
                            }
                        }
                        return body
                    }
                }
            } catch (_: Exception) {
            }
        }

        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            getCachedReleasesFallback(cacheFile)
        }
    }

    private fun getCachedReleasesFallback(cacheFile: java.io.File): List<GitHubRelease>? {
        return if (cacheFile.exists()) {
            try {
                listAdapter.fromJson(cacheFile.readText())
            } catch (e: Exception) {
                null
            }
        } else {
            null
        }
    }

    suspend fun fetchReleaseForVersion(versionName: String): GitHubRelease? {
        val target = versionName.trim().removePrefix("v").removePrefix("V")
        val releases = fetchAllReleases()
        releases?.firstOrNull { release ->
            compareVersions(release.tagName, target) == 0
        }?.let { return it }
        val latest = fetchLatestRelease()
        return if (latest != null && compareVersions(latest.tagName, target) == 0) latest else null
    }

    suspend fun checkForUpdates(): UpdateResult {
        if (!BuildConfig.SHOW_UPDATES) return UpdateResult.NoUpdate
        if (!hasInternetPermission()) return UpdateResult.Error("Internet permission not granted")
        return try {
            val response = service.getLatestRelease()
            if (response.isSuccessful) {
                val release = response.body()
                if (release != null) {
                    val currentVersion = BuildConfig.VERSION_NAME
                    val latestVersion = release.tagName.removePrefix("v")
                    
                    if (isNewerVersion(latestVersion, currentVersion)) {
                        UpdateResult.NewUpdate(release)
                    } else {
                        UpdateResult.NoUpdate
                    }
                } else {
                    UpdateResult.Error("Empty response body")
                }
            } else {
                UpdateResult.Error("API Error: ${response.code()}")
            }
        } catch (e: Exception) {
            UpdateResult.Error(e.message ?: "Network error")
        }
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        return compareVersions(latest, current) > 0
    }

    companion object {
        /**
         * SemVer-aware comparison supporting optional `v` prefix and pre-release suffixes
         * (e.g., `1.7.0` > `1.7.0-beta1` > `1.6.6`).
         */
        internal fun compareVersions(a: String, b: String): Int {
            val cleanA = a.trim().removePrefix("v").removePrefix("V")
            val cleanB = b.trim().removePrefix("v").removePrefix("V")

            val coreA = cleanA.substringBefore('-').substringBefore('+')
            val coreB = cleanB.substringBefore('-').substringBefore('+')
            val preA = cleanA.substringAfter('-', "").substringBefore('+')
            val preB = cleanB.substringAfter('-', "").substringBefore('+')

            val partsA = coreA.split(".").map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
            val partsB = coreB.split(".").map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }

            val maxLen = maxOf(partsA.size, partsB.size)
            for (i in 0 until maxLen) {
                val pa = partsA.getOrElse(i) { 0 }
                val pb = partsB.getOrElse(i) { 0 }
                if (pa != pb) return pa.compareTo(pb)
            }

            // Equal numeric core: stable release (empty pre-release) > pre-release
            return when {
                preA.isEmpty() && preB.isEmpty() -> 0
                preA.isEmpty() -> 1
                preB.isEmpty() -> -1
                else -> preA.compareTo(preB, ignoreCase = true)
            }
        }
    }

    sealed class UpdateResult {
        data class NewUpdate(val release: GitHubRelease) : UpdateResult()
        data object NoUpdate : UpdateResult()
        data class Error(val message: String) : UpdateResult()
    }
}
