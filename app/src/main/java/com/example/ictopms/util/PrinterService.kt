package com.example.ictopms.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.ictopms.data.model.Asset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed class PrinterConnection {
    data class Bluetooth(val address: String) : PrinterConnection()
    data class Wifi(val ip: String, val port: Int = 9100) : PrinterConnection()
}

data class PrintResult(
    val success: Boolean,
    val error: String? = null
)

object PrinterService {
    private const val TAG = "PrinterService"
    private val SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private val ESC_INIT = byteArrayOf(0x1B, 0x40)
    private val ESC_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
    private val ESC_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
    private val ESC_FONT_BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
    private val ESC_FONT_BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)
    private val GS_PARTIAL_CUT = byteArrayOf(0x1D, 0x56, 0x42, 0x00)

    fun isValidIpv4(ip: String): Boolean {
        val parts = ip.trim().split(".")
        if (parts.size != 4) return false
        return parts.all { part ->
            part.isNotEmpty() && part.length <= 3 && part.all { it.isDigit() } &&
                (part.toIntOrNull()?.let { it in 0..255 } == true)
        }
    }

    fun buildQrCommands(payload: String, moduleSize: Int = 6): ByteArray {
        val dataBytes = payload.toByteArray(Charsets.UTF_8)
        val storeLen = dataBytes.size + 3
        val pL = (storeLen and 0xFF).toByte()
        val pH = ((storeLen shr 8) and 0xFF).toByte()
        val safeModule = moduleSize.coerceIn(3, 10).toByte()

        val out = ByteArrayOutputStream()
        // Model 2
        out.write(byteArrayOf(0x1D, 0x28, 0x6B, 0x04, 0x00, 0x31, 0x41, 0x32, 0x00))
        // Module size
        out.write(byteArrayOf(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x43, safeModule))
        // Error correction level M (49)
        out.write(byteArrayOf(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x45, 0x31))
        // Store symbol data
        out.write(byteArrayOf(0x1D, 0x28, 0x6B, pL, pH, 0x31, 0x50, 0x30))
        out.write(dataBytes)
        // Print symbol
        out.write(byteArrayOf(0x1D, 0x28, 0x6B, 0x03, 0x00, 0x31, 0x51, 0x30))
        return out.toByteArray()
    }

    fun buildAssetTagBytes(asset: Asset): ByteArray {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val qrPayload = """{"v":2,"id":"${asset.pmsCode}","office":"${asset.office}"}"""
        val out = ByteArrayOutputStream()

        out.write(ESC_INIT)
        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_FONT_BOLD_ON)
        out.write("WPU - ICTO\n".toByteArray())
        out.write("PROPERTY TAG\n\n".toByteArray())
        out.write(ESC_FONT_BOLD_OFF)

        out.write(buildQrCommands(qrPayload))
        out.write("\n".toByteArray())

        out.write(ESC_FONT_BOLD_ON)
        out.write("${asset.pmsCode}\n".toByteArray())
        out.write(ESC_FONT_BOLD_OFF)

        val article = asset.article.ifBlank { asset.equipmentType }
        if (article.isNotBlank()) out.write("$article\n".toByteArray())
        if (asset.office.isNotBlank()) out.write("${asset.office}\n".toByteArray())
        if (asset.model.isNotBlank()) out.write("${asset.model}\n".toByteArray())

        out.write(ESC_ALIGN_LEFT)
        out.write("------------------------------\n".toByteArray())
        val lastPm = if (asset.lastPmDate > 0) dateFormat.format(Date(asset.lastPmDate)) else "N/A"
        val nextPm = if (asset.nextPmDue > 0) dateFormat.format(Date(asset.nextPmDue)) else "Pending"
        out.write("Last PM: $lastPm\n".toByteArray())
        out.write("Next PM: $nextPm\n".toByteArray())
        out.write("\n\n\n".toByteArray())
        out.write(GS_PARTIAL_CUT)
        return out.toByteArray()
    }

    suspend fun printAssetTag(
        context: Context,
        connection: PrinterConnection,
        asset: Asset
    ): PrintResult = sendRawBytes(context, connection, buildAssetTagBytes(asset))

    suspend fun printTestPage(
        context: Context,
        connection: PrinterConnection
    ): PrintResult {
        val out = ByteArrayOutputStream()
        out.write(ESC_INIT)
        out.write(ESC_ALIGN_CENTER)
        out.write(ESC_FONT_BOLD_ON)
        out.write("WPU - ICTO\n".toByteArray())
        out.write("PRINTER CONNECTION OK\n".toByteArray())
        out.write(ESC_FONT_BOLD_OFF)
        out.write("ICTO-PMS Thermal Print Test\n\n\n\n".toByteArray())
        out.write(GS_PARTIAL_CUT)
        return sendRawBytes(context, connection, out.toByteArray())
    }

    @SuppressLint("MissingPermission")
    private suspend fun sendRawBytes(
        context: Context,
        connection: PrinterConnection,
        payload: ByteArray
    ): PrintResult = withContext(Dispatchers.IO) {
        var outputStream: OutputStream? = null
        var socket: Any? = null

        try {
            when (connection) {
                is PrinterConnection.Bluetooth -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        return@withContext PrintResult(false, "Bluetooth permission is required")
                    }

                    val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                    val adapter = btManager?.adapter
                        ?: return@withContext PrintResult(false, "Bluetooth not supported on this device")
                    if (!adapter.isEnabled) {
                        return@withContext PrintResult(false, "Bluetooth is turned off")
                    }

                    val device = adapter.getRemoteDevice(connection.address)
                    val btSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                    btSocket.connect()
                    socket = btSocket
                    outputStream = btSocket.outputStream
                }

                is PrinterConnection.Wifi -> {
                    if (!isValidIpv4(connection.ip)) {
                        return@withContext PrintResult(false, "Invalid printer IPv4 address")
                    }
                    val wifiSocket = Socket()
                    wifiSocket.connect(InetSocketAddress(connection.ip.trim(), connection.port), 5000)
                    socket = wifiSocket
                    outputStream = wifiSocket.outputStream
                }
            }

            outputStream?.let { os ->
                os.write(payload)
                os.flush()
                return@withContext PrintResult(true)
            }
            PrintResult(false, "Printer output stream unavailable")
        } catch (e: SecurityException) {
            Log.e(TAG, "Missing Bluetooth permission", e)
            PrintResult(false, "Bluetooth permission denied")
        } catch (e: Exception) {
            Log.e(TAG, "Printing failed", e)
            PrintResult(false, e.message ?: "Printing failed")
        } finally {
            try {
                outputStream?.close()
                if (socket is BluetoothSocket) socket.close()
                if (socket is Socket) socket.close()
            } catch (_: Exception) {
            }
        }
    }
}
