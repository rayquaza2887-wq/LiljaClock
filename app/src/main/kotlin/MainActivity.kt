package local.lilja.clock.oss

import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import java.time.LocalDate

class MainActivity:Activity(){
    companion object { var visible=false }
    private val clock by lazy { Clock(this) }
    private val alarms by lazy { Alarms(this) }
    private val lib by lazy { Library(this) }
    private val options by lazy { Options(this) }
    private val calendar by lazy { CalendarData(this) }
    private val handler=Handler(Looper.getMainLooper())
    private val tint get()=if(options.blue)sky else rose
    private val widthDp get()=resources.configuration.screenWidthDp
    private val wide get()=widthDp>=720
    private lateinit var status:TextView
    private lateinit var digits:TextView
    private lateinit var seconds:TextView
    private lateinit var today:TextView
    private lateinit var almanac:TextView
    private lateinit var next:TextView
    private lateinit var stopRinging:View
    private lateinit var calendarIcon:ImageView
    private lateinit var artView:ImageView
    private var currentArt:Item?=null
    private var changeAt=0L
    private var hands:ClassicDial?=null
    private lateinit var cards:LinearLayout
    private var lastFace:String?=null
    private var date:LocalDate?=null
    private lateinit var info:Today
    private var entries=listOf<Alarm>()
    private var attempted=false
    private var refreshing=false
    private var guide:PermissionGuide?=null
    private var restoreGuide=false
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        alarms.seed()
        buildHome()
        widgetIntent(intent)
        restoreGuide=state?.getBoolean("permissionGuideOpen")==true
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        widgetIntent(intent)
    }
    private fun widgetIntent(intent:Intent){
        if(intent.action=="local.lilja.CALENDAR"){
            intent.action=Intent.ACTION_MAIN
            val day=intent.getLongExtra("day",clock.now().beijing().toLocalDate().toEpochDay())
            val initial=if(day in -25567L..47846L)LocalDate.ofEpochDay(day) else clock.now().beijing().toLocalDate()
            showCalendar(clock,calendar,alarms,tint,initial)
        }
    }
    private fun sticker(key:String)=picture().also {lib.image(it,lib.face(key),110)}
    private fun setBackgroundPicture(picture:Item?,fade:Boolean){
        currentArt=picture
        changeAt=SystemClock.elapsedRealtime()+15000
        artView.animate().cancel()
        lib.image(artView,picture,1500)
        if(fade){
            artView.alpha=.22f
            artView.animate().alpha(1f).setDuration(520).start()
        }
    }
    private fun rotateBackground(){
        val pics=lib.backgrounds()
        if(pics.size>1)setBackgroundPicture(pics[(pics.indexOf(currentArt)+1)%pics.size],true)
        else changeAt=SystemClock.elapsedRealtime()+15000
    }
    private fun buildHome(){
        date=null
        lastFace=null
        val root=FrameLayout(this)
        val pattern=picture(true)
        lib.image(pattern,lib.styles.find {it.key==if(options.blue)"mint" else "blush"},1400)
        pattern.alpha=.56f
        root.addView(pattern,FrameLayout.LayoutParams(FILL,FILL))
        val page=stack().apply {pad(if(wide)24 else 14,12)}
        status=label("",if(wide)13 else 11,muted)
        page.put(stack(true).apply {
            val logo=picture().apply {setImageDrawable(applicationInfo.loadIcon(packageManager))}
            put(logo,40,40)
            put(stack().apply {
                put(label("莉莉娅时钟",19,ink,true),FILL)
                put(status,FILL,WRAP,0f,2)
            },0,WRAP,1f,8)
            put(stickerButton("素材",sticker("09")){drawer()})
            put(stickerButton("设置",sticker("17")){settings()},WRAP,WRAP,0f,7)
        },FILL)
        val heroH=if(wide)(resources.configuration.screenHeightDp*.48).toInt().coerceIn(if(options.classic)300 else 230,370) else 350
        val hero=FrameLayout(this).apply {
            background=shape(paper,26);clipToOutline=true;elevation=dp(3).toFloat()
        }
        artView=picture(true)
        setBackgroundPicture(currentArt?.takeIf {it in lib.backgrounds()}?:lib.background(options.art),false)
        hero.addView(artView,FrameLayout.LayoutParams(if(wide)dp((widthDp*.57).toInt()) else FILL,FILL,Gravity.END))
        val veil=View(this).apply {
            background=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                if(wide)intArrayOf(paper,paper,0xeaffffff.toInt(),0x00ffffff,0x00ffffff)
                else intArrayOf(0xfeffffff.toInt(),0xc9ffffff.toInt(),0x20ffffff))
        }
        hero.addView(veil,FrameLayout.LayoutParams(FILL,FILL))
        val font=if(wide)minOf(widthDp/10,heroH/3) else (widthDp/7).coerceIn(39,64)
        digits=label("",font,ink,true).apply {letterSpacing=-.045f}
        seconds=label("",font/2,tint,true)
        today=label("",if(wide)19 else 16,ink,true).apply {
            tap {showCalendar(clock,calendar,alarms,tint)}
        }
        almanac=label("",if(wide)15 else 13,muted)
        next=label("",14,tint,true).apply {background=shape(if(options.blue)0xffe4f4ff.toInt() else 0xffffe8ef.toInt(),26);pad(14,9)}
        next.tap {RingService.current?.takeIf {it.alarm!=null}?.showPage(this) ?: edit()}
        calendarIcon=picture()
        hands=if(options.classic)ClassicDial(this,tint) else null
        val dial=stack().apply {
            gravity=Gravity.START or Gravity.CENTER_VERTICAL
            pad(if(wide)30 else 16,14)
            put(stack(true).apply {
                put(today)
                put(stickerButton("日历",calendarIcon,tint){showCalendar(clock,calendar,alarms,tint)}.apply {
                    contentDescription="打开日历"
                },WRAP,WRAP,0f,10)
            })
            val analog=hands
            if(analog!=null){
                val side=if(wide)heroH-150 else 152
                put(analog,side,side,0f,4)
            }else put(stack(true).apply {
                gravity=Gravity.BOTTOM
                put(digits)
                put(seconds.apply {setPadding(0,0,0,dp(font/10))},WRAP,WRAP,0f,6)
            })
            put(almanac)
            put(next,WRAP,WRAP,0f,if(options.classic)8 else 14)
        }
        hero.addView(dial,FrameLayout.LayoutParams(FILL,if(wide)FILL else WRAP,Gravity.TOP))
        val controls=stack(true).apply {
            if(lib.backgrounds().size>1)put(pill("换图",false,ink){rotateBackground()})
            put(dialSwitch(options.classic,tint){options.classic=it;buildHome()},WRAP,WRAP,0f,8)
        }
        hero.addView(controls,FrameLayout.LayoutParams(WRAP,WRAP,Gravity.BOTTOM or Gravity.END).apply {
            marginEnd=dp(12);bottomMargin=dp(12)
        })
        page.put(hero,FILL,heroH,0f,14)
        page.put(stack(true).apply {
            put(label("我的闹钟",20,ink,true),0,WRAP,1f)
            put(stickerButton("10 秒试响",sticker("18"),tint){testAlarm()})
            put(stickerButton("添加",sticker("14"),tint,true){edit()},WRAP,WRAP,0f,8)
        },FILL,WRAP,0f,16)
        cards=stack()
        page.put(cards,FILL)
        root.addView(ScrollView(this).apply {isFillViewport=true;addView(page)},FrameLayout.LayoutParams(FILL,FILL))
        stopRinging=pill("停止正在响的闹钟",true){
            RingService.current?.finishRing(false)
            refreshCards()
        }.apply {visibility=View.GONE}
        root.addView(stopRinging,FrameLayout.LayoutParams(FILL,dp(58),Gravity.BOTTOM).apply {
            setMargins(dp(14),0,dp(14),dp(14))
        })
        setContentView(root)
        applyScreen()
        refreshCards()
    }
    private fun applyScreen(){
        if(options.awake)window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    private fun refreshCards(){
        entries=alarms.list()
        cards.removeAllViews()
        val media=lib.items().associateBy {it.id}
        val cols=when {widthDp>=930->3;wide->2;else->1}
        entries.chunked(cols).forEach {group->
            val row=stack(true)
            for((i,a) in group.withIndex()){
                val card=card().apply {
                    val icon=picture()
                    lib.image(icon,lib.face(when(a.hour){in 5..10->"09";in 11..17->"07";else->"05"}),180,false)
                    put(icon,50,54)
                    put(stack().apply {
                        put(label(a.time(),29,ink,true),FILL)
                        put(label(a.label,14,ink,true).apply {maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END},FILL)
                        put(label(if(a.snooze>0)"等待响铃 "+a.snooze.beijing().hm() else a.repeats(),12,muted),FILL,WRAP,0f,3)
                        val visual=media[a.media]
                        val song=if(visual?.kind=="video")"视频原声" else lib.forPlayback(a.sound)?.name?:"晨星铃音"
                        put(label((visual?.let{it.name+"  ·  "}?:"")+"♫  "+song,12,muted).apply {
                            maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END
                        },FILL,WRAP,0f,3)
                    },0,WRAP,1f,8)
                    put(toggle(a.label,a.enabled){ on->
                        if(on && !ready())refreshCards()
                        else if(a.id==999999 && !on){alarms.remove(a);refreshCards()}
                        else {alarms.save(a.copy(enabled=on,snooze=0));refreshCards()}
                    })
                    if(a.id!=999999)tap {edit(a)}
                }
                row.put(card,0,WRAP,1f,if(i==0)0 else 12)
            }
            repeat(cols-group.size){row.put(Space(this),0,1,1f,12)}
            cards.put(row,FILL,WRAP,0f,12)
        }
        if(entries.isEmpty())cards.put(label("还没有闹钟，点「添加」设置时间",15,muted),WRAP,WRAP,0f,24)
        tick()
    }
    private fun tick(){
        val now=clock.now()
        val t=now.beijing()
        val online=clock.online()
        if(online && !attempted && !refreshing){
            attempted=true;refreshing=true
            Thread {
                clock.sync()
                runOnUiThread {alarms.list().filter{it.enabled}.forEach(alarms::register);Agenda(applicationContext).refresh()}
                calendar.refresh(t.year)
                runOnUiThread {refreshing=false;date=null;CalendarTile.refresh(applicationContext)}
            }.start()
        }
        if(!online)attempted=false
        status.text=(if(online)"在线" else "离线")+"  ·  "+clock.status
        digits.text=t.hm()
        seconds.text=":"+two(t.second)
        hands?.update(t)
        if(options.rotateArt && SystemClock.elapsedRealtime()>=changeAt)rotateBackground()
        if(date!=t.toLocalDate()){
            date=t.toLocalDate()
            info=calendar.day(t.toLocalDate())
            today.text=t.monthValue.toString()+"月"+t.dayOfMonth+"日    星期"+"一二三四五六日"[t.dayOfWeek.value-1]
            almanac.text=listOf(info.lunar,info.term,info.mark).filter{it.isNotEmpty()}.joinToString("  ·  ")
        }
        val due=entries.filter{it.enabled}.minOfOrNull{it.next(now)}
        val ringing=RingService.current?.alarm!=null
        stopRinging.visibility=if(ringing)View.VISIBLE else View.GONE
        next.text=when {
            ringing->"♫  正在响铃 · 返回全屏"
            !alarms.allowed()->"需要精确闹钟权限"
            due==null->"＋  暂无已开启的闹钟"
            else->{
                val n=due.beijing()
                val day=when(n.toLocalDate()){date->"今天";date?.plusDays(1)->"明天";else->"周"+"一二三四五六日"[n.dayOfWeek.value-1]}
                "♫  下次闹钟   "+day+" "+n.hm()
            }
        }
        val mood=lib.mood(t,info.free,ringing || (due!=null && due-now<60000),options.auto)
        if(lastFace!=mood?.id){lib.image(calendarIcon,mood,110);lastFace=mood?.id}
    }
    private val pulse=object:Runnable {
        override fun run(){
            if(entries!=alarms.list())refreshCards() else tick()
            handler.postDelayed(this,1000-clock.now()%1000)
        }
    }
    override fun onResume(){
        super.onResume()
        visible=true
        val ring=RingService.current
        if(ring?.alarm!=null){
            stopRinging.visibility=View.VISIBLE
            ring.showPage(this)
        }else if(restoreGuide || !options.guideShown){
            showPermissionGuide()
        }else{
            guide?.refresh()
        }
        Agenda(this).refresh()
        handler.post(pulse)
    }
    override fun onPause(){visible=false;handler.removeCallbacks(pulse);super.onPause()}
    override fun onSaveInstanceState(outState:Bundle){
        outState.putBoolean("permissionGuideOpen",guide?.dialog?.isShowing==true)
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy(){
        guide?.dialog?.dismiss()
        guide=null
        super.onDestroy()
    }
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==RingAccess.NOTIFICATION_REQUEST){
            if(grantResults.isNotEmpty())options.askedNotifications=true
            guide?.refresh()
        }
    }
    private fun showPermissionGuide(){
        restoreGuide=false
        if(guide?.dialog?.isShowing==true){guide?.refresh();return}
        val panel=PermissionGuide(this,alarms,tint){testAlarm()}
        guide=panel
        panel.dialog.setOnDismissListener {if(guide===panel)guide=null}
        panel.refresh()
        options.guideShown=true
    }
    private fun ready():Boolean {
        val status=RingAccess.status(this,alarms.allowed())
        if(status.required!=null){showPermissionGuide();return false}
        if(!status.highPriority)notice("闹钟通知优先级较低，锁屏可能不弹出。请在设置里检查响铃权限")
        return true
    }
    private fun testAlarm(media:String="",sound:String=""){
        if(!ready())return
        val now=clock.now()
        val t=(now+10000).beijing()
        alarms.save(Alarm(999999,"试响",t.hour,t.minute,0,true,media,now+10000,sound))
        refreshCards()
        notice("已交给系统，10 秒后响铃")
    }
    private fun edit(existing:Alarm?=null,chosen:Item?=null){
        val a=existing?:Alarm((entries.filter{it.id!=999999}.maxOfOrNull{it.id}?:0)+1,"新闹钟",7,30,enabled=true)
        var hour=a.hour
        var minute=a.minute
        var mask=a.days
        val visuals=lib.items().filter {it.kind!="audio"}
        val tones=lib.tones()
        lateinit var dialog:Dialog
        dialog=sheet(if(existing==null)"添加闹钟" else "编辑闹钟"){
            val name=EditText(this@MainActivity).apply {setText(a.label);setSingleLine();filters=arrayOf(android.text.InputFilter.LengthFilter(28));hint="闹钟名称"}
            put(name,FILL,WRAP,0f,14)
            val timeButton=pill(a.time(),false,tint){}.apply {textSize=30f}
            timeButton.tap {
                TimePickerDialog(this@MainActivity,{_,h,m->hour=h;minute=m;timeButton.text=two(h)+":"+two(m)},hour,minute,true).show()
            }
            put(timeButton,FILL,WRAP,0f,12)
            put(label("重复日 · 留空只响一次",14,muted),FILL,WRAP,0f,16)
            put(stack(true).apply {
                "一二三四五六日".forEachIndexed { i,ch->
                    val bit=1 shl i
                    val button=ToggleButton(this@MainActivity).apply {
                        textOn=ch.toString();textOff=ch.toString();pad(0)
                        isChecked=mask and bit!=0
                        setOnCheckedChangeListener {_,yes->mask=if(yes)mask or bit else mask and bit.inv()}
                    }
                    put(button,0,48,1f)
                }
            },FILL)
            fun selector(title:String,default:String,items:List<Item>,initial:String):Spinner {
                val picker=Spinner(this@MainActivity).apply {
                    contentDescription=title
                    adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,
                        listOf(default)+items.map{if(it.kind=="video")"视频 · "+it.name else it.name})
                    setSelection(items.indexOfFirst {it.id==initial}+1)
                }
                put(stack(true).apply {
                    put(label(title,14,muted,true),50)
                    put(picker,0,48,1f)
                },FILL)
                return picker
            }
            val art=selector("画面","默认背景",visuals,chosen?.takeIf {it.kind!="audio"}?.id?:a.media)
            val sound=selector("铃声","晨星铃音",tones,chosen?.takeIf {it.kind=="audio"}?.id?:a.sound)
            val hint=label("",12,muted)
            put(hint,FILL)
            fun visual()=visuals.getOrNull(art.selectedItemPosition-1)
            fun tone()=tones.getOrNull(sound.selectedItemPosition-1)?.id.orEmpty()
            fun explain(){
                val video=visual()?.kind=="video"
                sound.isEnabled=!video
                hint.text=if(video)"视频播放原声，换回图片后恢复所选铃声" else "图片和铃声可分开选，更多音频可从素材导入"
            }
            art.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
                override fun onItemSelected(p:AdapterView<*>,v:View?,pos:Int,id:Long)=explain()
                override fun onNothingSelected(p:AdapterView<*>)=explain()
            }
            explain()
            put(stack(true).apply {
                if(existing!=null)put(pill("删除"){alarms.remove(a);dialog.dismiss();refreshCards()})
                put(pill("试响"){testAlarm(visual()?.id.orEmpty(),tone());dialog.dismiss()},WRAP,WRAP,0f,8)
                put(pill("保存并开启",true,tint){
                    if(ready()){
                        alarms.save(Alarm(a.id,name.text.toString().trim().ifEmpty{"闹钟"},hour,minute,mask,true,
                            media=visual()?.id.orEmpty(),sound=tone()))
                        dialog.dismiss();refreshCards()
                    }
                },0,WRAP,1f,8)
            },FILL,WRAP,0f,14)
        }
    }
    private fun settings(){
        sheet("时钟设置"){
            put(stickerButton("桌面小组件",sticker("02"),tint){desktopCards(tint)},FILL,WRAP,0f,14)
            val level=label("播放音量  "+options.volume+"% · 相对系统闹钟音量")
            put(level,FILL,WRAP,0f,24)
            put(SeekBar(this@MainActivity).apply {
                max=100;progress=options.volume
                setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                    override fun onProgressChanged(v:SeekBar,p:Int,user:Boolean){
                        options.volume=p;level.text="播放音量  "+p+"% · 相对系统闹钟音量"
                    }
                    override fun onStartTrackingTouch(v:SeekBar){}
                    override fun onStopTrackingTouch(v:SeekBar){}
                })
            },FILL,50)
            fun setting(title:String,on:Boolean,change:(Boolean)->Unit){
                put(stack(true).apply {
                    put(label(title,16),0,WRAP,1f);put(toggle(title,on,change))
                },FILL)
            }
            setting("屏幕常亮",options.awake){options.awake=it;applyScreen()}
            setting("锁屏显示日程时间和标题",options.showSchedule){Agenda(this@MainActivity).setLockVisibility(it)}
            setting("按时间切换日历按钮表情",options.auto){options.auto=it;tick()}
            setting("浅蓝主题",options.blue){options.blue=it;buildHome();CalendarTile.refresh(applicationContext)}
            setting("背景轮播 · 每 15 秒",options.rotateArt){
                options.rotateArt=it
                if(!it)options.art=currentArt?.id.orEmpty()
                changeAt=SystemClock.elapsedRealtime()+15000
            }
            put(label("表盘背景",16,ink,true),FILL,WRAP,0f,14)
            val pics=lib.backgrounds()
            put(HorizontalScrollView(this@MainActivity).apply {
                addView(stack(true).apply {
                    pics.forEach {entry->
                        val thumb=picture(true)
                        lib.image(thumb,entry,220,false)
                        thumb.tap { options.art=entry.id;setBackgroundPicture(entry,true) }
                        put(thumb,84,84,0f,8)
                    }
                })
            },FILL,WRAP,0f,12)
            put(pill("检查响铃权限"){showPermissionGuide()},FILL,WRAP,0f,16)
            if(Build.VERSION.SDK_INT>=29)put(pill("锁屏弹窗兼容（可选）"){
                RingAccess.compatibility(this@MainActivity)
            },FILL,WRAP,0f,10)
        }
    }
    private fun confirmPurge(selection:List<Item>,drawer:Dialog){
        val title=if(selection.size==1)"彻底删除「"+selection.single().name+"」？"
            else "清空回收站中的 "+selection.size+" 项素材？"
        val message=buildList {
            if(selection.any {it.key.isEmpty()})add("将删除应用内的导入副本并释放空间，设备原文件不受影响。")
            if(selection.any {it.key.isNotEmpty()})add("内置图片会从本机素材库永久移除，安装包大小不变。")
            add("此操作无法撤销。")
        }.joinToString("\n")
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("取消",null)
            .setPositiveButton("彻底删除"){_,_->
                val result=try {
                    val count=lib.purge(selection)
                    if(count==selection.size)"已彻底删除 "+count+" 项"
                    else "已删除 "+count+" 项，未删除的素材请检查后重试"
                }catch(_:java.io.IOException){"存储写入失败，请重新打开回收站核对结果"}
                drawer.dismiss()
                drawer(true)
                notice(result)
            }.show()
    }
    @Suppress("DEPRECATION")
    private fun drawer(recycled:Boolean=false){
        lateinit var drawer:Dialog
        drawer=sheet(if(recycled)"素材回收站" else "素材抽屉"){
            if(!recycled)put(stickerButton("导入视频、音频或图片",sticker("06"),tint,true){
                val pick=Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                    .putExtra(Intent.EXTRA_MIME_TYPES,arrayOf("image/*","video/*","audio/*"))
                if(pick.resolveActivity(packageManager)!=null){drawer.dismiss();startActivityForResult(pick,17)}
                else notice("设备缺少系统文件选择器")
            },FILL,WRAP,0f,12)
            val items=lib.items(recycled)
            put(stack(true).apply {
                put(pill(if(recycled)"返回素材" else "回收站 ("+lib.items(true).size+")",false,muted){
                    drawer.dismiss();drawer(!recycled)
                },0,WRAP,1f)
                if(recycled && items.size>1)put(pill("清空回收站",false,rose){
                    confirmPurge(items,drawer)
                },WRAP,WRAP,0f,10)
            },FILL,WRAP,0f,10)
            if(items.isEmpty())put(label(if(recycled)"回收站为空" else "还没有素材",14,muted),FILL,WRAP,0f,16)
            for(item in items){
                fun recycle(toTrash:Boolean){
                    if(toTrash){
                        alarms.unbind(item)
                        if(options.art==item.id || (item.key.isNotEmpty() && options.art==item.key))options.art=""
                    }
                    lib.setTrashed(item,toTrash)
                    drawer.dismiss()
                    buildHome()
                    drawer(recycled)
                }
                put(card().apply {
                    if(item.kind=="image"){
                        val thumb=picture(true)
                        lib.image(thumb,item,108,false);put(thumb,42,42)
                    }
                    put(label(item.name,14,ink,true).apply {maxLines=2},0,WRAP,1f,6)
                    if(recycled){
                        put(pill("恢复",false,tint){recycle(false)}.apply {pad(8,6)})
                        put(pill("彻底删除",false,rose){confirmPurge(listOf(item),drawer)}.apply {
                            pad(8,6)
                        },WRAP,WRAP,0f,6)
                        return@apply
                    }
                    put(pill("预览",false,sky){preview(item)}.apply {pad(7,6)})
                    put(pill("绑定",false,tint){
                        val targets=entries.filter {it.id!=999999}
                        AlertDialog.Builder(this@MainActivity).setTitle("选择闹钟").setItems((targets.map {it.time()+"  "+it.label}+"添加闹钟").toTypedArray()){_,i->
                            drawer.dismiss()
                            val a=targets.getOrNull(i)
                            if(a==null)edit(null,item)
                            else if(item.kind=="audio" && lib.forPlayback(a.media)?.kind=="video"){
                                edit(a,item)
                                notice("视频使用原声，请选图片或默认背景来启用铃声")
                            } else {
                                alarms.save(if(item.kind=="audio")a.copy(sound=item.id) else a.copy(media=item.id))
                                refreshCards();notice("已绑定到 "+a.label)
                            }
                        }.show()
                    }.apply {pad(7,6)},WRAP,WRAP,0f,5)
                    put(pill("删除",false,rose){
                        val note=when(item.kind){
                            "image"->"将退出背景轮播，使用它的闹钟改为默认背景，铃声保留。"
                            "audio"->"使用它的闹钟将改用晨星铃音，画面保留。"
                            else->"使用它的闹钟将改用默认背景和原先选定的铃声。"
                        }
                        AlertDialog.Builder(this@MainActivity).setTitle("将「"+item.name+"」移到回收站？")
                            .setMessage(note+"设备原文件不会被删除。")
                            .setNegativeButton("取消",null).setPositiveButton("移入回收站"){_,_->recycle(true)}.show()
                    }.apply {pad(7,6)},WRAP,WRAP,0f,5)
                },FILL,WRAP,0f,10)
            }
        }
    }
    private fun preview(item:Item){
        var video:VideoView?=null
        sheet(item.name){
            if(item.kind=="image"){
                val image=picture();lib.image(image,item);put(image,FILL,320,0f,10)
            } else {
                val player=VideoView(this@MainActivity)
                video=player
                put(player,FILL,if(item.kind=="audio")90 else 260,0f,10)
                player.setOnPreparedListener { it.isLooping=true;it.start() }
                player.setOnErrorListener {_,_,_->notice("系统无法解码此素材");true}
                player.setVideoPath(lib.file(item).path)
                put(pill("播放 / 暂停"){if(player.isPlaying)player.pause() else player.start()})
            }
        }.setOnDismissListener {video?.stopPlayback()}
    }
    @Deprecated("Platform picker")
    override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        if(request!=17 || result!=RESULT_OK)return
        val uri=data?.data?:return
        notice("正在复制到本机…")
        Thread {
            val imported=runCatching {lib.importFile(uri)}
            runOnUiThread {
                if(!isFinishing && !isDestroyed) {
                    if(imported.isSuccess)buildHome()
                    notice(if(imported.isSuccess)"已导入私有目录" else "导入失败，请选可播放的本地文件（最大 512 MB）")
                    drawer()
                }
            }
        }.start()
    }
}
