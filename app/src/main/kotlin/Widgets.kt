package local.lilja.clock.oss

import android.app.*
import android.content.Context
import android.graphics.*
import android.graphics.drawable.*
import android.view.*
import android.widget.*

const val FILL=ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP=ViewGroup.LayoutParams.WRAP_CONTENT
val ink=Color.parseColor("#283351")
val muted=Color.parseColor("#64708B")
val rose=Color.parseColor("#DF477F")
val sky=Color.parseColor("#367CBF")
val paper=Color.WHITE

fun Context.dp(v:Int)=(resources.displayMetrics.density*v+0.5f).toInt()
fun Context.shape(color:Int,r:Int=18)=GradientDrawable().also {it.setColor(color);it.cornerRadius=dp(r).toFloat()}
fun View.pad(x:Int,y:Int=x)=setPadding(context.dp(x),context.dp(y),context.dp(x),context.dp(y))
fun Context.stack(row:Boolean=false)=LinearLayout(this).apply {
    orientation=if(row)LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
    gravity=if(row)Gravity.CENTER_VERTICAL else Gravity.CENTER_HORIZONTAL
}
fun LinearLayout.put(child:View,w:Int=WRAP,h:Int=WRAP,weight:Float=0f,gap:Int=0){
    addView(child,LinearLayout.LayoutParams(if(w>0)context.dp(w) else w,if(h>0)context.dp(h) else h,weight).apply {
        if(orientation==LinearLayout.HORIZONTAL)marginStart=context.dp(gap) else topMargin=context.dp(gap)
    })
}
fun Context.label(s:String,size:Int=15,color:Int=ink,bold:Boolean=false)=TextView(this).apply {
    text=s;textSize=size.toFloat();setTextColor(color);includeFontPadding=false
    if(bold)typeface=Typeface.create("sans-serif-medium",Typeface.BOLD)
    gravity=Gravity.CENTER_VERTICAL
}
fun View.tap(action:()->Unit){
    isFocusable=true
    foreground=RippleDrawable(android.content.res.ColorStateList.valueOf(0x24a45a88),null,context.shape(paper))
    setOnClickListener {action()}
}
fun Context.pill(s:String,solid:Boolean=false,tint:Int=rose,action:()->Unit)=label(s,14,if(solid)paper else tint,true).apply {
    gravity=Gravity.CENTER
    pad(14,8);minHeight=dp(42)
    background=shape(if(solid)tint else paper,30)
    elevation=dp(2).toFloat()
    tap(action)
}
fun Context.picture(crop:Boolean=false)=ImageView(this).apply {
    scaleType=if(crop)ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
}
fun Context.stickerButton(s:String,icon:ImageView,tint:Int=ink,solid:Boolean=false,action:()->Unit)=stack(true).apply {
    gravity=Gravity.CENTER
    pad(8,4);minimumHeight=dp(42)
    background=shape(if(solid)tint else paper,30)
    elevation=dp(2).toFloat()
    contentDescription=s
    icon.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
    put(icon,31,31)
    put(label(s,14,if(solid)paper else tint,true),WRAP,WRAP,0f,4)
    tap(action)
}
fun Context.dialSwitch(selected:Boolean,tint:Int,choose:(Boolean)->Unit)=stack(true).apply {
    background=shape(paper,24);pad(3);elevation=dp(2).toFloat()
    listOf("数字","经典").forEachIndexed {i,name->
        val classic=i==1
        put(label(name,13,if(selected==classic)paper else ink,true).apply {
            gravity=Gravity.CENTER;isSelected=selected==classic
            if(isSelected)background=shape(tint,22)
            tap {if(selected!=classic)choose(classic)}
        },54,36)
    }
}
fun Context.card()=stack(true).apply {
    background=shape(paper,20);pad(12,12);elevation=dp(2).toFloat()
}
fun Context.toggle(title:String,on:Boolean,change:(Boolean)->Unit)=Switch(this).apply {
    contentDescription=title;isChecked=on;minHeight=dp(46)
    setOnCheckedChangeListener {_,enabled->change(enabled)}
}
fun Activity.sheet(title:String,body:LinearLayout.()->Unit):Dialog {
    val dialog=Dialog(this)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val content=stack().apply {
        pad(18)
        put(stack(true).apply {
            put(label(title,21,ink,true),0,WRAP,1f)
            put(pill("关闭"){dialog.dismiss()})
        },FILL)
        body()
    }
    dialog.setContentView(ScrollView(this).apply { addView(content) })
    dialog.window?.apply {
        setBackgroundDrawable(shape(Color.rgb(247,248,255),24))
        setGravity(Gravity.BOTTOM)
        setLayout(minOf(dp(520),resources.displayMetrics.widthPixels),WRAP)
        attributes=attributes.apply {dimAmount=.32f}
    }
    dialog.show()
    content.translationY=dp(36).toFloat()
    content.animate().translationY(0f).setDuration(220).start()
    return dialog
}
fun Context.notice(message:String)=Toast.makeText(this,message,Toast.LENGTH_SHORT).show()
