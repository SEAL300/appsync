package com.appsync.app.net

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.appsync.app.model.ConnectionMode
import java.net.Inet4Address
import java.net.NetworkInterface

object NetUtils {

    /** [isLocalLink] is true for Wi-Fi, hotspot, Wi-Fi Direct and Ethernet (not mobile data). */
    data class LocalNet(val ip: String, val interfaceName: String, val isLocalLink: Boolean, val prefixLength: Int)

    private val LOCAL_PREFIXES = listOf("wlan", "swlan", "ap", "softap", "p2p", "eth")

    fun findLocalNet(): LocalNet? {
        val candidates = ArrayList<LocalNet>()
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList() }.getOrNull().orEmpty()
        for (nif in interfaces) {
            val usable = runCatching { nif.isUp && !nif.isLoopback }.getOrDefault(false)
            if (!usable) continue
            val name = nif.name.lowercase()
            val local = LOCAL_PREFIXES.any { name.startsWith(it) }
            for (entry in nif.interfaceAddresses) {
                val addr = entry.address
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                    val ip = addr.hostAddress ?: continue
                    val prefix = entry.networkPrefixLength.toInt().let { if (it in 0..32) it else 32 }
                    candidates += LocalNet(ip, name, local, prefix)
                }
            }
        }
        return candidates
            .filter { it.isLocalLink }
            .minByOrNull { c -> LOCAL_PREFIXES.indexOfFirst { c.interfaceName.startsWith(it) } }
            ?: candidates.firstOrNull()
    }

    /** Compares IPv4 addresses using the actual interface prefix, not an assumed /24. */
    fun isSameSubnet(a: String, b: String, prefixLength: Int): Boolean =
        Ipv4Subnet.isSameSubnet(a, b, prefixLength)

    /** Opens the Android screen where the user can turn on the hotspot / Wi-Fi Direct. */
    fun openConnectionSettings(context: Context, mode: ConnectionMode): Boolean {
        val intents = when (mode) {
            ConnectionMode.HOTSPOT -> listOf(
                Intent("android.settings.TETHER_SETTINGS"),
                Intent(Settings.ACTION_WIRELESS_SETTINGS)
            )
            ConnectionMode.WIFI_DIRECT -> listOf(
                Intent("android.settings.WIFI_DIRECT_SETTINGS"),
                Intent(Settings.ACTION_WIFI_SETTINGS)
            )
        }
        for (intent in intents) {
            val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    fun generateQr(text: String, size: Int): Bitmap {
        val matrix = QRCodeWriter().encode(
            text, BarcodeFormat.QR_CODE, size, size,
            mapOf(EncodeHintType.MARGIN to 4)
        )
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }
}
