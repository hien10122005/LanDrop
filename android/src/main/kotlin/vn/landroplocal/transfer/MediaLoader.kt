package vn.landroplocal.transfer

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import okhttp3.OkHttpClient

object MediaPreviewHelper {
    private val imageExts = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic")
    private val videoExts = setOf("mp4", "webm", "mov", "mkv", "avi", "3gp", "m4v")
    private val audioExts = setOf("mp3", "wav", "ogg", "m4a", "flac", "aac")

    private const val MAX_THUMB_BYTES = 15L * 1024L * 1024L
    private const val MAX_LIGHTBOX_BYTES = 25L * 1024L * 1024L

    fun extensionOf(name: String): String = name.substringAfterLast('.', "").lowercase()

    fun isImageName(name: String): Boolean = extensionOf(name) in imageExts

    fun isVideoName(name: String): Boolean = extensionOf(name) in videoExts

    fun isAudioName(name: String): Boolean = extensionOf(name) in audioExts

    fun isPreviewableThumbnail(item: TransferItem): Boolean {
        return item.id.isNotEmpty() &&
            item.folderId.isEmpty() &&
            isImageName(item.name) &&
            (item.isLocalHostItem || item.size in 1L..MAX_THUMB_BYTES)
    }

    fun isPreviewableLightbox(item: TransferItem): Boolean {
        return item.id.isNotEmpty() &&
            item.folderId.isEmpty() &&
            isImageName(item.name) &&
            (item.isLocalHostItem || item.size in 1L..MAX_LIGHTBOX_BYTES)
    }

    fun buildImageLoader(context: Context, base: String, key: String, pin: String): ImageLoader {
        val normalizedBase = base.trimEnd('/')
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .apply {
                if (normalizedBase.isNotEmpty() && key.isNotEmpty()) {
                    addInterceptor { chain ->
                        val req = chain.request()
                        val reqUrl = req.url.toString()
                        val nextReq = if (reqUrl.startsWith(normalizedBase)) {
                            req.newBuilder().header("X-Lan", key).build()
                        } else {
                            req
                        }
                        chain.proceed(nextReq)
                    }
                }
                if (normalizedBase.startsWith("https://") && pin.matches(Regex("[0-9a-f]{64}"))) {
                    val trustManager = object : X509TrustManager {
                        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                        override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) {
                            throw CertificateException("Client certs unsupported")
                        }
                        override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {
                            if (chain.isNullOrEmpty() || !matchesPin(chain[0], pin)) {
                                throw CertificateException("PC mismatch")
                            }
                            chain[0].checkValidity()
                        }
                    }
                    val sslCtx = SSLContext.getInstance("TLS").apply {
                        init(null, arrayOf(trustManager), null)
                    }
                    sslSocketFactory(sslCtx.socketFactory, trustManager)
                    hostnameVerifier { host, session ->
                        runCatching {
                            val expectedHost = java.net.URL(normalizedBase).host
                            host == expectedHost && matchesPin(session.peerCertificates.firstOrNull(), pin)
                        }.getOrDefault(false)
                    }
                }
            }
            .build()

        return ImageLoader.Builder(context.applicationContext)
            .okHttpClient(okHttp)
            .respectCacheHeaders(false)
            .crossfade(true)
            .memoryCache {
                MemoryCache.Builder(context.applicationContext)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(context.applicationContext.cacheDir, "media_cache"))
                    .maxSizeBytes(32L * 1024L * 1024L)
                    .build()
            }
            .build()
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearSessionCache(loader: ImageLoader?) {
        if (loader == null) return
        runCatching { loader.memoryCache?.clear() }
        runCatching { loader.diskCache?.clear() }
    }

    private fun matchesPin(cert: java.security.cert.Certificate?, pin: String): Boolean {
        if (cert == null) return false
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
            Link.hex(digest) == pin
        }.getOrDefault(false)
    }
}
