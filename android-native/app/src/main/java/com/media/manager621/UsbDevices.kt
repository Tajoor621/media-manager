package com.media.manager621

import android.hardware.usb.UsbManager
import android.hardware.usb.UsbConstants
import android.app.PendingIntent
import android.content.Intent

internal fun MainActivity.usbDevices(){
    val manager=getSystemService(UsbManager::class.java) ?: return
    note("For raw USB device details, approve the Android prompt, then refresh. Access ends on disconnect. Browse mounted files through the folder picker.")
    manager.deviceList.values.filter { device ->
        (0 until device.interfaceCount).any { device.getInterface(it).interfaceClass==UsbConstants.USB_CLASS_MASS_STORAGE }
    }.forEach { device ->
        if(manager.hasPermission(device)) {
            button("Read USB descriptor · ${device.productName}") {
                readForScreen({
                    requireNotNull(manager.openDevice(device)).let { connection ->
                        try { connection.rawDescriptors.take(18).joinToString(" ") { "%02x".format(it) } }
                        finally { connection.close() }
                    }
                }) { error("USB device descriptor\n$it") }
            }
        } else button("Request USB access · ${device.vendorId} / ${device.productId}") {
            manager.requestPermission(device,PendingIntent.getBroadcast(this,device.deviceId,
                Intent("$packageName.USB_PERMISSION").setPackage(packageName),PendingIntent.FLAG_IMMUTABLE))
        }
    }
    button("Refresh devices") { showVolumes() }
}
