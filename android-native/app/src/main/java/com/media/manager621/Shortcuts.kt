package com.media.manager621
import android.app.AlertDialog
import java.io.File

internal fun MainActivity.toolbar(folder:File) {
    val prefs=getSharedPreferences("toolbar",0)
    val actions=linkedMapOf<String,()->Unit>(
        "Favorites" to {favorites(folder){browseInternal(it)}},
        "Two panes" to {openPanes(folder)},
        "Locations" to {showVolumes()},
        "Usage" to {spaceScreen(folder)},
        "Refresh" to {browseInternal(folder)}
    )
    val keys=prefs.getString("keys","fplur")!!
    val shown=prefs.getStringSet("shown",actions.keys).orEmpty()
    shortcuts=keys.zip(actions.values).toMap()
    actions.entries.forEachIndexed {i,(name,action)->if(name in shown)button("$name · Alt+${keys[i]}") {action()}}
    button("Customize tools and keys"){
        val labels=actions.keys.toTypedArray()
        val checked=BooleanArray(labels.size){labels[it] in shown}
        AlertDialog.Builder(this).setTitle("Visible tools")
            .setMultiChoiceItems(labels,checked){_,i,value->checked[i]=value}
            .setNegativeButton("Reset"){_,_->prefs.edit().clear().apply();browseInternal(folder)}
            .setPositiveButton("Save"){_,_->
                prefs.edit().putStringSet("shown",labels.filterIndexed{i,_->checked[i]}.toSet()).apply()
                browseInternal(folder)
            }.setNeutralButton("Keys"){_,_->
                textDialog("Five Alt letters · ${labels.joinToString()}",keys){v->
                    val next=v.lowercase()
                    if(!next.matches(Regex("[a-z]{5}")) || next.toSet().size!=5)error("Use five different letters")
                    else {prefs.edit().putString("keys",next).apply();browseInternal(folder)}
                }
            }.show()
    }
}
