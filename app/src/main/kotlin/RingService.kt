package local.lilja.clock.oss

import android.app.*
import android.content.*
import android.media.*
import android.os.*
import android.view.Surface
import android.util.Log

class RingService:Service(){
    companion object {
        var current:RingService?=null
            private set
        const val STOP="local.lilja.STOP"
        const val LATER="local.lilja.LATER"
    }
    var alarm:Alarm?=null
        private set
    var item:Item?=null
        private set
    private var player:MediaPlayer?=null
    private val starting by lazy {
        getSystemService(PowerManager::class.java)!!
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Lilja:AlarmStart")
            .apply {setReferenceCounted(false)}
    }
    private fun releaseStartup(){
        if(starting.isHeld)starting.release()
    }
    var display:Surface?=null
        set(value){field=value;player?.setSurface(value)}
    var sized:((Int,Int)->Unit)?=null
    var page:RingActivity?=null
    private val handler=Handler(Looper.getMainLooper())
    override fun onBind(intent:Intent):IBinder?=null

    private fun pageIntent()=Intent(this,RingActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    fun showPage(from:Context){
        if(alarm==null)return
        try {
            from.startActivity(pageIntent())
        } catch (_:SecurityException){
            Log.w("Lilja","RING screen restricted, notification controls available")
        }
    }

    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action==STOP || intent?.action==LATER){
            if(alarm?.id==intent.getIntExtra("id",-1))finishRing(intent.action==LATER)
            if(alarm==null)stopSelf()
            return START_NOT_STICKY
        }
        val a=Alarms(this).get(intent?.getIntExtra("id",-1)?:-1)?:run {stopSelf();return START_NOT_STICKY}
        handler.removeCallbacksAndMessages(null)
        // AlarmManager 唤醒广播后，覆盖从服务启动到播放器接管唤醒锁的间隔。
        starting.acquire(10000L)
        player?.release();player=null
        current=this
        alarm=a
        val locked=RingAccess.locked(this)
        val lib=Library(this)
        item=lib.forPlayback(a.media)
        val immutable=PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open=PendingIntent.getActivity(this,a.id,pageIntent(),immutable)
        val channel=RingAccess.channel(this)
        fun action(type:String,title:String)=Notification.Action.Builder(null as android.graphics.drawable.Icon?,title,
            PendingIntent.getService(this,a.id,Intent(this,RingService::class.java).setAction(type).putExtra("id",a.id),immutable)).build()
        @Suppress("DEPRECATION")
        val note=Notification.Builder(this,channel.id).setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setPriority(Notification.PRIORITY_MAX)
            .setContentTitle(a.label).setContentText("闹钟响了 · 点按进入全屏").setOngoing(true)
            .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC)
            .setFullScreenIntent(open,true).setContentIntent(open)
            .addAction(action(STOP,"停止")).addAction(action(LATER,"贪睡 5 分钟"))
        if(Build.VERSION.SDK_INT>=31)note.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        startForeground(71,note.build())
        Log.i("Lilja","RING start locked="+locked+" importance="+channel.importance)
        // 部分系统会在熄屏后很快冻结未出声的进程，唤醒和播放都不依赖延时任务。
        val assist=locked && Build.VERSION.SDK_INT>=29 && RingAccess.canAssist(this)
        if(Build.VERSION.SDK_INT<29 || MainActivity.visible || page?.inFront==true || assist)showPage(this)
        Log.i("Lilja","RING lock assist="+assist)
        val video=item?.takeIf {it.kind=="video"}
        play(video ?: lib.forPlayback(a.sound)?.takeIf {it.kind=="audio"})
        handler.postDelayed({finishRing(false)},15*60000L)
        return START_NOT_STICKY
    }
    private fun play(media:Item?){
        player?.release()
        val p=MediaPlayer()
        player=p
        val gain=Options(this).volume/100f
        fun fail(){
            if(p!==player)return
            if(media!=null){notice("素材无法播放，改用内置铃声");play(null)}
            else {releaseStartup();Log.e("Lilja","Built-in chime unavailable")}
        }
        try {
            p.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK)
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            if(media!=null && media.key.isEmpty())p.setDataSource(Library(this).file(media).path)
            else resources.openRawResourceFd(resources.getIdentifier(media?.key?:"chime","raw",packageName)).use {
                p.setDataSource(it.fileDescriptor,it.startOffset,it.length)
            }
            p.setSurface(display)
            p.isLooping=true
            p.setVolume(gain,gain)
            p.setOnErrorListener {_,_,_->fail();true}
            p.setOnVideoSizeChangedListener {_,w,h->sized?.invoke(w,h)}
            p.setOnPreparedListener {
                if(it===player){
                    it.start()
                    releaseStartup()
                    Log.i("Lilja","RING playing="+it.isPlaying+" kind="+(media?.kind?:"chime")+" visual="+(item?.kind?:"default"))
                }
            }
            p.prepareAsync()
        } catch (_:Exception){fail()}
    }
    fun videoSize()=Pair(player?.videoWidth?:0,player?.videoHeight?:0)
    fun finishRing(later:Boolean){
        val a=alarm?:return
        if(later && !Alarms(this).allowed()){notice("贪睡需要精确闹钟权限");return}
        alarm=null
        handler.removeCallbacksAndMessages(null)
        releaseStartup()
        if(later)Alarms(this).snooze(a)
        else if(a.id==999999)Alarms(this).remove(a)
        player?.release();player=null
        page?.finishAndRemoveTask()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onDestroy(){
        handler.removeCallbacksAndMessages(null)
        releaseStartup()
        player?.release();player=null
        page?.let {if(!it.isFinishing)it.finishAndRemoveTask()}
        page=null
        if(current===this)current=null
        super.onDestroy()
    }
}
