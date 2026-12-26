package com.media.manager621
internal fun sqlPage(table:String,page:Int):String {
    require(page >= 0 && '\u0000' !in table)
    return "SELECT * FROM \"" + table.replace("\"","\"\"") + "\" LIMIT 51 OFFSET " + page*50L
}
