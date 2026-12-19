package local.lilja.clock.oss

import android.content.Context
import android.graphics.*
import android.view.View
import java.time.ZonedDateTime
import kotlin.math.*

class ClassicDial(c:Context,private val accent:Int):View(c) {
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    private var hour=0
    private var minute=0
    private var second=0

    fun update(t:ZonedDateTime){
        hour=t.hour;minute=t.minute;second=t.second
        contentDescription="经典表盘 "+t.hm()+":"+two(second)
        invalidate()
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        val scale=min(width,height)/208f
        canvas.save()
        canvas.translate(width/2f,height/2f)
        canvas.scale(scale,scale)
        pen.style=Paint.Style.FILL
        pen.color=paper
        canvas.drawCircle(0f,0f,101f,pen)
        pen.style=Paint.Style.STROKE
        pen.strokeWidth=2.5f;pen.color=accent
        canvas.drawCircle(0f,0f,98f,pen)
        pen.style=Paint.Style.FILL
        pen.strokeCap=Paint.Cap.ROUND
        pen.typeface=Typeface.DEFAULT_BOLD
        pen.textAlign=Paint.Align.CENTER
        pen.textSize=16f
        for(i in 0..59){
            val major=i%5==0
            pen.color=if(major)accent else Color.rgb(186,197,214)
            pen.strokeWidth=if(major)3f else 1.4f
            canvas.save()
            canvas.rotate(i*6f)
            canvas.drawLine(0f,-91f,0f,if(major)-84f else -88f,pen)
            canvas.restore()
            if(major){
                val angle=i*PI/30
                pen.color=ink
                canvas.drawText((if(i==0)12 else i/5).toString(),(70*sin(angle)).toFloat(),(-70*cos(angle)).toFloat()+5,pen)
            }
        }
        fun hand(angle:Float,length:Float,weight:Float,color:Int){
            canvas.save();canvas.rotate(angle)
            pen.color=color;pen.strokeWidth=weight
            canvas.drawLine(0f,if(weight<3)15f else 6f,0f,-length,pen)
            canvas.restore()
        }
        hand((hour%12)*30f+minute*.5f+second/120f,42f,7f,ink)
        hand(minute*6f+second*.1f,61f,4.5f,ink)
        hand(second*6f,79f,2f,accent)
        canvas.drawCircle(0f,0f,5.5f,pen)
        pen.color=paper;canvas.drawCircle(0f,0f,2f,pen)
        canvas.restore()
    }
}
