package local.lilja.clock.oss

import android.app.*
import android.content.*
import android.os.Build
import org.json.JSONObject
import java.time.ZonedDateTime

data class Alarm(val id:Int,val label:String,val hour:Int,val minute:Int,val days:Int=0,
                 val enabled:Boolean=false,val media:String="",val snooze:Long=0,val sound:String="") {
    fun time()=two(hour)+":"+two(minute)
    fun repeats()=when(days) {
        0->"仅一次";31->"周一至周五";96->"周六、周日";127->"每天"
        else->"周"+(0..6).filter{ days and (1 shl it)!=0 }.map{"一二三四五六日"[it]}.joinToString("")
    }
    fun next(now:Long):Long {
        if(!enabled)return Long.MAX_VALUE
        if(snooze>0)return snooze
        var t:ZonedDateTime=now.beijing().withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        while(t.toInstant().toEpochMilli()<=now || (days!=0 && (days and (1 shl (t.dayOfWeek.value-1)))==0))
            t=t.plusDays(1)
        return t.toInstant().toEpochMilli()
    }
    fun json()=JSONObject().put("id",id).put("label",label).put("h",hour).put("m",minute)
        .put("days",days).put("enabled",enabled).put("media",media).put("sound",sound).put("snooze",snooze).toString()
}
class Alarms(private val c:Context) {
    private val prefs=c.getSharedPreferences("alarms",0)
    private val manager=c.getSystemService(AlarmManager::class.java)!!
    private val clock=Clock(c)
    private val library by lazy {Library(c)}
    fun allowed()=Build.VERSION.SDK_INT<31 || manager.canScheduleExactAlarms()
    fun seed(){
        if(prefs.contains("seed"))return
        val init=prefs.edit().putBoolean("seed",true)
        for(a in listOf(Alarm(1,"早安，制作人",7,30,31),Alarm(2,"午休结束",13,30,127),Alarm(3,"晚安时间",22,30,127)))
            init.putString(a.id.toString(),a.json())
        init.apply()
    }
    fun get(id:Int):Alarm? {
        val j=JSONObject(prefs.getString(id.toString(),null)?:return null)
        val media=j.getString("media")
        val audioOnly=!j.has("sound") && media.isNotEmpty() && library.forPlayback(media)?.kind=="audio"
        return Alarm(id,j.getString("label"),j.getInt("h"),j.getInt("m"),j.getInt("days"),
            j.getBoolean("enabled"),if(audioOnly)"" else media,j.getLong("snooze"),
            if(audioOnly)media else j.optString("sound"))
    }
    fun list()=prefs.all.keys.mapNotNull { it.toIntOrNull()?.let(::get) }.sortedBy { it.hour*60+it.minute }
    private fun event(id:Int,at:Long)=PendingIntent.getBroadcast(c,id,
        Intent(c,AlarmReceiver::class.java).setAction("local.lilja.RING").putExtra("id",id).putExtra("at",at),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun register(a:Alarm){
        val now=clock.now()
        val at=a.next(now)
        val trigger=event(a.id,at)
        manager.cancel(trigger)
        if(!a.enabled || !allowed())return
        val show=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        try {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(maxOf(at,now+300)-clock.offset,show),trigger)
        } catch (_:SecurityException){android.util.Log.w("Lilja","Exact alarms disabled")}
    }
    fun save(a:Alarm) {
        require(a.hour in 0..23 && a.minute in 0..59 && a.days in 0..127)
        prefs.edit().putString(a.id.toString(),a.json()).apply()
        register(a)
    }
    fun remove(a:Alarm){
        manager.cancel(event(a.id,0))
        prefs.edit().remove(a.id.toString()).apply()
    }
    fun unbind(item:Item){
        val change=prefs.edit()
        for(a in list()){
            if(a.media==item.id || a.sound==item.id){
                val edited=a.copy(media=if(a.media==item.id)"" else a.media,
                    sound=if(a.sound==item.id)"" else a.sound)
                change.putString(a.id.toString(),edited.json())
            }
        }
        change.apply()
    }
    fun snooze(a:Alarm)=save(a.copy(enabled=true,snooze=clock.now()+300000))
    fun fire(id:Int,at:Long){
        val a=get(id)?:return
        if(!a.enabled || at-clock.now()>2000)return
        save(a.copy(enabled=a.days!=0,snooze=0))
        c.startForegroundService(Intent(c,RingService::class.java).putExtra("id",id))
    }
}

class AlarmReceiver:BroadcastReceiver(){
    override fun onReceive(c:Context,intent:Intent){
        val alarms=Alarms(c)
        if(intent.action=="local.lilja.RING")alarms.fire(intent.getIntExtra("id",-1),intent.getLongExtra("at",0))
        else {
            if(intent.action==Intent.ACTION_TIME_CHANGED)Clock(c).reset()
            alarms.list().forEach(alarms::register)
            Agenda(c).refresh()
        }
    }
}
