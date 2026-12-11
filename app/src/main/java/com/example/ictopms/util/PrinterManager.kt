package com.example.ictopms.util

import android.content.Context

object PrinterManager {
    private const val PREFS_NAME = "printer_prefs"
    private const val KEY_TYPE = "printer_type" // BT or WIFI
    private const val KEY_ADDRESS = "printer_address" // MAC or IP

    fun saveBluetoothPrinter(context: Context, address: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_TYPE, "BT")
            .putString(KEY_ADDRESS, address)
            .apply()
    }

    fun saveWifiPrinter(context: Context, ip: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_TYPE, "WIFI")
            .putString(KEY_ADDRESS, ip)
            .apply()
    }

    fun getSavedConnection(context: Context): PrinterConnection? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val type = prefs.getString(KEY_TYPE, null)
        val address = prefs.getString(KEY_ADDRESS, null) ?: return null

        return when (type) {
            "BT" -> PrinterConnection.Bluetooth(address)
            "WIFI" -> PrinterConnection.Wifi(address)
            else -> null
        }
    }
}
