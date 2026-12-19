package local.lilja.clock.oss

import android.content.Context
import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.UnderlineSpan
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate

// 空日期跟随北京时间的今天。未手动翻页时优先显示尚未到时的第一项。
internal data class TileSelection(val date:LocalDate?=null,val page:Int=-1,val full:Boolean=false)

private fun dayNumber(date:LocalDate,info:Today,hasEvents:Boolean,today:Boolean):CharSequence {
    val number=date.dayOfMonth.toString()
    val label=SpannableString(number+info.badge+if(hasEvents)"•" else "")
    if(label.length>number.length)
        label.setSpan(RelativeSizeSpan(.69f),number.length,label.length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    if(today)label.setSpan(UnderlineSpan(),0,number.length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    return label
}

internal class TileMonth(private val c:Context,state:TileSelection) {
    private fun id(key:String,type:String="id")=c.resources.getIdentifier(key,type,c.packageName)
    val view=RemoteViews(c.packageName,id("calendar_tile","layout"))
    val actions=mutableMapOf<Int,TileSelection>()
    private fun visible(key:String,show:Boolean)=view.setViewVisibility(id(key),if(show)View.VISIBLE else View.GONE)

    init {
        val now=Clock(c).now()
        val today=now.beijing().toLocalDate()
        val date=state.date ?: today
        val options=Options(c)
        val accent=if(options.blue)sky else rose
        val show=options.showSchedule
        val events=if(show)Agenda(c).list() else emptyList()
        val byDate=events.groupBy {it.at.beijing().toLocalDate()}
        val data=CalendarData(c)
        view.setTextViewText(id("month_title"),"${date.year}年 ${date.monthValue}月")
        view.setTextColor(id("go_today"),accent)
        actions[id("prev_month")]=TileSelection(date.minusMonths(1))
        actions[id("next_month")]=TileSelection(date.plusMonths(1))
        actions[id("go_today")]=TileSelection()

        val first=date.withDayOfMonth(1)
        val start=first.minusDays(first.dayOfWeek.value-1L)
        val weeks=(first.dayOfWeek.value-1+date.lengthOfMonth()+6)/7
        val highlight=id("tile_selected","drawable")
        for(row in 0..5)visible("week_"+row,row<weeks)
        for(slot in 0 until weeks*7){
            val d=start.plusDays(slot.toLong())
            val cell=id("day_"+slot)
            val info=data.day(d)
            val hasEvents=d in byDate
            val color=when {
                d==date -> paper
                d.month!=date.month -> Color.rgb(153,162,184)
                d==today -> accent
                info.badge=="班" -> sky
                info.free -> rose
                else -> ink
            }
            view.setInt(cell,"setBackgroundResource",if(d==date)highlight else 0)
            view.setTextColor(cell,color)
            view.setTextViewText(cell,dayNumber(d,info,hasEvents,d==today && d!=date))
            val desc="${d.monthValue}月${d.dayOfMonth}日"+info.badge+
                (if(d==date)"，已选中" else "")+(if(hasEvents)"，有日程" else "")
            view.setContentDescription(cell,desc)
            actions[cell]=TileSelection(d.takeUnless {it==today})
        }

        val info=data.day(date)
        val caption=listOf("${date.monthValue}月${date.dayOfMonth}日",info.lunar,info.termToday,info.mark)
            .filter { it.isNotEmpty() }.joinToString(" · ")
        view.setTextViewText(id("day_caption"),caption)
        val entries=byDate[date].orEmpty()
        val count=entries.size
        val page=if(state.page<0)entries.indexOfFirst {it.at>now && !it.reminded}.coerceAtLeast(0)
                 else state.page.coerceAtMost((count-1).coerceAtLeast(0))
        val event=entries.getOrNull(page)
        val next=if(date==today && count==0)events.firstOrNull {it.at>now && !it.reminded} else null
        val line=when {
            !show -> "已隐藏日程详情"
            event!=null -> event.at.beijing().hm()+"   "+event.title
            next!=null -> "今天无日程 · 下次 "+next.dateTime()+" "+next.title
            else -> "当天没有日程"
        }
        val full=state.full && event!=null
        visible("month_grid",!full)
        visible("event_row",!full)
        visible("event_full",full)
        visible("back_month",full)
        visible("prev_event",count>1)
        visible("next_event",count>1)
        view.setTextViewText(id("page_number"),if(count>1)"${page+1} / $count" else "")
        view.setTextViewText(id("event_summary"),line)
        view.setTextColor(id("event_summary"),if(event==null && next==null)muted else accent)
        view.setTextViewText(id("event_full"),if(full)line else "")
        if(count>1){
            actions[id("prev_event")]=TileSelection(date,(page+count-1)%count)
            actions[id("next_event")]=TileSelection(date,(page+1)%count)
        }
        if(event!=null){
            actions[id("event_summary")]=TileSelection(date,page,true)
            actions[id("back_month")]=state.copy(full=false)
        } else if(next!=null){
            actions[id("event_summary")]=TileSelection(next.at.beijing().toLocalDate())
        } else {
            // 桌面可能复用上一次的视图，空日期不能残留旧日程的点击操作。
            view.setOnClickPendingIntent(id("event_summary"),null)
        }
    }
}
