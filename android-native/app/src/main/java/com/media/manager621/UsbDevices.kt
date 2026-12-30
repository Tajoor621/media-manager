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
            button("Read unmounted FAT32 or exFAT · ${device.deviceId}"){
                readForScreen({withDisk(manager,device,::partitions)}){ starts->
                    if(starts.isEmpty())error("No supported partitions found")
                    else android.app.AlertDialog.Builder(this).setTitle("Read-only partitions").setItems(starts.map{"Sector $it"}.toTypedArray()){_,i->rawFolders(manager,device,starts[i],emptyList())}.show()
                }
            }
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

private fun <T> withDisk(manager:UsbManager,device:android.hardware.usb.UsbDevice,block:(Sectors)->T):T {
    require(manager.hasPermission(device)){"Reconnect and approve USB access"}
    val iface=(0 until device.interfaceCount).map(device::getInterface).firstOrNull {
        it.interfaceClass==8 && it.interfaceSubclass==6 && it.interfaceProtocol==80
    } ?: throw IllegalArgumentException("Requires USB mass storage with bulk-only transport")
    val pipes=(0 until iface.endpointCount).map(iface::getEndpoint).filter{it.type==UsbConstants.USB_ENDPOINT_XFER_BULK}
    val input=pipes.first{it.direction==UsbConstants.USB_DIR_IN}
    val output=pipes.first{it.direction==UsbConstants.USB_DIR_OUT}
    val connection=requireNotNull(manager.openDevice(device)){"USB device disconnected"}
    try{
        check(connection.claimInterface(iface,false)){"Device busy. Use its mounted volume."}
        val disk=BulkDisk({ packet ->
            check(connection.bulkTransfer(output,packet,packet.size,5000)==packet.size){"USB disconnected"}
        },{ size ->
            ByteArray(size).also {check(connection.bulkTransfer(input,it,size,5000)==size){"USB read interrupted"}}
        })
        return block(disk)
    }finally{connection.close()}
}

private fun MainActivity.rawFolders(manager:UsbManager,device:android.hardware.usb.UsbDevice,start:Long,parents:List<UsbEntry>){
    layout("USB · "+parents.joinToString("/"){it.name})
    storageRefresh={showVolumes()}
    button("Back"){if(parents.isEmpty())showVolumes() else rawFolders(manager,device,start,parents.dropLast(1))}
    readForScreen({withDisk(manager,device){disk->
        val reader=FatReader(disk,start)
        reader.list(parents.lastOrNull() ?: reader.root)
    }}){ entries->
        lazyFiles(content,entries){entry->
            text=if(entry.folder)"▸ "+entry.name else "Share copy · "+entry.name+" · "+formatSize(entry.size)
            setOnClickListener {
                if(entry.folder)rawFolders(manager,device,start,parents+entry)
                else {
                    val dir=cacheDir.resolve("usb-"+java.util.UUID.randomUUID())
                    val file=dir.resolve(entry.name)
                    changeFile({
                        check(entry.size<=cacheDir.usableSpace/2){"Insufficient space for a staged share"}
                        check(dir.mkdir())
                        try{
                            withDisk(manager,device){disk->
                                com.media.manager621.core.files.AtomicFiles.save(file){out->
                                    FatReader(disk,start).copy(entry,out)
                                    checkpoint()
                                }
                            }
                            check(file.length()==entry.size)
                        }catch(e:Exception){dir.deleteRecursively();throw e}
                    }){sendFiles(listOf(file),cleanup=dir)}
                }
            }
        }
    }
}
