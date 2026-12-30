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
        "Refresh" to {browseInternal(folder)},
        "Trash" to {trashScreen(folder)},
        "Vault" to {showVault()},
        "Search" to {textDialog("Filter",query){query=it;browseInternal(folder)}}
    )
    val keys=prefs.getString("bindings",null)?.split(",") ?: listOf("alt+f","alt+p","alt+l","alt+u","alt+r","alt+t","alt+v","alt+s")
    val shown=prefs.getStringSet("shown",actions.keys).orEmpty()
    shortcuts=keys.zip(actions.values).filter{it.first!="-"} .toMap()
    actions.entries.forEachIndexed {i,(name,action)->if(name in shown)button("$name · ${keys[i]}") {action()}}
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
                textDialog("Alt+key, Ctrl+key or - in order · ${labels.joinToString()}",keys.joinToString(",")){v->
                    val next=v.lowercase().split(",").map{it.trim()}
                    if(!validBindings(next,actions.size))error("One unique shortcut per action. Use - for none.")
                    else {prefs.edit().putString("bindings",next.joinToString(",")).apply();browseInternal(folder)}
                }
            }.show()
    }
}
internal fun validKeys(keys:String)=keys.matches(Regex("[a-z]{5}")) && keys.toSet().size==5

internal fun validBindings(keys:List<String>,count:Int):Boolean{
    val bound=keys.filter{it!="-"}
    return keys.size==count && bound.distinct().size==bound.size && bound.all{it.matches(Regex("(alt|ctrl)[+][a-z0-9]"))}
}
