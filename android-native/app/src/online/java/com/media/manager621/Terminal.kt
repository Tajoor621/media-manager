package com.media.manager621

import android.view.KeyEvent
import android.widget.*
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal fun MainActivity.terminal(remote:Remote) {
    if (!unlocked) return
    layout("SSH · ${remote.host}",compact=true)
    val active=AtomicBoolean(true)
    val generation=listingGeneration
    button("Disconnect") { showMediaHome() }
    val output=TextView(this).apply { typeface=android.graphics.Typeface.MONOSPACE;setTextColor(0xffffffff.toInt()) }
    val screen=ScrollView(this).apply {addView(output)}
    content.addView(screen,LinearLayout.LayoutParams(-1,resources.displayMetrics.heightPixels/3))
    note("Basic text terminal. Leaving this screen closes the session.")
    closeTerminal={ active.set(false) }
    withSsh(remote,{ ssh ->
        check(active.get())
        ssh.startSession().use { session ->
            session.allocatePTY("dumb",80,24,0,0,emptyMap())
            val shell=session.startShell()
            val writer=Executors.newSingleThreadExecutor()
            try {
                runOnUiThread {
                    if(!active.get() || generation!=listingGeneration || !unlocked) {
                        Thread { runCatching { shell.close() } }.start()
                        return@runOnUiThread
                    }
                    closeTerminal={
                        active.set(false)
                        Thread { runCatching { shell.close() } }.start()
                    }
                    val input=EditText(this).apply { hint="Terminal input"; isSingleLine=true }
                    var control=false
                    fun send(value:String) {
                        if(!active.get() || writer.isShutdown)return
                        val data=if(control&&value.isNotEmpty()) ((value[0].uppercaseChar().code and 31).toChar()).toString() else value
                        control=false
                        runCatching { writer.execute { runCatching {shell.outputStream.write(data.toByteArray());shell.outputStream.flush()} } }
                    }
                    val bar=LinearLayout(this)
                    for (label in listOf("Ctrl","Esc","Tab","↑","↓","←","→","Enter")) {
                        bar.addView(Button(this).apply {
                            text=label
                            setOnClickListener {
                                if(label=="Ctrl"){control=!control;toast(if(control)"Ctrl on" else "Ctrl off")}
                                else if(label=="Enter"){send(input.text.toString()+"\r");input.text.clear()}
                                else send(terminalKey(label))
                            }
                        })
                    }
                    content.addView(HorizontalScrollView(this).apply {addView(bar)})
                    input.setOnKeyListener { _,key,event ->
                        val special=mapOf(KeyEvent.KEYCODE_DPAD_UP to "↑",KeyEvent.KEYCODE_DPAD_DOWN to "↓",
                            KeyEvent.KEYCODE_DPAD_LEFT to "←",KeyEvent.KEYCODE_DPAD_RIGHT to "→",
                            KeyEvent.KEYCODE_ESCAPE to "Esc",KeyEvent.KEYCODE_TAB to "Tab")
                        when {
                            event.action!=KeyEvent.ACTION_DOWN -> false
                            special.containsKey(key) -> {send(terminalKey(special.getValue(key)));true}
                            event.isCtrlPressed && key in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> {send((key-KeyEvent.KEYCODE_A+1).toChar().toString());true}
                            else -> false
                        }
                    }
                    input.setOnEditorActionListener { _,_,_ -> send(input.text.toString()+"\r");input.text.clear();true }
                    content.addView(input)
                    input.requestFocus()
                }
                val reader=shell.inputStream.reader()
                val buffer=CharArray(2048)
                while(active.get()){
                    val n=reader.read(buffer)
                    if(n<0)break
                    val chunk=String(buffer,0,n)
                    runOnUiThread {
                        if(generation==listingGeneration && active.get()){
                            output.text=(output.text.toString()+chunk).takeLast(32000)
                            screen.fullScroll(android.view.View.FOCUS_DOWN)
                        }
                    }
                }
            } finally { active.set(false);writer.shutdownNow();shell.close() }
        }
    }) { toast("Shell closed") }
}
