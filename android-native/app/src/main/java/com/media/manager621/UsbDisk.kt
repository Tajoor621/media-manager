package com.media.manager621

import java.nio.ByteBuffer
import java.nio.ByteOrder.LITTLE_ENDIAN

internal fun interface Sectors { fun read(lba:Long):ByteArray }
internal class BulkDisk(private val send:(ByteArray)->Unit,private val receive:(Int)->ByteArray):Sectors {
    private var sequence=0
    private fun input(command:ByteArray,size:Int):ByteArray {
        val tag=++sequence
        val cbw=ByteBuffer.allocate(31).order(LITTLE_ENDIAN)
        cbw.putInt(0x43425355).putInt(tag).putInt(size).put(0x80.toByte()).put(0).put(command.size.toByte()).put(command)
        send(cbw.array())
        val data=receive(size)
        require(data.size==size)
        val status=ByteBuffer.wrap(receive(13)).order(LITTLE_ENDIAN)
        require(status.remaining()==13 && status.int==0x53425355 && status.int==tag &&
            status.int==0 && status.get().toInt()==0){"USB read failed"}
        return data
    }
    private val last by lazy {
        val info=ByteBuffer.wrap(input(ByteArray(10).apply{this[0]=0x25},8))
        val lastSector=info.int.toLong() and 0xffffffffL
        require(info.int==512 && lastSector<0xffffffffL){"Requires a 512-byte sector drive below 2 TiB"}
        lastSector
    }
    override fun read(lba:Long):ByteArray {
        checkpoint()
        require(lba in 0..last)
        return input(ByteBuffer.allocate(10).put(0x28).put(0).putInt(lba.toInt()).put(0).putShort(1).put(0).array(),512)
    }
}
private fun ByteArray.u(i:Int)=this[i].toInt() and 255
private fun ByteArray.word(i:Int)=u(i)+256*u(i+1)
private fun ByteArray.dword(i:Int)=word(i)+65536L*word(i+2)
private fun ByteArray.qword(i:Int)=ByteBuffer.wrap(this,i,8).order(LITTLE_ENDIAN).long
private fun ByteArray.ascii(i:Int,n:Int)=String(this,i,n,Charsets.US_ASCII)
internal fun partitions(disk:Sectors):List<Long>{
    val boot=disk.read(0)
    require(boot.word(510)==0xaa55){"Unknown partition table"}
    if(boot.ascii(3,8)=="EXFAT   " || boot.ascii(82,5)=="FAT32")return listOf(0L)
    val entries=(446..494 step 16).filter{boot.u(it+4)!=0 && boot.dword(it+12)>0}
    if(entries.none{boot.u(it+4)==238})return entries.map{boot.dword(it+8)}.filter{it>0}
    val header=disk.read(1)
    require(header.ascii(0,8)=="EFI PART")
    val start=header.qword(72)
    val count=header.dword(80)
    val stride=header.dword(84)
    require(start in 2..0xffffffffL && count in 1..4096L && stride in listOf(128L,256L,512L))
    val result=mutableListOf<Long>()
    for(i in 0 until count){
        val row=disk.read(start+i*stride/512)
        val offset=(i*stride%512).toInt()
        if((offset until offset+16).any{row.u(it)!=0}){
            val first=row.qword(offset+32)
            require(first in 2..row.qword(offset+40))
            result.add(first)
        }
    }
    return result.distinct()
}
internal data class UsbEntry(val name:String,val folder:Boolean,val first:Long,val size:Long,val linear:Boolean=false)
internal class FatReader(private val disk:Sectors,private val start:Long){
    private val boot=disk.read(start)
    private val ex=boot.ascii(3,8)=="EXFAT   "
    init{
        require(boot.word(510)==0xaa55 && if(ex)boot.u(108)==9 && boot.u(109)<=16
            else boot.ascii(82,5)=="FAT32" && boot.word(11)==512 && boot.u(13) in 1..128){"Select FAT32 or exFAT"}
    }
    private val spc=if(ex)1 shl boot.u(109) else boot.u(13)
    private val fat=start+if(ex)boot.dword(80) else boot.word(14).toLong()
    private val data=if(ex)start+boot.dword(88) else fat+boot.u(16)*boot.dword(36)
    private val clusters=if(ex)boot.dword(92) else (start+boot.dword(32)-data)/spc
    val root=UsbEntry("/",true,boot.dword(if(ex)96 else 44),0)
    private fun blocks(entry:UsbEntry)=sequence {
        var c=entry.first
        val seen=HashSet<Long>()
        while(c<if(ex)0xfffffff8L else 0xffffff8L){
            require(c in 2..clusters+1 && seen.size<1000000 && seen.add(c)){"Invalid cluster chain"}
            for(i in 0 until spc)yield(disk.read(data+(c-2)*spc+i))
            c=if(entry.linear)c+1 else disk.read(fat+c/128).dword((c%128).toInt()*4) and (if(ex)0xffffffffL else 0xfffffffL)
        }
    }
    fun copy(entry:UsbEntry,out:java.io.OutputStream){
        require(!entry.folder && entry.size>=0)
        var left=entry.size
        if(left==0L)return
        for(block in blocks(entry)){
            val n=minOf(left,512L).toInt()
            out.write(block,0,n)
            left-=n
            if(left==0L)return
        }
        error("Incomplete cluster chain")
    }
    fun list(dir:UsbEntry):List<UsbEntry>{
        val rows=mutableListOf<UsbEntry>()
        var pending:UsbEntry?=null
        var needed=0
        var longName=""
        var bytes=0L
        for(block in blocks(dir)){
            if(dir.size>0 && bytes>=dir.size)break
            bytes+=512
            require(bytes<=16777216){"Directory too large"}
            for(i in 0 until 512 step 32){
                val type=block.u(i)
                if(type==0)return rows
                if(ex){
                    when(type){
                        0x85->{pending=UsbEntry("",block.word(i+4) and 16!=0,0,0);longName="";needed=0}
                        0xc0->{
                            needed=block.u(i+3)
                            val length=block.qword(i+24)
                            require(length>=0 && block.qword(i+8)==length){"Unsupported sparse entry"}
                            pending=pending?.copy(first=block.dword(i+20),size=length,linear=block.u(i+1) and 2!=0)
                        }
                        0xc1->if(needed>0 && pending!=null){
                            longName+=String(block,i+2,30,Charsets.UTF_16LE)
                            if(longName.length>=needed){
                                val name=longName.take(needed)
                                if(remoteLeaf(name))rows.add(pending.copy(name=name))
                                pending=null
                            }
                        }
                    }
                }else{
                    val attr=block.u(i+11)
                    if(type==229 || attr!=15 && attr and 8!=0){longName="";continue}
                    if(attr==15){
                        require(longName.length<=260)
                        longName=listOf(1,3,5,7,9,14,16,18,20,22,24,28,30).map{block.word(i+it)}.filter{it in 1..65534}.map{it.toChar()}.joinToString("")+longName
                        continue
                    }
                    val name=longName.ifEmpty{listOf(block.ascii(i,8).trim(),block.ascii(i+8,3).trim()).filter{it.isNotEmpty()}.joinToString(".")}
                    longName=""
                    if(remoteLeaf(name))rows.add(UsbEntry(name,attr and 16!=0,block.word(i+20)*65536L+block.word(i+26),block.dword(i+28)))
                }
            }
        }
        return rows
    }
}
