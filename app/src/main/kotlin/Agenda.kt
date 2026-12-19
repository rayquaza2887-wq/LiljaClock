package local.lilja.clock.oss

import android.app.*
import android.content.*
import android.os.Build
import android.provider.Settings
import android.widget.EditText
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

data class Schedule(val id:String,val at:Long,val title:String,val reminded:Boolean=false) {
    fun dateTime()=at.beijing().let {it.monthValue.toString()+"月"+it.dayOfMonth+"日 "+it.hm()}
    fun json()=JSONObject().put("at",at).put("title",title).put("reminded",reminded).toString()
}

class Agenda(private val c:Context) {
    private val prefs=c.getSharedPreferences("agenda",0)
    private val clock=Clock(c)
    private val manager=c.getSystemService(AlarmManager::class.java)!!
    private val notes=c.getSystemService(NotificationManager::class.java)!!
    private val upcoming="schedule-next"
    private val reminder="schedule-due"
    fun list()=prefs.all.map { (id,value)->
        val o=JSONObject(value as String)
        Schedule(id,o.getLong("at"),o.getString("title"),o.optBoolean("reminded"))
    }.sortedBy {it.at}
    fun next()=list().firstOrNull { !it.reminded && it.at>clock.now() }
    fun save(event:Schedule) {
        require(event.title.isNotBlank() && event.title.length<=60)
        prefs.edit().putString(event.id,event.json()).apply()
        notes.cancel(event.id,83)
        refresh()
    }
    fun remove(event:Schedule){
        prefs.edit().remove(event.id).apply()
        notes.cancel(event.id,83)
        refresh()
    }
    fun setLockVisibility(on:Boolean){
        Options(c).showSchedule=on
        if(!on)list().filter {it.reminded}.forEach {notes.cancel(it.id,83)}
        refresh()
    }
    private fun show(e:Schedule,due:Boolean){
        val intent=Intent(c,MainActivity::class.java).setAction("local.lilja.CALENDAR")
            .putExtra("day",e.at.beijing().toLocalDate().toEpochDay())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val jump=PendingIntent.getActivity(c,e.id.hashCode(),intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title=(if(due)"日程提醒" else "下一条日程")+"  ·  "+e.dateTime()
        val note=Notification.Builder(c,if(due)reminder else upcoming)
            .setSmallIcon(android.R.drawable.ic_menu_today)
            .setVisibility(if(Options(c).showSchedule)Notification.VISIBILITY_PUBLIC else Notification.VISIBILITY_SECRET)
            .setCategory(Notification.CATEGORY_EVENT).setContentTitle(title).setContentText(e.title)
            .setStyle(Notification.BigTextStyle().bigText(e.title))
            .setWhen(e.at).setShowWhen(false).setOnlyAlertOnce(true).setContentIntent(jump)
            .setAutoCancel(due).setOngoing(!due).build()
        if(due)notes.notify(e.id,83,note) else notes.notify(82,note)
    }
    fun enabled()=notes.areNotificationsEnabled() &&
        listOf(upcoming,reminder).none {notes.getNotificationChannel(it)?.importance==NotificationManager.IMPORTANCE_NONE}
    fun refresh(){
        val now=clock.now()
        val events=list()
        if(events.isNotEmpty()){
            notes.createNotificationChannels(listOf(
                NotificationChannel(upcoming,"下一条日程",NotificationManager.IMPORTANCE_DEFAULT).apply {
                    setSound(null,null);enableVibration(false)
                },
                NotificationChannel(reminder,"日程到时提醒",NotificationManager.IMPORTANCE_HIGH)
            ))
        }
        val allowed=notes.areNotificationsEnabled()
        val edit=prefs.edit()
        events.filter {it.at<=now && !it.reminded}.forEach {
            if(allowed && now-it.at<3600000)show(it,true)
            edit.putString(it.id,it.copy(reminded=true).json())
        }
        edit.apply()
        val next=events.firstOrNull {it.at>now && !it.reminded}
        val wake=PendingIntent.getBroadcast(c,220,Intent(c,AgendaReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if(next==null){
            manager.cancel(wake)
            notes.cancel(82)
        } else {
            if(allowed && Options(c).showSchedule)show(next,false) else notes.cancel(82)
            val at=next.at-clock.offset
            try {
                if(Build.VERSION.SDK_INT<31 || manager.canScheduleExactAlarms())
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,wake)
                else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,wake)
            } catch (_:SecurityException){
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,wake)
            }
        }
        CalendarTile.refresh(c)
    }
}

class AgendaReceiver:BroadcastReceiver(){
    override fun onReceive(c:Context,intent:Intent){Agenda(c).refresh()}
}

fun Activity.editSchedule(agenda:Agenda,day:LocalDate,event:Schedule?,tint:Int,changed:()->Unit){
    val host=this
    val now=Clock(host).now().beijing()
    var time=event?.at?.beijing()?.toLocalTime()?:if(day==now.toLocalDate())
        now.plusMinutes(10).let {if(it.toLocalDate()==day)it.toLocalTime() else java.time.LocalTime.of(23,59)}
        else java.time.LocalTime.of(9,0)
    lateinit var dialog:Dialog
    dialog=sheet(if(event==null)"添加日程" else "编辑日程"){
        val title=EditText(host).apply {
            hint="日程标题";setSingleLine();setText(event?.title.orEmpty())
            filters=arrayOf(android.text.InputFilter.LengthFilter(60))
        }
        put(title,FILL,WRAP,0f,12)
        fun timeText()=day.toString()+"    "+two(time.hour)+":"+two(time.minute)
        val pick=pill(timeText(),false,tint){}
        pick.tap {
            TimePickerDialog(host,{_,h,m->time=java.time.LocalTime.of(h,m);pick.text=timeText()},
                time.hour,time.minute,true).show()
        }
        put(pick,FILL,WRAP,0f,12)
        put(label(if(Options(host).showSchedule)"按北京时间提醒，锁屏和日历小组件会显示时间与标题。可在设置中隐藏。"
            else "按北京时间提醒。锁屏已隐藏日程，日历小组件不显示标题。",13,muted),FILL,WRAP,0f,14)
        put(stack(true).apply {
            if(event!=null)put(pill("删除",false,rose){
                AlertDialog.Builder(host).setTitle("删除这条日程并取消提醒？").setNegativeButton("取消",null)
                    .setPositiveButton("删除"){_,_->agenda.remove(event);dialog.dismiss();changed()}.show()
            })
            put(pill("保存日程",true,tint){
                val name=title.text.toString().trim()
                val at=day.atTime(time.hour,time.minute).atZone(china).toInstant().toEpochMilli()
                if(name.isEmpty())title.error="请填写日程标题"
                else if(at<=Clock(host).now())notice("请选一个未来的时间")
                else {
                    agenda.save(Schedule(event?.id?:UUID.randomUUID().toString(),at,name))
                    dialog.dismiss();changed()
                    if(!agenda.enabled()){
                        AlertDialog.Builder(host).setMessage("日程已保存，系统通知被关闭。请允许日程通知并开启锁屏显示。")
                            .setNegativeButton("稍后",null).setPositiveButton("去设置"){_,_->
                                val i=Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName)
                                if(i.resolveActivity(packageManager)!=null)startActivity(i)
                            }.show()
                    }else if(!Alarms(host).allowed())notice("日程已保存，未授权精确闹钟时提醒可能延迟")
                }
            },0,WRAP,1f,6)
        },FILL,WRAP,0f,14)
    }
}
