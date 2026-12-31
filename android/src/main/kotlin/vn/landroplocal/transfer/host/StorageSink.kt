package vn.landroplocal.transfer.host

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.Inet4Address
import java.net.InterfaceAddress
import java.net.NetworkInterface
import vn.landroplocal.transfer.LanValidation

data class NetworkEndpoint(
    val ip: String,
    val label: String,
    val broadcast: String
)

object LanNetUtils {
    private val cellularPrefixes = listOf("rmnet", "ccmni", "pdp", "wwan", "clat", "v4-", "tun")
    private val secondaryWlanRegex = Regex("^wlan[1-9].*")

    fun listEndpoints(): List<NetworkEndpoint> {
        val raw = ArrayList<Pair<Int, NetworkEndpoint>>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (ni in ifaces) {
                if (!ni.isUp || ni.isLoopback || ni.isPointToPoint) continue
                val ifName = (ni.name ?: "").lowercase()
                if (cellularPrefixes.any { ifName.startsWith(it) }) continue
                for (ia: InterfaceAddress in ni.interfaceAddresses) {
                    val addr = ia.address
                    if (addr !is Inet4Address || addr.isLoopbackAddress || addr.isLinkLocalAddress) continue
                    val ip = addr.hostAddress ?: continue
                    if (!LanValidation.validPrivateHost(ip)) continue
                    val bcast = ia.broadcast?.hostAddress ?: guessSubnetBroadcast(ip)
                    val isHotspot = ifName.contains("ap") ||
                        ifName.contains("softap") ||
                        ifName.contains("swlan") ||
                        ifName.contains("p2p") ||
                        secondaryWlanRegex.matches(ifName) ||
                        ip.startsWith("192.168.43.") ||
                        ip.startsWith("192.168.49.") ||
                        ip.startsWith("192.168.137.")
                    val isWifi = ifName.contains("wlan")
                    val priority = when {
                        isHotspot -> 0
                        isWifi -> 1
                        else -> 2
                    }
                    val label = when {
                        isHotspot -> "Hotspot ($ip)"
                        isWifi -> "Wi-Fi ($ip)"
                        else -> "Mạng nội bộ ($ip)"
                    }
                    raw.add(priority to NetworkEndpoint(ip, label, bcast))
                }
            }
        } catch (_: Exception) {}
        val out = LinkedHashMap<String, NetworkEndpoint>()
        for ((_, ep) in raw.sortedBy { it.first }) out.putIfAbsent(ep.ip, ep)
        return out.values.toList()
    }

    fun broadcastTargets(): List<String> {
        val set = LinkedHashSet<String>()
        for (ep in listEndpoints()) set.add(ep.broadcast)
        set.add("255.255.255.255")
        return set.toList()
    }

    private fun guessSubnetBroadcast(ip: String): String {
        val lastDot = ip.lastIndexOf('.')
        return if (lastDot > 0) ip.substring(0, lastDot) + ".255" else "255.255.255.255"
    }
}

