package com.media.manager621

import android.app.*
import android.content.Intent
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import androidx.core.content.ContextCompat

private val jobs = ConcurrentHashMap<Int, () -> Unit>()
private val status=ConcurrentHashMap<Int,String>()
private val sequence = AtomicInteger()
private val progress = ThreadLocal<() -> Unit>()
internal fun checkpoint() {
    if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException("Cancelled")
    progress.get()?.invoke()
}
internal fun MainActivity.fileJob(work: () -> Unit) {
    val id = sequence.incrementAndGet()
    jobs[id] = work
    status[id]="Queued"
    try {
        ContextCompat.startForegroundService(this,Intent(this,FileJobs::class.java).putExtra("job",id))
    } catch (e: Exception) { jobs.remove(id);status.remove(id); error("Cannot start transfer: ${e.message}") }
}

class FileJobs : Service() {
    private val worker = Executors.newSingleThreadExecutor()
    private val cancelled = ConcurrentHashMap.newKeySet<Int>()
    private var running = 0
    private var latest = 0
    private var count = 0
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latest = startId
        val id = intent?.getIntExtra("job",0) ?: 0
        if (intent?.action == "cancel") {
            if (count == 0) stopSelf(startId) else cancelled.add(id)
            return START_NOT_STICKY
        }
        val work = jobs.remove(id) ?: return START_NOT_STICKY
        val manager = getSystemService(NotificationManager::class.java)!!
        manager.createNotificationChannel(NotificationChannel("files","File operations",NotificationManager.IMPORTANCE_LOW))
        fun notifyJob(job: Int, steps: Long) {
            status[job]="$steps blocks"
            val cancel = PendingIntent.getService(this,job,Intent(this,FileJobs::class.java)
                .setAction("cancel").putExtra("job",job),PendingIntent.FLAG_IMMUTABLE)
            startForeground(621,Notification.Builder(this,"files").setContentTitle("Media Manager · File operation")
                .setSmallIcon(android.R.drawable.stat_sys_download).setOngoing(true)
                .setContentText("$steps blocks processed").setProgress(0,0,true)
                .addAction(Notification.Action.Builder(null,"Cancel",cancel).build()).build())
        }
        if (count++ == 0) { running=id; notifyJob(running,0) }
        worker.execute {
            val monitor = JobProgress({ id in cancelled }) { notifyJob(id,it) }
            progress.set(monitor::advance)
            try {
                notifyJob(id,0)
                checkpoint()
                work()
            } catch (_: java.io.InterruptedIOException) {
                mainExecutorCompat { android.widget.Toast.makeText(this,"Cancelled",android.widget.Toast.LENGTH_SHORT).show() }
            } catch (failure: Exception) {
                mainExecutorCompat { android.widget.Toast.makeText(this,failure.message ?: "Operation failed",android.widget.Toast.LENGTH_LONG).show() }
            } finally {
                status.remove(id)
                cancelled.remove(id)
                progress.remove()
                mainExecutorCompat { if (--count == 0) stopSelf(latest) }
            }
        }
        return START_NOT_STICKY
    }
    private fun mainExecutorCompat(block: () -> Unit) { android.os.Handler(mainLooper).post { block() } }
    override fun onDestroy() { worker.shutdownNow(); super.onDestroy() }
}

internal fun <T> MainActivity.readForScreen(read: () -> T, deliver: (T) -> Unit) {
    val generation = listingGeneration
    listingExecutor.execute {
        val result = runCatching(read)
        runOnUiThread {
            if (!isDestroyed && !isFinishing && unlocked && listingGeneration == generation)
                result.fold(deliver) { error(it.message ?: "Storage unavailable") }
        }
    }
}

internal fun MainActivity.changeFile(change: () -> Unit, refresh: () -> Unit) {
    val generation = listingGeneration
    fileJob {
        val result = runCatching(change)
        runOnUiThread {
            if (!isDestroyed && !isFinishing && unlocked && listingGeneration == generation)
                result.fold({ refresh() }) { error(it.message ?: "File operation failed") }
        }
    }
}

internal fun MainActivity.queueView(){
    val generation=listingGeneration
    val label=android.widget.Button(this)
    content.addView(label)
    label.setOnClickListener{
        val ids=status.keys.toList().sorted()
        if(ids.isNotEmpty())AlertDialog.Builder(this).setTitle("Cancel a job")
            .setItems(ids.map{"#$it · ${status[it]}"}.toTypedArray()){_,i->
                if(status.containsKey(ids[i]))startService(Intent(this,FileJobs::class.java).setAction("cancel").putExtra("job",ids[i]))
            }.show()
    }
    label.post(object:Runnable{
        override fun run(){
            if(isDestroyed || listingGeneration!=generation || !label.isAttachedToWindow)return
            label.text=if(status.isEmpty())"No pending jobs" else "Jobs · "+status.entries.sortedBy{it.key}.joinToString{"#${it.key} ${it.value}"}
            label.postDelayed(this,500)
        }
    })
}
