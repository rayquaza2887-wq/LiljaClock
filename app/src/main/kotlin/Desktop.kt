package local.lilja.clock.oss

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import java.time.LocalDate

private const val TILE_FLAGS=PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
private const val SELECT="local.lilja.clock.oss.SELECT_CALENDAR_DATE"
private const val FOLLOW_TODAY=Long.MIN_VALUE

private fun clockViews(c:Context)=RemoteViews(c.packageName,
    c.resources.getIdentifier("clock_tile","layout",c.packageName))

class ClockTile:AppWidgetProvider(){
    override fun onUpdate(c:Context,manager:AppWidgetManager,ids:IntArray){
        val clock=clockViews(c)
        val intent=Intent(c,MainActivity::class.java).setAction(Intent.ACTION_MAIN)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        clock.setOnClickPendingIntent(c.resources.getIdentifier("tile_root","id",c.packageName),
            PendingIntent.getActivity(c,1,intent,TILE_FLAGS))
        manager.updateAppWidget(ids,clock)
    }
}

class CalendarTile:AppWidgetProvider(){
    private fun prefs(c:Context)=c.getSharedPreferences("calendar_tiles",Context.MODE_PRIVATE)

    override fun onUpdate(c:Context,manager:AppWidgetManager,ids:IntArray){
        val saved=prefs(c)
        for(widget in ids){
            val date=saved.getLong("date_$widget",FOLLOW_TODAY)
            val state=TileSelection(if(date==FOLLOW_TODAY)null else LocalDate.ofEpochDay(date),
                saved.getInt("page_$widget",-1),saved.getBoolean("full_$widget",false))
            val panel=TileMonth(c,state)
            for((slot,target) in panel.actions){
                // 每个实例、每个控件复用一个广播。翻月更新日期参数，不创建无限多的待处理操作。
                val intent=Intent(c,CalendarTile::class.java).setAction(SELECT)
                    .setData(Uri.parse("lilja://calendar/$widget/$slot"))
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widget)
                    .putExtra("date",target.date?.toEpochDay() ?: FOLLOW_TODAY)
                    .putExtra("page",target.page).putExtra("full",target.full)
                panel.view.setOnClickPendingIntent(slot,PendingIntent.getBroadcast(c,0,intent,TILE_FLAGS))
            }
            manager.updateAppWidget(widget,panel.view)
        }
    }
    override fun onReceive(c:Context,intent:Intent){
        when(intent.action){
            SELECT->{
                val widget=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID)
                val manager=AppWidgetManager.getInstance(c)
                if(widget !in manager.getAppWidgetIds(ComponentName(c,CalendarTile::class.java)))return
                prefs(c).edit()
                    .putLong("date_$widget",intent.getLongExtra("date",FOLLOW_TODAY))
                    .putInt("page_$widget",intent.getIntExtra("page",-1))
                    .putBoolean("full_$widget",intent.getBooleanExtra("full",false)).apply()
                onUpdate(c,manager,intArrayOf(widget))
            }
            Intent.ACTION_DATE_CHANGED,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED->refresh(c)
            else->super.onReceive(c,intent)
        }
    }
    override fun onDeleted(c:Context,ids:IntArray){
        val edit=prefs(c).edit()
        for(widget in ids)edit.remove("date_$widget").remove("page_$widget").remove("full_$widget")
        edit.apply()
    }
    companion object {
        fun refresh(c:Context){
            val manager=AppWidgetManager.getInstance(c)
            val ids=manager.getAppWidgetIds(ComponentName(c,CalendarTile::class.java))
            if(ids.isNotEmpty())CalendarTile().onUpdate(c,manager,ids)
        }
    }
}

private fun Activity.previewCalendar():View {
    val holder=FrameLayout(this)
    fun render(state:TileSelection){
        val panel=TileMonth(this,state)
        val preview=panel.view.apply(this,holder)
        for((id,target) in panel.actions){
            preview.findViewById<View>(id).setOnClickListener {render(target)}
        }
        holder.removeAllViews()
        holder.addView(preview,FILL,FILL)
    }
    render(TileSelection())
    return holder
}

fun Activity.desktopCards(tint:Int){
    val host=this
    val manager=AppWidgetManager.getInstance(this)
    fun addCard(name:String,provider:Class<out AppWidgetProvider>)=pill("添加"+name+"到桌面",true,tint){
        val requested=try {
            manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(ComponentName(host,provider),null,null)
        } catch (_:IllegalStateException){false}
        if(!requested)notice("请长按桌面空白处，在小组件中找到莉莉娅时钟")
    }
    sheet("桌面小组件"){
        put(label("时钟默认占 5 × 2 格，透明背景。长按卡片可调整大小。",13,muted),FILL,WRAP,0f,10)
        val preview=clockViews(host).apply(host,this)
        // 仅预览使用渐变底，桌面时钟直接叠在壁纸上。
        preview.background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.rgb(111,151,193),Color.rgb(169,134,170))).apply {cornerRadius=dp(18).toFloat()}
        put(preview,FILL,123,0f,8)
        put(addCard("时钟",ClockTile::class.java),FILL,WRAP,0f,8)
        put(label("点日期查看日程，圆点表示有安排。点标题展开全文。",13,muted),FILL,WRAP,0f,14)
        put(previewCalendar(),FILL,286,0f,8)
        put(addCard("日历",CalendarTile::class.java),FILL,WRAP,0f,8)
    }
}
