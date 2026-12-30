package com.media.manager621
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder.LITTLE_ENDIAN
import com.media.manager621.core.files.AtomicFiles

class UsbDiskTest{
    @Test fun transport(){
        var tag=0
        val commands=mutableListOf<Int>()
        val disk=BulkDisk({ packet->
            val b=ByteBuffer.wrap(packet).order(LITTLE_ENDIAN)
            assertEquals(31,packet.size)
            assertEquals(0x43425355,b.int)
            tag=b.int
            commands.add(packet[15].toInt())
        },{ n->when(n){
            8->ByteBuffer.allocate(n).putInt(20).putInt(512).array()
            13->ByteBuffer.allocate(n).order(LITTLE_ENDIAN).putInt(0x53425355).putInt(tag).array()
            else->ByteArray(n)
        }})
        assertEquals(512,disk.read(2).size)
        assertEquals(listOf(37,40),commands)
        assertTrue(runCatching{BulkDisk({},{ByteArray(it)}).read(0)}.isFailure)
    }
    @Test fun tables(){
        val image=List(4){ByteBuffer.allocate(512).order(LITTLE_ENDIAN)}
        val disk=Sectors{image[it.toInt()].array()}
        image[0].putShort(510,0xaa55.toShort()).put(450,12).putInt(454,7).putInt(458,50)
        assertEquals(listOf(7L),partitions(disk))
        image[0].put(450,238.toByte())
        image[1].put("EFI PART".toByteArray()).putLong(72,2).putInt(80,1).putInt(84,128)
        image[2].put(0,1).putLong(32,3).putLong(40,12)
        assertEquals(listOf(3L),partitions(disk))
    }
    @Test fun emptyVolumesAndDetach(){
        val boot=ByteBuffer.allocate(512).order(LITTLE_ENDIAN)
        boot.putShort(510,0xaa55.toShort()).putShort(11,512).put(13,1).putShort(14,1).put(16,1).putInt(32,100).putInt(36,1).putInt(44,2)
        "FAT32".toByteArray().copyInto(boot.array(),82)
        val disk=Sectors{if(it==0L)boot.array() else if(it==3L)throw java.io.IOException("detached") else ByteArray(512)}
        val fat=FatReader(disk,0)
        assertTrue(fat.list(fat.root).isEmpty())
        val tmp=java.nio.file.Files.createTempDirectory("usb").toFile()
        try{
            assertTrue(runCatching{AtomicFiles.save(tmp.resolve("result")){fat.copy(UsbEntry("file",false,2,1024,true),it)}}.isFailure)
            assertTrue(tmp.list()!!.isEmpty())
        }finally{tmp.deleteRecursively()}
        "EXFAT   ".toByteArray().copyInto(boot.array(),3)
        boot.put(108,9).putInt(88,2).putInt(92,20).putInt(96,2)
        val ex=FatReader(disk,0)
        assertTrue(ex.list(ex.root).isEmpty())
    }
    @Test fun massStorageFilter(){
        val xml=javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(java.io.File("src/main/res/xml/device_filter.xml"))
        assertEquals("8",xml.getElementsByTagName("usb-device").item(0).attributes.getNamedItem("class").nodeValue)
    }
}
