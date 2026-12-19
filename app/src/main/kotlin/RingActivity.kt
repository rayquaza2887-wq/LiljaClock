package local.lilja.clock.oss

import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.view.*
import android.widget.*
import android.os.Bundle

@Suppress("DEPRECATION")
class RingActivity:Activity(){
    private var bound:RingService?=null
    private var shown:Alarm?=null
    private var texture:TextureView?=null
    var inFront=false
        private set
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        wakeScreen()
        render()
    }
    private fun wakeScreen(){
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_FULLSCREEN)
        if(android.os.Build.VERSION.SDK_INT>=27){setShowWhenLocked(true);setTurnScreenOn(true)}
        else window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        wakeScreen()
        render()
    }
    override fun onResume(){
        super.onResume()
        if(bound?.alarm==null){finish();return}
        inFront=true
        wakeScreen()
        android.util.Log.i("Lilja","RING page resumed")
    }
    override fun onPause(){inFront=false;super.onPause()}
    private fun detach(){
        texture?.surfaceTextureListener=null
        texture=null
        bound?.takeIf {it.page===this}?.apply {
            page=null;sized=null
            val old=display;display=null;old?.release()
        }
        bound=null
        shown=null
    }
    private fun render(){
        val ring=RingService.current?:return finish()
        val a=ring.alarm?:return finish()
        if(bound===ring && shown===a)return
        detach()
        bound=ring
        shown=a
        ring.page=this
        val root=FrameLayout(this).apply {setBackgroundColor(ink)}
        val media=ring.item
        val lib=Library(this)
        val bg=picture(true)
        val art=lib.background(Options(this).art)
        lib.image(bg,if(media?.kind=="image")media else art,1600)
        root.addView(bg,FrameLayout.LayoutParams(FILL,FILL))
        if(media?.kind=="video"){
            val video=TextureView(this)
            texture=video
            ring.sized={w,h->
                if(w>0 && h>0 && video.width>0 && video.height>0){
                    val ratio=w.toFloat()*video.height/(h.toFloat()*video.width)
                    video.setTransform(Matrix().apply {
                        setScale(maxOf(1f,ratio),maxOf(1f,1/ratio),video.width/2f,video.height/2f)
                    })
                }
            }
            video.surfaceTextureListener=object:TextureView.SurfaceTextureListener {
                private var firstFrame=false
                override fun onSurfaceTextureAvailable(s:SurfaceTexture,w:Int,h:Int){
                    if(ring.page!==this@RingActivity || ring.alarm!==a)return
                    firstFrame=false
                    ring.display=Surface(s)
                    val size=ring.videoSize()
                    ring.sized?.invoke(size.first,size.second)
                }
                override fun onSurfaceTextureDestroyed(s:SurfaceTexture):Boolean{
                    if(ring.page!==this@RingActivity)return true
                    val old=ring.display;ring.display=null;old?.release();return true
                }
                override fun onSurfaceTextureSizeChanged(s:SurfaceTexture,w:Int,h:Int){
                    val size=ring.videoSize();ring.sized?.invoke(size.first,size.second)
                }
                override fun onSurfaceTextureUpdated(s:SurfaceTexture){
                    if(!firstFrame){
                        firstFrame=true
                        android.util.Log.i("Lilja","RING video frame displayed")
                    }
                }
            }
            root.addView(video,FrameLayout.LayoutParams(FILL,FILL))
        }
        val overlay=stack().apply {
            pad(18)
            background=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x99202A48.toInt(),0x00202A48,0xB0202A48.toInt()))
            put(label(Clock(this@RingActivity).now().beijing().hm(),52,paper,true))
            put(label(a.label,20,paper,true))
            if(media==null || media.kind=="audio"){
                val face=picture()
                lib.image(face,lib.face("14"))
                put(face,FILL,0,1f)
            }else put(Space(this@RingActivity),FILL,0,1f)
            put(stack(true).apply {
                put(pill("贪睡 5 分钟",false,ink){ring.finishRing(true)}.apply{textSize=18f},0,66,1f)
                put(pill("停止",true){ring.finishRing(false)}.apply{textSize=21f},0,66,1f,12)
            },FILL)
        }
        root.addView(overlay,FrameLayout.LayoutParams(FILL,FILL))
        setContentView(root)
    }
    override fun onBackPressed(){bound?.finishRing(false)}
    override fun onDestroy(){detach();super.onDestroy()}
}
