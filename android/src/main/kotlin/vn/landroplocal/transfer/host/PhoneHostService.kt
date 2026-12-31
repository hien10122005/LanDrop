package vn.landroplocal.transfer.host

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.net.wifi.WifiManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.charset.StandardCharsets
import java.util.EnumMap
import java.util.concurrent.CopyOnWriteArrayList
import vn.landroplocal.transfer.Main

object QrGenerator {
    fun generate(content: String, sizePx: Int = 512): Bitmap? {
        return try {
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
                put(EncodeHintType.MARGIN, 1)
                put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
            }
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            val dark = Color.rgb(19, 35, 29)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) dark else Color.WHITE
                }
            }
            Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
        } catch (_: Exception) {
            null
        }
    }
}

class PhoneHostService : Service() {
    companion object {
        const val ACTION_START = "vn.landroplocal.transfer.HOST_START"
        const val ACTION_STOP = "vn.landroplocal.transfer.HOST_STOP"
        private const val CHANNEL_ID = "landrop_phone_host"
        private const val NOTIF_ID = 3501

        @Volatile
        var activeCore: PhoneHostCore? = null
            private set

        @Volatile
        var lastError: String? = null
            private set

        private val listeners = CopyOnWriteArrayList<() -> Unit>()

        fun addListener(fn: () -> Unit) { listeners.addIfAbsent(fn) }
        fun removeListener(fn: () -> Unit) { listeners.remove(fn) }
        fun notifyListeners() { listeners.forEach { runCatching { it() } } }

        fun startHosting(ctx: Context, deviceName: String) {
            val i = Intent(ctx, PhoneHostService::class.java).apply {
                action = ACTION_START
                putExtra("deviceName", deviceName)
            }
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        }

        fun stopHosting(ctx: Context) {
            ctx.startService(Intent(ctx, PhoneHostService::class.java).apply { action = ACTION_STOP })
        }
    }

    inner class LocalBinder : Binder() {
        fun service(): PhoneHostService = this@PhoneHostService
    }

    private val binder = LocalBinder()
    private var beaconThread: Thread? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    private var beaconRunning = false

    @Volatile
    private var lastEndpointSig = ""

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            return START_NOT_STICKY
        }
        val prefs = getSharedPreferences("lan", 0)
        val deviceName = intent?.getStringExtra("deviceName")?.takeIf { it.isNotBlank() }
            ?: prefs.getString("name", Build.MODEL).orEmpty().ifBlank { Build.MODEL }
        ensureChannel()
        val notif = buildNotification("Đang mở trạm máy chủ · Chờ thiết bị kết nối")
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }
        lastError = null
        if (activeCore == null) {
            val appVer = runCatching {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0).versionName ?: "3.7"
            }.getOrDefault("3.7")
            val sink = AndroidStorageSink(
                context = applicationContext,
                treeUriProvider = { prefs.getString("receiveTree", "").orEmpty() },
                sharedTreeProvider = { prefs.getString("sharedTree", "").orEmpty() },
                sharedModeProvider = { prefs.getString("sharedMode", "off").orEmpty() },
                versionProvider = { appVer },
                stateChanged = {
                    updateNotificationText()
                    notifyListeners()
                }
            )
            val core = PhoneHostCore(File(cacheDir, "phone_host_parts"), sink, deviceName)
            try {
                core.start()
                activeCore = core
                acquirePowerAndWifiLocks()
                registerNetworkWatcher()
                startUdpBeacon()
            } catch (e: Exception) {
                lastError = "Không mở được cổng 8875 (${e.message ?: "đang bận"}). Nếu PC LanDrop hoặc app khác đang dùng cổng này trên cùng máy, hãy tắt trước."
                stopEverything()
                return START_NOT_STICKY
            }
        } else {
            activeCore?.setHostName(deviceName)
        }
        updateNotificationText()
        notifyListeners()
        return START_NOT_STICKY
    }

    @Suppress("DEPRECATION")
    private fun acquirePowerAndWifiLocks() {
        runCatching {
            val pm = getSystemService(PowerManager::class.java)
            if (pm != null && wakeLock == null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LanDrop:PhoneHost").apply {
                    setReferenceCounted(false)
                    acquire(6 * 60 * 60 * 1000L)
                }
            }
        }
        runCatching {
            val wm = applicationContext.getSystemService(WifiManager::class.java)
            if (wm != null && wifiLock == null) {
                val mode = if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF
                wifiLock = wm.createWifiLock(mode, "LanDrop:HostWifi").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
        wifiLock = null
        val cb = networkCallback ?: return
        runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) }
        networkCallback = null
    }

    private fun registerNetworkWatcher() {
        if (networkCallback != null) return
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = notifyListeners()
            override fun onLost(network: Network) = notifyListeners()
        }
        runCatching {
            cm.registerDefaultNetworkCallback(cb)
            networkCallback = cb
        }
    }

    private fun startUdpBeacon() {
        beaconRunning = true
        beaconThread = Thread({
            val msg = "LanDrop-3".toByteArray(StandardCharsets.UTF_8)
            var sock: DatagramSocket? = null
            try {
                sock = DatagramSocket().apply { broadcast = true }
                while (beaconRunning && !Thread.currentThread().isInterrupted) {
                    val eps = LanNetUtils.listEndpoints()
                    val sig = eps.joinToString(",") { it.ip }
                    if (sig != lastEndpointSig) {
                        lastEndpointSig = sig
                        notifyListeners()
                    }
                    for (bcast in LanNetUtils.broadcastTargets()) {
                        try {
                            val packet = DatagramPacket(msg, msg.size, InetAddress.getByName(bcast), 38875)
                            sock.send(packet)
                        } catch (_: Exception) {}
                    }
                    Thread.sleep(3000L)
                }
            } catch (_: Exception) {
            } finally {
                try { sock?.close() } catch (_: Exception) {}
            }
        }, "LanDrop-Beacon").apply {
            isDaemon = true
            start()
        }
    }

    private fun stopEverything() {
        beaconRunning = false
        beaconThread?.interrupt()
        beaconThread = null
        releaseLocks()
        activeCore?.stop()
        activeCore = null
        runCatching { File(cacheDir, "host_staged").deleteRecursively() }
        notifyListeners()
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
        else @Suppress("DEPRECATION") stopForeground(true)
        stopSelf()
    }

    override fun onDestroy() {
        beaconRunning = false
        beaconThread?.interrupt()
        releaseLocks()
        activeCore?.stop()
        activeCore = null
        runCatching { File(cacheDir, "host_staged").deleteRecursively() }
        notifyListeners()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val ch = NotificationChannel(CHANNEL_ID, "Máy chủ LanDrop", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Giữ kết nối trạm chia sẻ tệp giữa các điện thoại và trình duyệt"
            setShowBadge(false)
        }
        nm.createNotificationChannel(ch)
    }

    private fun updateNotificationText() {
        val core = activeCore ?: return
        val peers = core.connectedPeers().size
        val active = core.activeTransfers().firstOrNull()
        val text = when {
            active != null -> "Đang nhận: ${active.name}"
            peers > 0 -> "PIN ${core.pin} · $peers thiết bị đang nối"
            else -> "PIN ${core.pin} · Sẵn sàng kết nối"
        }
        getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, Main::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, PhoneHostService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(vn.landroplocal.transfer.R.drawable.ic_wifi)
            .setContentTitle("Máy chủ LanDrop đang bật")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openApp)
            .addAction(Notification.Action.Builder(null, "Tắt máy chủ", stopIntent).build())
            .build()
    }
}
