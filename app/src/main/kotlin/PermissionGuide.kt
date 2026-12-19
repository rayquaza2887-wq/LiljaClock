package local.lilja.clock.oss

import android.app.Activity
import android.os.Build
import android.view.Gravity
import android.widget.LinearLayout
import local.lilja.clock.oss.RingAccess.Step

/** 只在按钮点击时申请。离开系统设置后重读状态，不自动打开下一个授权页。 */
internal class PermissionGuide(
    private val host:Activity,
    private val alarms:Alarms,
    private val tint:Int,
    private val tryAlarm:()->Unit
) {
    private val content=host.stack()
    private var last:RingAccess.Status?=null
    private val colorOS=listOf(Build.BRAND,Build.MANUFACTURER).any {
        it.lowercase() in setOf("oneplus","oppo","realme")
    }
    val dialog=host.sheet("闹钟权限"){
        put(host.label("让闹钟准时响起，在锁屏上播放视频。可稍后在「设置 → 检查响铃权限」继续。",14,muted),
            FILL,WRAP,0f,10)
        put(content,FILL)
    }

    private fun LinearLayout.permission(title:String,detail:String,step:Step,enabled:Boolean?,action:String="去开启"){
        put(host.card().apply {
            put(host.stack().apply {
                put(host.label(title,15,ink,true),FILL)
                put(host.label(detail,12,muted),FILL,WRAP,0f,4)
            },0,WRAP,1f)
            if(enabled==true){
                put(host.label("已开启",13,tint,true).apply {gravity=Gravity.CENTER},78,42,0f,6)
            } else {
                put(host.pill(action,enabled==false,tint){RingAccess.request(host,step)}.apply {
                    contentDescription=action+" · "+title
                    pad(8,6)
                },78,WRAP,0f,6)
            }
        },FILL,WRAP,0f,9)
    }

    fun refresh(){
        val status=RingAccess.status(host,alarms.allowed())
        if(last==status)return
        last=status
        with(content){
            removeAllViews()
            permission("通知","显示闹钟的停止、贪睡按钮和日程提醒。",Step.NOTIFICATIONS,status.notifications)
            if(Build.VERSION.SDK_INT>=31)
                permission("精确闹钟","允许在设定时间唤醒手机。",Step.EXACT,status.exact)
            if(Build.VERSION.SDK_INT>=34)
                permission("全屏通知","允许响铃页在锁屏时弹出。",Step.FULL_SCREEN,status.fullScreen)
            if(!status.highPriority)
                permission("响铃通知类别","开启「闹钟响铃」，设为高优先级并允许锁屏提醒。",Step.CHANNEL_SETTINGS,false,"去设置")
            if(Build.VERSION.SDK_INT>=29){
                put(host.label("锁屏播放",15,ink,true),FILL,WRAP,0f,16)
                permission("悬浮窗 · 可选","允许显示在其他应用上层，帮助部分手机在锁屏时打开响铃页。",Step.OVERLAY,status.overlay)
                val path=if(colorOS)"在「权限管理 → 特殊应用权限 → 后台弹出界面」中，为莉莉娅时钟选择允许。"
                    else "如手机还有后台弹窗或锁屏显示开关，请在应用权限中核对。"
                // 厂商开关没有统一查询接口，不能用悬浮窗状态代替。
                permission(if(colorOS)"后台弹出界面" else "后台弹窗与锁屏",path,Step.APP_INFO,null,"去核对")
            }
            val testReady=status.required==null
            if(testReady){
                put(host.label("点试响后按电源键锁屏。若系统询问是否允许「锁屏显示」，请在手机上确认后再试一次。",13,muted),
                    FILL,WRAP,0f,14)
            }
            put(host.stack(true).apply {
                put(host.pill(if(testReady)"完成" else "稍后设置",false,tint){ dialog.dismiss() },0,WRAP,1f)
                if(testReady){
                    val sticker=host.picture()
                    val lib=Library(host)
                    lib.image(sticker,lib.face("18"),110)
                    put(host.stickerButton("10 秒试响",sticker,tint,true){
                        if(RingService.current?.alarm!=null || alarms.get(999999)?.enabled==true){
                            host.notice("已有响铃或试响，请先停止")
                        }else{
                            dialog.dismiss()
                            tryAlarm()
                        }
                    },0,WRAP,1.3f,10)
                }
            },FILL,WRAP,0f,14)
        }
    }
}