class AndroidStorageSink(
    private val context: Context,
    private val treeUriProvider: () -> String,
    private val sharedTreeProvider: () -> String = { "" },
    private val sharedModeProvider: () -> String = { "off" },
    private val versionProvider: () -> String = { "3.7" },
    private val stateChanged: () -> Unit = {}
) : PhoneHostCore.HostSink {

    private val cachedWebHtml: ByteArray? by lazy { readAssetBytes("web_host.html") }
    private val cachedHashJs: ByteArray? by lazy { readAssetBytes("hash.js") }

    companion object {
        fun detectMimeType(fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            if (ext.isEmpty()) return "application/octet-stream"
            return when (ext) {
                "apk" -> "application/vnd.android.package-archive"
                "json", "log", "md", "csv" -> "text/plain"
                "webp" -> "image/webp"
                "mov" -> "video/quicktime"
                else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
            }
        }

        fun buildViewIntent(context: Context, ref: String, displayName: String): Intent? {
            val uri = when {
                ref.startsWith("content://") -> Uri.parse(ref)
                else -> {
                    val file = File(ref)
                    if (!file.exists()) return null
                    runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    }.getOrNull() ?: return null
                }
            }
            val mime = detectMimeType(displayName)
            return Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private fun readAssetBytes(name: String): ByteArray? {
        return try {
            context.assets.open(name).use { it.readBytes() }
        } catch (_: Exception) {
            null
        }
    }

    override fun freeBytes(): Long = context.cacheDir.usableSpace

    override fun localAddresses(): List<String> = LanNetUtils.listEndpoints().map { it.ip }

    override fun apkFile(): File? {
        val path = context.applicationInfo?.sourceDir ?: return null
        val f = File(path)
        return if (f.isFile && f.canRead()) f else null
    }

    override fun webHtmlBytes(): ByteArray? = cachedWebHtml

    override fun hashJsBytes(): ByteArray? = cachedHashJs

    override fun serverVersion(): String = versionProvider()

    override fun sharedDefaultMode(): String = sharedModeProvider()

    override fun onStateChanged() = stateChanged()

    override fun openStored(file: PhoneHostCore.StoredFile): InputStream {
        return if (file.ref.startsWith("content://")) {
            context.contentResolver.openInputStream(Uri.parse(file.ref))
                ?: throw IOException("Không mở được file đã lưu")
        } else {
            FileInputStream(File(file.ref))
        }
    }

    override fun persistFile(
        safeFolder: String,
        cleanName: String,
        stagedPart: File
    ): PhoneHostCore.StoredFile {
        val treeStr = treeUriProvider()
        if (treeStr.isNotEmpty()) {
            persistIntoSafTree(Uri.parse(treeStr), safeFolder, cleanName, stagedPart)?.let { return it }
        }
        return if (Build.VERSION.SDK_INT >= 29) {
            persistIntoMediaStore(safeFolder, cleanName, stagedPart)
        } else {
            persistIntoAppDownloads(safeFolder, cleanName, stagedPart)
        }
    }

    override fun persistBackupFile(
        deviceFolder: String,
        cleanName: String,
        stagedPart: File
    ): PhoneHostCore.StoredFile = persistFile("SaoLuu/$deviceFolder", cleanName, stagedPart)

    override fun persistSharedFile(
        relDir: String,
        cleanName: String,
        stagedPart: File
    ): PhoneHostCore.StoredFile {
        val sharedUri = sharedTreeProvider()
        if (sharedUri.isNotEmpty()) {
            persistIntoSafTree(Uri.parse(sharedUri), relDir, cleanName, stagedPart)?.let { return it }
        }
        val base = fallbackSharedDir()
        val targetDir = if (relDir.isBlank()) base else File(base, relDir.trim('/'))
        targetDir.mkdirs()
        return writeUniqueFile(targetDir, cleanName, stagedPart)
    }

    override fun listShared(relDir: String): List<PhoneHostCore.SharedNode> {
        val sharedUri = sharedTreeProvider()
        if (sharedUri.isNotEmpty()) {
            val root = DocumentFile.fromTreeUri(context, Uri.parse(sharedUri))
                ?: throw IOException("Thư mục chia sẻ không còn quyền truy cập")
            val dir = traverseSafDir(root, relDir) ?: throw IOException("Không tìm thấy thư mục")
            return dir.listFiles()
                .filter { f -> !f.name.isNullOrBlank() && !f.name!!.startsWith(".") }
                .sortedWith(compareBy<DocumentFile>({ !it.isDirectory }, { it.name!!.lowercase() }))
                .map { f ->
                    val name = f.name!!
                    val rel = if (relDir.isEmpty()) name else "$relDir/$name"
                    PhoneHostCore.SharedNode(name, rel, f.isDirectory, if (f.isDirectory) 0L else f.length())
                }
        }
        val base = fallbackSharedDir()
        val dir = if (relDir.isEmpty()) base else File(base, relDir)
        if (!dir.isDirectory) throw IOException("Không tìm thấy thư mục")
        val children = dir.listFiles()?.toList().orEmpty()
        return children
            .filter { !it.name.startsWith(".") }
            .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
            .map { f ->
                val rel = if (relDir.isEmpty()) f.name else "$relDir/${f.name}"
                PhoneHostCore.SharedNode(f.name, rel, f.isDirectory, if (f.isDirectory) 0L else f.length())
            }
    }

    override fun openSharedFile(relPath: String): PhoneHostCore.StoredFile {
        val cleanRel = relPath.trim('/')
        val sharedUri = sharedTreeProvider()
        if (sharedUri.isNotEmpty()) {
            val root = DocumentFile.fromTreeUri(context, Uri.parse(sharedUri))
                ?: throw IOException("Không truy cập được thư mục chia sẻ")
            val parts = cleanRel.split('/').filter { it.isNotEmpty() }
            var cur: DocumentFile = root
            for (seg in parts) {
                cur = cur.findFile(seg) ?: throw IOException("Không tìm thấy file")
            }
            if (!cur.isFile) throw IOException("Không phải file")
            val name = cur.name ?: parts.lastOrNull() ?: "file"
            return PhoneHostCore.StoredFile(cur.uri.toString(), name, cur.length())
        }
        val base = fallbackSharedDir()
        val f = File(base, cleanRel)
        if (!f.canonicalPath.startsWith(base.canonicalPath) || !f.isFile) {
            throw IOException("Không tìm thấy file")
        }
        return PhoneHostCore.StoredFile(f.absolutePath, f.name, f.length())
    }

    override fun collectSharedTree(relDir: String): List<PhoneHostCore.SharedZipLeaf> {
        val leaves = ArrayList<PhoneHostCore.SharedZipLeaf>()
        val prefix = relDir.trim('/').substringAfterLast('/', "").ifEmpty { "ChiaSe" }
        val sharedUri = sharedTreeProvider()
        if (sharedUri.isNotEmpty()) {
            val root = DocumentFile.fromTreeUri(context, Uri.parse(sharedUri)) ?: return emptyList()
            val start = traverseSafDir(root, relDir) ?: return emptyList()
            fun walkSaf(dir: DocumentFile, arcPrefix: String) {
                for (f in dir.listFiles()) {
                    val name = f.name ?: continue
                    if (name.startsWith(".")) continue
                    if (f.isDirectory) walkSaf(f, "$arcPrefix/$name")
                    else leaves.add(
                        PhoneHostCore.SharedZipLeaf(
                            "$arcPrefix/$name",
                            PhoneHostCore.StoredFile(f.uri.toString(), name, f.length())
                        )
                    )
                }
            }
            walkSaf(start, prefix)
            return leaves
        }
        val base = fallbackSharedDir()
        val start = if (relDir.isBlank()) base else File(base, relDir)
        if (!start.isDirectory) return emptyList()
        fun walkFile(dir: File, arcPrefix: String) {
            for (f in dir.listFiles().orEmpty()) {
                if (f.name.startsWith(".")) continue
                if (f.isDirectory) walkFile(f, "$arcPrefix/${f.name}")
                else leaves.add(
                    PhoneHostCore.SharedZipLeaf(
                        "$arcPrefix/${f.name}",
                        PhoneHostCore.StoredFile(f.absolutePath, f.name, f.length())
                    )
                )
            }
        }
        walkFile(start, prefix)
        return leaves
    }

    private fun traverseSafDir(root: DocumentFile, relDir: String): DocumentFile? {
        var cur: DocumentFile = root
        for (seg in relDir.split('/').filter { it.isNotBlank() }) {
            cur = cur.findFile(seg)?.takeIf { it.isDirectory } ?: return null
        }
        return cur
    }

    private fun fallbackSharedDir(): File {
        val base = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            "LanDrop/ChiaSe"
        )
        base.mkdirs()
        return base
    }

    private fun persistIntoSafTree(
        treeUri: Uri,
        safeFolder: String,
        cleanName: String,
        stagedPart: File
    ): PhoneHostCore.StoredFile? {
        return try {
            var dir = DocumentFile.fromTreeUri(context, treeUri) ?: return null
            for (segment in safeFolder.split('/').filter { it.isNotBlank() }) {
                dir = dir.findFile(segment) ?: dir.createDirectory(segment) ?: return null
            }
            val finalName = dedupeSafName(dir, cleanName)
            val mime = detectMimeType(finalName)
            val doc = dir.createFile(mime, finalName) ?: return null
            context.contentResolver.openOutputStream(doc.uri, "w")?.use { out ->
                FileInputStream(stagedPart).use { it.copyTo(out, 65536) }
            } ?: return null
            PhoneHostCore.StoredFile(doc.uri.toString(), doc.name ?: finalName, stagedPart.length())
        } catch (_: Exception) {
            null
        }
    }

    private fun dedupeSafName(dir: DocumentFile, name: String): String {
        val existing = dir.listFiles().mapNotNull { it.name }.toHashSet()
        if (name !in existing) return name
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while ("$stem ($i)$ext" in existing) i++
        return "$stem ($i)$ext"
    }

    private fun persistIntoMediaStore(
        safeFolder: String,
        cleanName: String,
        stagedPart: File
    ): PhoneHostCore.StoredFile {
        val resolver = context.contentResolver
        val rel = buildString {
            append(Environment.DIRECTORY_DOWNLOADS).append("/LanDrop")
            val trimmed = safeFolder.trim('/')
            if (trimmed.isNotEmpty()) append('/').append(trimmed)
        }
        val mime = detectMimeType(cleanName)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, rel)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return persistIntoAppDownloads(safeFolder, cleanName, stagedPart)
        try {
            resolver.openOutputStream(uri, "w")?.use { out ->
                FileInputStream(stagedPart).use { it.copyTo(out, 65536) }
            } ?: throw IOException("Không ghi được MediaStore")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            val savedName = runCatching {
                resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: cleanName
            return PhoneHostCore.StoredFile(uri.toString(), savedName, stagedPart.length())
        } catch (_: Exception) {
            try { resolver.delete(uri, null, null) } catch (_: Exception) {}
            return persistIntoAppDownloads(safeFolder, cleanName, stagedPart)
        }
    }

    private fun persistIntoAppDownloads(
        safeFolder: String,
        cleanName: String,
        stagedPart: File
    ): PhoneHostCore.StoredFile {
        val base = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            "LanDrop"
        )
        val dir = if (safeFolder.isBlank()) base else File(base, safeFolder)
        dir.mkdirs()
        return writeUniqueFile(dir, cleanName, stagedPart)
    }

    private fun writeUniqueFile(dir: File, cleanName: String, stagedPart: File): PhoneHostCore.StoredFile {
        val dot = cleanName.lastIndexOf('.')
        val stem = if (dot > 0) cleanName.substring(0, dot) else cleanName
        val ext = if (dot > 0) cleanName.substring(dot) else ""
        var dest = File(dir, cleanName)
        var i = 1
        while (dest.exists()) {
            dest = File(dir, "$stem ($i)$ext")
            i++
        }
        FileInputStream(stagedPart).use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output, 65536) }
        }
        return PhoneHostCore.StoredFile(dest.absolutePath, dest.name, dest.length())
    }
}
