package local.lilja.clock.oss

import android.content.Context

class Options(c:Context) {
    private val prefs=c.getSharedPreferences("options",0)
    var guideShown:Boolean
        get()=prefs.getBoolean("guideShown",false)
        set(value){prefs.edit().putBoolean("guideShown",value).apply()}
    var askedNotifications:Boolean
        get()=prefs.getBoolean("askedNotifications",false)
        set(value){prefs.edit().putBoolean("askedNotifications",value).apply()}
    var volume:Int
        get()=prefs.getInt("volume",65)
        set(value){prefs.edit().putInt("volume",value.coerceIn(0,100)).apply()}
    var awake:Boolean
        get()=prefs.getBoolean("awake",true)
        set(value){prefs.edit().putBoolean("awake",value).apply()}
    var blue:Boolean
        get()=prefs.getBoolean("blue",false)
        set(value){prefs.edit().putBoolean("blue",value).apply()}
    var auto:Boolean
        get()=prefs.getBoolean("auto",true)
        set(value){prefs.edit().putBoolean("auto",value).apply()}
    var art:String
        get()=prefs.getString("art","wink")!!
        set(value){prefs.edit().putString("art",value).apply()}
    var classic:Boolean
        get()=prefs.getBoolean("classic",false)
        set(value){prefs.edit().putBoolean("classic",value).apply()}
    var rotateArt:Boolean
        get()=prefs.getBoolean("rotateArt",true)
        set(value){prefs.edit().putBoolean("rotateArt",value).apply()}
    var showSchedule:Boolean
        get()=prefs.getBoolean("showSchedule",true)
        set(value){prefs.edit().putBoolean("showSchedule",value).apply()}
}
