package com.media.manager621

import android.app.*
import android.content.Intent
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import androidx.core.content.ContextCompat

private val jobs = ConcurrentHashMap<Int, () -> Unit>()
private val sequence = AtomicInteger()
private val progress = ThreadLocal<() -> Unit>()
internal fun checkpoint() {
    if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException("Cancelled")
    progress.get()?.invoke()
}
internal fun MainActivity.fileJob(work: () -> Unit) {
    val id = sequence.incrementAndGet()
    jobs[id] = work
    try {
        ContextCompat.startForegroundService(this,Intent(this,FileJobs::class.java).putExtra("job",id))
    } catch (e: Exception) { jobs.remove(id); error("Cannot start transfer: ${e.message}") }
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
            val cancel = PendingIntent.getService(this,job,Intent(this,FileJobs::class.java)
                .setAction("cancel").putExtra("job",job),PendingIntent.FLAG_IMMUTABLE)
            startForeground(621,Notification.Builder(this,"files").setContentTitle("Media Manager · File operation")
                .setSmallIcon(android.R.drawable.stat_sys_download).setOngoing(true)
                .setContentText("$steps blocks processed").setProgress(0,0,true)
                .addAction(Notification.Action.Builder(null,"Cancel",cancel).build()).build())
        }
        if (count++ == 0) { running=id; notifyJob(running,0) }
        worker.execute {
            var steps = 0L
            progress.set {
                if (id in cancelled) throw java.io.InterruptedIOException("Cancelled")
                if (++steps % 64L == 0L) notifyJob(id,steps)
            }
            try {
                notifyJob(id,0)
                checkpoint()
                work()
            } finally {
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
