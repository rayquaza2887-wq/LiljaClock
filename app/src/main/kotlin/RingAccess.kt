package local.lilja.clock.oss

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

internal object RingAccess {
    const val CHANNEL="wake-v1"
    const val NOTIFICATION_REQUEST=41
    enum class Step { NOTIFICATIONS, EXACT, FULL_SCREEN, CHANNEL_SETTINGS, OVERLAY, APP_INFO }

    data class Status(val notifications:Boolean,val exact:Boolean,val fullScreen:Boolean,
                      val importance:Int,val overlay:Boolean){
        val required get()=when {
            !notifications -> Step.NOTIFICATIONS
            !exact -> Step.EXACT
            !fullScreen -> Step.FULL_SCREEN
            importance==NotificationManager.IMPORTANCE_NONE -> Step.CHANNEL_SETTINGS
            else -> null
        }
        val highPriority get()=importance>=NotificationManager.IMPORTANCE_HIGH
    }

    fun status(c:Context,exact:Boolean):Status {
        val nm=c.getSystemService(NotificationManager::class.java)!!
        return Status(nm.areNotificationsEnabled(),exact,fullScreen(nm),channel(c).importance,
            Build.VERSION.SDK_INT>=29 && Settings.canDrawOverlays(c))
    }

    // 保留原通道和用户对它的选择。声音由播放器统一控制，避免视频上叠加系统铃声。
    fun channel(c:Context):NotificationChannel {
        val nm=c.getSystemService(NotificationManager::class.java)!!
        nm.getNotificationChannel(CHANNEL)?.let {return it}
        val channel=NotificationChannel(CHANNEL,"闹钟响铃",NotificationManager.IMPORTANCE_HIGH).apply {
            lockscreenVisibility=Notification.VISIBILITY_PUBLIC
            setSound(null,AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
        nm.createNotificationChannel(channel)
        return nm.getNotificationChannel(CHANNEL) ?: channel
    }

    private fun fullScreen(nm:NotificationManager)=Build.VERSION.SDK_INT<34 || nm.canUseFullScreenIntent()
    fun locked(c:Context)=c.getSystemService(KeyguardManager::class.java)!!.isKeyguardLocked ||
        !c.getSystemService(PowerManager::class.java)!!.isInteractive

    fun canAssist(c:Context):Boolean {
        if(!locked(c) || !Settings.canDrawOverlays(c))return false
        val nm=c.getSystemService(NotificationManager::class.java)!!
        return nm.areNotificationsEnabled() && fullScreen(nm) &&
            channel(c).importance>=NotificationManager.IMPORTANCE_HIGH
    }

    private fun open(a:Activity,intent:Intent){
        try {
            a.startActivity(intent)
        } catch (_:android.content.ActivityNotFoundException){
            a.notice("请从系统设置打开莉莉娅时钟的应用详情")
        } catch (_:SecurityException){
            a.notice("系统限制了此入口，请手动检查应用权限")
        }
    }

    fun request(a:Activity,step:Step){
        val pkg=Uri.parse("package:"+a.packageName)
        if(step==Step.NOTIFICATIONS && Build.VERSION.SDK_INT>=33){
            val permission=android.Manifest.permission.POST_NOTIFICATIONS
            if(a.checkSelfPermission(permission)!=PackageManager.PERMISSION_GRANTED &&
                (!Options(a).askedNotifications || a.shouldShowRequestPermissionRationale(permission))){
                a.requestPermissions(arrayOf(permission),NOTIFICATION_REQUEST)
                return
            }
        }
        open(a,when(step){
            Step.NOTIFICATIONS->Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,a.packageName)
            Step.EXACT->Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,pkg)
            Step.FULL_SCREEN->Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,pkg)
            Step.CHANNEL_SETTINGS->Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,a.packageName).putExtra(Settings.EXTRA_CHANNEL_ID,CHANNEL)
            Step.OVERLAY->Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,pkg)
            Step.APP_INFO->Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,pkg)
        })
    }

    fun compatibility(a:Activity){
        val enabled=Settings.canDrawOverlays(a)
        val state=if(enabled)"已开启" else "未开启"
        AlertDialog.Builder(a).setTitle("锁屏弹窗兼容 · "+state)
            .setMessage("先用「检查响铃权限」确认全屏通知可用。若锁屏仍只有声音，可允许「显示在其他应用上层」。\n\n系统授予这项权限后，应用只在锁屏或熄屏响铃时使用它，随全屏通知立即启动响铃页。不会解除屏幕锁。可随时在系统设置中撤销。")
            .setNegativeButton("返回",null)
            .setPositiveButton("前往系统设置"){_,_->
                request(a,Step.OVERLAY)
            }.show()
    }
}
