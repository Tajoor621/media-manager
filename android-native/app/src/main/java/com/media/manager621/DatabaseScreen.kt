package com.media.manager621
import android.database.sqlite.SQLiteDatabase
import android.database.Cursor
import java.io.File

internal fun MainActivity.databaseScreen(file:File,table:String?=null,page:Int=0) {
    if (!unlocked || !hasAllFilesAccess()) return
    layout("Database · ${table ?: file.name}",compact=true)
    button("Back") { if(table==null)previewBack?.invoke() else databaseScreen(file) }
    readForScreen({
        SQLiteDatabase.openDatabase(file.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use { db ->
            val schema=mutableMapOf<String,String>()
            db.rawQuery("SELECT name,sql FROM sqlite_master WHERE type='table' ORDER BY name",null).use { c ->
                while(c.moveToNext())schema[c.getString(0)]=c.getString(1)?:""
            }
            val rows=mutableListOf<String>()
            if(table!=null&&table in schema)db.rawQuery(sqlPage(table,page),null).use { c ->
                while(c.moveToNext()) rows.add(c.columnNames.mapIndexed { i,name ->
                    val value=when(c.getType(i)){
                        Cursor.FIELD_TYPE_BLOB -> "[binary]"
                        Cursor.FIELD_TYPE_NULL -> "NULL"
                        else -> c.getString(i).take(512)
                    }
                    "$name · $value"
                }.joinToString("\n"))
            }
            schema to rows
        }
    }) { (schema,rows) ->
        if(table==null) schema.keys.forEach { name -> button(name){databaseScreen(file,name)} }
        else {
            note(schema[table].orEmpty())
            note("Page ${page+1}")
            if(page>0)button("Previous") {databaseScreen(file,table,page-1)}
            if(rows.size>50)button("Next") {databaseScreen(file,table,page+1)}
            lazyFiles(content,rows.take(50)) { value -> text=value }
        }
    }
}
