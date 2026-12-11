package com.darkbrotherz.rcrobocontrolpro.core.permissions

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Centralized runtime permission helpers for Bluetooth and USB OTG serial devices.
 */
object PermissionHelper {

    const val ACTION_USB_PERMISSION = "com.darkbrotherz.rcrobocontrolpro.USB_PERMISSION"

    /**
     * Returns only the runtime permissions actually required by the app on the current API level.
     * On Android 12+ (API 31+), only BLUETOOTH_CONNECT is needed (paired devices & RFCOMM);
     * Location permissions are not requested on API 31+ since no BLE/Classic scan is performed.
     */
    fun requiredBluetoothPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            emptyArray()
        }
    }

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Creates an explicit-package PendingIntent for USB permission requests.
     * Explicit package prevents IllegalArgumentException with FLAG_MUTABLE on Android 14+ (API 34+).
     */
    fun createUsbPermissionIntent(context: Context): PendingIntent {
        val intent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(context.packageName)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(context, 0, intent, flags)
    }

    /**
     * Registers a non-exported BroadcastReceiver for USB OTG permission responses (API 33+ safe).
     */
    fun registerUsbPermissionReceiver(
        context: Context,
        onPermissionResult: (granted: Boolean, device: UsbDevice?) -> Unit
    ): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != ACTION_USB_PERMISSION) return
                val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                }
                onPermissionResult(granted, device)
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(ACTION_USB_PERMISSION),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        return receiver
    }
}
