package com.etrisad.zenith.util.coil

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.map.Mapper
import coil.request.Options
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class FaviconData(val domain: String)

internal val sharedFaviconHttpClient: OkHttpClient by lazy {
    val safeDns = object : okhttp3.Dns {
        override fun lookup(hostname: String): List<java.net.InetAddress> {
            return try {
                okhttp3.Dns.SYSTEM.lookup(hostname)
            } catch (e: SecurityException) {
                throw java.net.UnknownHostException("Network permission denied for $hostname").apply {
                    initCause(e)
                }
            }
        }
    }
    OkHttpClient.Builder()
        .dns(safeDns)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
}

internal object FaviconLoader {
    private val client = sharedFaviconHttpClient
    private const val MAX_RESPONSE_BYTES = 512 * 1024 // 512 KB cap to prevent OOM
    private const val MAX_DECODE_DIM_PX = 128

    fun load(context: Context, domain: String): Drawable? {
        // Respect offline flavor (store) where INTERNET permission is stripped
        if (!com.etrisad.zenith.BuildConfig.SHOW_UPDATES) return null
        val normalizedDomain = domain.trim().removePrefix("http://").removePrefix("https://")
            .substringBefore('/').substringBefore('?').substringBefore('#')
        if (normalizedDomain.isBlank() || !normalizedDomain.contains('.')) return null

        val candidates = listOf(
            "https://$normalizedDomain/favicon.ico",
            "https://$normalizedDomain/apple-touch-icon.png"
        )

        for (url in candidates) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android) Zenith")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val body = response.body ?: return@use
                    val contentLength = body.contentLength()
                    if (contentLength > MAX_RESPONSE_BYTES) return@use
                    val bytes = readBoundedBytes(body.byteStream(), MAX_RESPONSE_BYTES) ?: return@use
                    if (bytes.isEmpty()) return@use
                    val bitmap = decodeSampledBitmap(bytes, MAX_DECODE_DIM_PX) ?: return@use
                    return BitmapDrawable(context.resources, bitmap)
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun readBoundedBytes(stream: java.io.InputStream, maxBytes: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDim: Int): android.graphics.Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) {
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
        var sampleSize = 1
        while (width / sampleSize > maxDim * 2 || height / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }
}

class FaviconFetcher(
    private val data: FaviconData,
    private val context: Context
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val drawable = FaviconLoader.load(context, data.domain) ?: return null
        return DrawableResult(
            drawable = drawable,
            isSampled = false,
            dataSource = DataSource.NETWORK
        )
    }

    class Factory(private val context: Context) : Fetcher.Factory<FaviconData> {
        override fun create(data: FaviconData, options: Options, imageLoader: ImageLoader): Fetcher {
            return FaviconFetcher(data, context)
        }
    }
}

class FaviconMapper : Mapper<String, FaviconData> {
    override fun map(data: String, options: Options): FaviconData? {
        if (!data.startsWith("favicon://")) return null
        val domain = data.substringAfter("favicon://")
        return if (domain.isNotEmpty()) FaviconData(domain) else null
    }
}
