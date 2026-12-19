package local.lilja.clock.oss

import android.app.Activity
import android.app.DatePickerDialog
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import java.time.LocalDate

private const val week="一二三四五六日"

private fun pendingFor(date:LocalDate,now:Long,entries:List<Alarm>):List<String> {
    val from=maxOf(now,date.atStartOfDay(china).toInstant().toEpochMilli()-1)
    return entries.filter {it.enabled}.mapNotNull {a->
        val at=when {
            a.days==0 -> a.next(now)
            a.snooze>0 && a.snooze<=from -> a.copy(snooze=0).next(from)
            else -> a.next(from)
        }
        if(at<=now)return@mapNotNull null
        val time=at.beijing()
        if(time.toLocalDate()!=date)null else time.hm()+"   "+a.label+if(at==a.snooze)" · 贪睡" else ""
    }.sorted()
}

private fun Activity.dayCell(date:LocalDate,selected:LocalDate,today:LocalDate,data:Today,
                             tint:Int,select:(LocalDate)->Unit):LinearLayout {
    val active=date==selected
    val outside=date.month!=selected.month
    val color=when {
        active->paper
        outside->Color.rgb(148,156,175)
        data.badge=="班"->sky
        data.free->rose
        else->ink
    }
    return stack().apply {
        gravity=Gravity.CENTER
        isSelected=active
        if(active)background=shape(tint,13)
        else if(date==today)background=shape(paper,13).apply {setStroke(dp(2),tint)}
        val line=stack(true).apply {
            gravity=Gravity.CENTER
            put(label(date.dayOfMonth.toString(),16,color,true))
            if(data.badge.isNotEmpty())put(label(data.badge,10,color,true),WRAP,WRAP,0f,1)
        }
        put(line,FILL)
        val sub=when {
            active->paper
            outside->color
            data.termToday.isNotEmpty()->sky
            else->muted
        }
        put(label(data.caption,11,sub,data.termToday.isNotEmpty()),WRAP,WRAP,0f,2)
        contentDescription=listOf(date.toString(),data.lunar,data.termToday,data.mark,
            if(date==today)"今天" else "").filter{it.isNotEmpty()}.joinToString(" ")
        tap {select(date)}
    }
}

fun Activity.showCalendar(clock:Clock,calendar:CalendarData,alarms:Alarms,tint:Int,
                          initial:LocalDate=clock.now().beijing().toLocalDate()) {
    val host=this
    val agenda=Agenda(host)
    var selected=initial
    val title=pill("",false,ink){}.apply {contentDescription="跳转日期";pad(3,4)}
    val grid=stack()
    val detail=stack().apply {background=shape(paper);pad(12,10)}
    fun show(day:LocalDate){
        selected=day
        val now=clock.now()
        val today=now.beijing().toLocalDate()
        title.text=day.year.toString()+"年 "+day.monthValue+"月  ▾"
        val start=day.withDayOfMonth(1)
        val first=start.minusDays(start.dayOfWeek.value-1L)
        val schedules=agenda.list().groupBy {it.at.beijing().toLocalDate()}
        grid.removeAllViews()
        repeat(6) {row->
            val strip=stack(true)
            repeat(7) {column->
                val date=first.plusDays(row*7L+column)
                val cell=dayCell(date,day,today,calendar.day(date),tint,::show)
                if(schedules.containsKey(date)){
                    cell.contentDescription=cell.contentDescription.toString()+" 有日程"
                    cell.put(android.view.View(host).apply {background=shape(if(date==day)paper else tint,2)},12,3,0f,1)
                }
                strip.put(cell,0,46,1f)
            }
            grid.put(strip,FILL)
        }
        val data=calendar.day(day)
        detail.removeAllViews()
        detail.put(stack(true).apply {
            put(label(day.monthValue.toString()+"月"+day.dayOfMonth+"日  星期"+week[day.dayOfWeek.value-1],16,ink,true),0,WRAP,1f)
            put(label(data.mark,13,if(data.free)rose else sky,true))
        },FILL)
        detail.put(stack(true).apply {
            put(label(listOf(data.lunar,data.termToday).filter{it.isNotEmpty()}.joinToString("  ·  "),14,muted),0,WRAP,1f)
            if(day>=today)put(pill("＋ 日程",true,tint){editSchedule(agenda,day,null,tint){show(day)}})
        },FILL,WRAP,0f,4)
        schedules[day]?.forEach {event->
            detail.put(label(event.at.beijing().hm()+"   "+event.title,15,tint,true).apply {
                pad(4,10)
                tap {editSchedule(agenda,day,event,tint){show(day)}}
            },FILL)
        }
        if(day>=today){
            val list=pendingFor(day,now,alarms.list())
            detail.put(label(if(list.isEmpty())"当天没有待响闹钟" else "待响闹钟",13,muted),FILL,WRAP,0f,8)
            list.forEach {detail.put(label(it,15,ink,true),FILL,WRAP,0f,4)}
        }
    }
    title.tap {
        DatePickerDialog(host,{_,year,month,day->show(LocalDate.of(year,month+1,day))},
            selected.year,selected.monthValue-1,selected.dayOfMonth).show()
    }
    sheet("日历"){
        put(stack(true).apply {
            fun arrow(text:String,name:String,step:Long)=pill(text,false,ink){show(selected.plusMonths(step))}.apply {
                contentDescription=name;textSize=23f;pad(0)
            }
            put(arrow("‹","上个月",-1),42,42)
            put(title,0,42,1f,6)
            put(arrow("›","下个月",1),42,42,0f,6)
            put(pill("今天",true,tint){show(clock.now().beijing().toLocalDate())},WRAP,42,0f,8)
        },FILL,WRAP,0f,10)
        put(stack(true).apply {
            week.forEachIndexed {i,ch->
                put(label(ch.toString(),13,if(i>=5)rose else muted,true).apply {gravity=Gravity.CENTER},0,32,1f)
            }
        },FILL,WRAP,0f,6)
        put(grid,FILL)
        put(detail,FILL,WRAP,0f,8)
    }
    show(selected)
}
