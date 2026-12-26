package com.media.manager621

import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

private class FileHolder(val label: TextView) : RecyclerView.ViewHolder(label)

internal fun <T> MainActivity.lazyFiles(parent: ViewGroup, files: List<T>, bind: TextView.(T) -> Unit) {
    val list = RecyclerView(this)
    list.layoutManager = LinearLayoutManager(this)
    list.adapter = object : RecyclerView.Adapter<FileHolder>() {
        var loaded = minOf(128,files.size)
        override fun getItemCount() = loaded
        override fun onCreateViewHolder(parent: ViewGroup, type: Int) =
            FileHolder(TextView(parent.context).apply {
                layoutParams = RecyclerView.LayoutParams(-1,-2)
                textSize = 17f
                setTextColor(0xfff1e8d8.toInt())
                setPadding(14,24,14,24)
            })
        override fun onBindViewHolder(holder: FileHolder, position: Int) {
            holder.label.bind(files[position])
            if (position >= loaded-20 && loaded < files.size) list.post {
                if (position >= loaded-20 && loaded < files.size) {
                    val old = loaded
                    loaded = minOf(files.size,loaded+128)
                    notifyItemRangeInserted(old,loaded-old)
                }
            }
        }
    }
    parent.addView(list,ViewGroup.LayoutParams(-1, minOf(resources.displayMetrics.heightPixels*2/3,
        (files.size.coerceAtMost(100)*80*resources.displayMetrics.density).toInt())))
}
