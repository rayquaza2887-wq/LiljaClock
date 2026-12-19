const $=s=>document.querySelector(s)
const [cat,book]=await Promise.all(['catalog','calendar'].map(n=>fetch('/'+n+'.json').then(r=>r.json())))
const img=(el,it)=>{if(it && el.getAttribute('src')!==it.id)el.src=it.id;el.hidden=!it}
const face=k=>cat.face.find(i=>i.key===k)||cat.face[0]
let files=cat.art.map(a=>({...a,kind:'image'}))
const trash=new Set()
const pictures=()=>files.filter(it=>it.kind==='image')
const breeze={name:'清风和弦',kind:'audio',id:'/breeze.wav'}
let art=files.find(i=>i.key==='wink')||files[0],rotate=true,deadline=Date.now()+15000
for(const icon of document.querySelectorAll('[data-face]'))img(icon,face(icon.dataset.face))
$('#ticks').innerHTML=Array.from({length:60},(_,i)=>{
 const angle=i*Math.PI/30,major=i%5===0
 const mark='<path transform="rotate('+i*6+')" d="M0 -91V-'+(major?84:88)+'" stroke="'+(major?'var(--main)':'#bac5d6')+'" stroke-width="'+(major?3:1.5)+'"/>'
 return mark+(major?'<text x="'+70*Math.sin(angle)+'" y="'+(-70*Math.cos(angle)+1)+'">'+(i/5||12)+'</text>':'')
}).join('')
function changeDial(classic){
 $('.hero').classList.toggle('classic',classic)
 $('#classic').setAttribute('aria-pressed',classic)
 $('#digital').setAttribute('aria-pressed',!classic)
}
$('#classic').onclick=()=>changeDial(true)
$('#digital').onclick=()=>changeDial(false)
function nextArt(){
 const choices=pictures()
 if(choices.length>1){
  art=choices[(choices.indexOf(art)+1)%choices.length]
  theme()
  if(!matchMedia('(prefers-reduced-motion: reduce)').matches)$('.art').animate([{opacity:.25},{opacity:1}],{duration:520})
 }
 deadline=Date.now()+15000
}
$('#changeArt').onclick=nextArt
let volume=.65,auto=true,blue=false,active=null
const audio=new Audio('/chime.wav')
audio.loop=true
const alarms=[
 {time:'07:30',title:'早安，制作人',days:31,on:true},
 {time:'13:30',title:'午休结束',days:127,on:false},
 {time:'22:30',title:'晚安时间',days:127,on:true}
]
const num=n=>String(n).padStart(2,'0')
const bj=()=>new Date(Date.now()+8*3600000)
const week='一二三四五六日'
const weekday=d=>(d.getUTCDay()+6)%7
function theme(){
 document.body.classList.toggle('blue',blue)
 const pattern=cat.style.find(i=>i.key===(blue?'mint':'blush'))
 if(pattern)document.body.style.setProperty('--pattern','url(/'+pattern.id+')')
 img($('.art'),art)
 $('#changeArt').disabled=pictures().length<2
 document.body.style.setProperty('--cover',art?'url("'+art.id+'")':'linear-gradient(#6082b1,#3c4972)')
}
function due(a,d){
 if(a.later && a.later>d)return a.later
 const time=new Date(d)
 time.setUTCHours(...a.time.split(':').map(Number),0,0)
 while(time<=d || (a.days&&!(a.days&1<<weekday(time))))time.setUTCDate(time.getUTCDate()+1)
 return time
}
const lunarIntl=new Intl.DateTimeFormat('zh-CN-u-ca-chinese',{month:'long',day:'numeric',timeZone:'UTC'})
function lunar(d){
 const m=d.getUTCMonth(),day=d.getUTCDate(),start=book.lunarStart[m],prev=day<start
 let month='正二三四五六七八九十冬腊'[(m+11-Number(prev))%12]+'月'
 let n=!prev?day-start+1:m?new Date(Date.UTC(book.year,m,0)).getUTCDate()-book.lunarStart[m-1]+1+day:day+12
 if(d.getUTCFullYear()!==book.year){
  const parts=Object.fromEntries(lunarIntl.formatToParts(d).map(p=>[p.type,p.value]))
  month=parts.month;n=Number(parts.day)
 }
 return month+({10:'初十',20:'二十',30:'三十'}[n]||'初十廿'[Math.floor(n/10)]+'一二三四五六七八九'[n%10-1])
}
function calendarDay(d){
 const key=num(d.getUTCMonth()+1)+num(d.getUTCDate())
 const local=d.getUTCFullYear()===book.year
 const off=local&&Object.keys(book.off).find(k=>book.off[k].includes(key))
 const work=local&&book.work.includes(key),free=!!off||(!work&&weekday(d)>4)
 const mark=!local?'调休未收录':work?'调休上班':off?off+'放假':free?'周末':'工作日'
 const term=local?(book.terms[Object.keys(book.terms).sort().filter(k=>k<=key).at(-1)]||'冬至'):''
 return {mark,free,badge:work?'班':off?'休':'',term,exact:local?book.terms[key]:'',moon:lunar(d)}
}
let target=null
function tick(){
 const d=bj(),h=d.getUTCHours(),m=d.getUTCMinutes()
 const {free,moon,mark,term}=calendarDay(d)
 $('#date').textContent=(d.getUTCMonth()+1)+'月'+d.getUTCDate()+'日　星期'+week[weekday(d)]
 $('#lunar').textContent='农历 '+moon
 $('#mark').textContent=mark
 $('#term').textContent=term?'·　'+term:''
 $('#digits').textContent=num(h)+':'+num(m)
 $('#seconds').textContent=':'+num(d.getUTCSeconds())
 const s=d.getUTCSeconds()
 for(const [id,value] of [['hour',30*(h%12)+m/2+s/120],['minute',6*m+s/10],['second',6*s]]){
  $('#'+id).setAttribute('transform','rotate('+value+')')
 }
 $('.analog').setAttribute('aria-label','经典表盘 '+num(h)+':'+num(m)+':'+num(s))
 if(rotate && Date.now()>=deadline && !document.hidden)nextArt()
 $('#network span').textContent=navigator.onLine?'已联网':'离线'
 target=alarms.filter(a=>a.on).sort((a,b)=>due(a,d)-due(b,d))[0]
 const t=target&&due(target,d),mins=t?Math.ceil((t-d)/60000):0
 const time=t?num(t.getUTCHours())+':'+num(t.getUTCMinutes()):''
 const delta=t?Math.floor(t/86400000)-Math.floor(d/86400000):0
 $('#upcoming').textContent=t?'下次闹钟 '+(['今天','明天'][delta]||'周'+week[weekday(t)])+' '+time:'暂无闹钟'
 $('#nextTime').textContent=t?'距离响铃':'添加闹钟'
 $('#countdown').textContent=t?(mins>=60?Math.floor(mins/60)+' 小时 ':'')+mins%60+' 分钟':''
 const group=!auto?['06']:t&&mins<=1?['04','18','10']:h<6||h>=22?['05','07','12']:free?['06','19','09','14']:h<10?['02','09','14']:h<17?['01','13','16','17','11','15']:['07','08','03','06']
 img($('#calendarIcon'),face(group[(weekday(d)+1+Math.floor(m/5))%group.length]))
}
function cards(){
 $('.tiles').replaceChildren()
 for(const a of alarms){
  const tile=document.createElement('article')
  tile.className='tile'
  tile.innerHTML='<div class="portrait"><img alt=""></div><button class="edit"><strong></strong><span></span><small></small></button><button class="switch" role="switch"></button>'
  const q=s=>tile.querySelector(s)
  img(q('img'),face(a.time<'11:00'?'09':a.time<'18:00'?'07':'05'))
  q('strong').textContent=a.time
  q('span').textContent=a.title
  q('small').textContent=({0:'仅一次',31:'周一至周五',96:'周六、周日',127:'每天'}[a.days]||'周'+[...week].filter((_,i)=>a.days&1<<i).join(''))+(a.item?' · '+a.item.name:'')+(a.sound&&a.item?.kind!=='video'?' · '+a.sound.name:'')
  q('.edit').onclick=()=>edit(a)
  const toggle=q('.switch')
  toggle.setAttribute('aria-label',a.title)
  toggle.setAttribute('aria-checked',a.on)
  toggle.onclick=()=>{a.on=!a.on;a.later=null;toggle.setAttribute('aria-checked',a.on);tick()}
  $('.tiles').append(tile)
 }
 tick()
}
const modal=$('#modal'),body=$('#body')
function open(title,markup){
 $('#modal h2').textContent=title
 body.innerHTML=markup
 if(!modal.open)modal.showModal()
}
$('#modal button').onclick=()=>modal.close()
const iso=d=>d.toISOString().slice(0,10)
function pendingFor(d){
 const now=bj(), start=new Date(Math.max(+now,+d-1))
 return alarms.filter(a=>a.on).flatMap(a=>{
  const t=a.days?due(a,start):due(a,now)
  if(iso(t)!==iso(d))return []
  return [num(t.getUTCHours())+':'+num(t.getUTCMinutes())+'   '+a.title+(t===a.later?' · 贪睡':'')]
 }).sort()
}
const schedules=[]
function editSchedule(day,event){
 open(event?'编辑日程':'添加日程',`<form>
 <input required maxlength="60" placeholder="日程标题" aria-label="日程标题">
 <label class="row spread"><b></b><input type="time" required aria-label="日程时间"></label>
 <p>北京时间。锁屏提醒和桌面小组件仅在安卓端启用。</p>
 <div class="row spread"><button type="button" id="cancel">返回</button><button type="button" class="danger">删除</button><button class="primary">保存日程</button></div>
 </form>`)
 const f=$('form'),[name,time]=f.querySelectorAll('input')
 $('form b').textContent=iso(day)
 name.value=event?.title||''
 time.value=event?.time||(iso(day)===iso(bj())?new Date(+bj()+600000).toISOString().slice(11,16):'09:00')
 $('#cancel').onclick=()=>showCalendar(day)
 if(!event)$('form .danger').remove()
 else $('form .danger').onclick=()=>{
  if(confirm('删除这条日程？')){schedules.splice(schedules.indexOf(event),1);showCalendar(day)}
 }
 f.onsubmit=e=>{
  e.preventDefault()
  if(!name.value.trim()||new Date(iso(day)+'T'+time.value+':00Z')<=bj()){alert('请输入日程标题并选择未来的时间');return}
  const data={day:iso(day),title:name.value.trim(),time:time.value}
  if(event)Object.assign(event,data);else schedules.push(data)
  showCalendar(day)
 }
}
function showCalendar(initial){
 open('日历',`
  <div class="month-nav">
   <button class="arrow" aria-label="上个月">‹</button>
   <label class="jump"><span></span><input type="date" aria-label="跳转日期" min="1900-01-01" max="2100-12-31"></label>
   <button class="arrow" aria-label="下个月">›</button>
   <button class="today">今天</button>
  </div>
  <div class="weekdays"></div><div class="month-days"></div>
  <div class="day-detail" aria-live="polite"><div class="row spread"><b></b><em></em></div><div class="row spread"><div class="moon"></div><button class="primary" id="newEvent">＋ 日程</button></div><div class="agenda"></div><p></p></div>`)
 $('.weekdays').innerHTML=[...week].map(ch=>'<span>'+ch+'</span>').join('')
 const jump=$('.jump input'), grid=$('.month-days'),[prev,next]=body.querySelectorAll('.arrow')
 let selected
 function changeMonth(step){
  const y=selected.getUTCFullYear(),m=selected.getUTCMonth()+step
  const last=new Date(Date.UTC(y,m+1,0)).getUTCDate()
  render(new Date(Date.UTC(y,m,Math.min(last,selected.getUTCDate()))))
 }
 function render(day,refocus=false){
  selected=day
  const today=iso(bj()),y=day.getUTCFullYear(),m=day.getUTCMonth()
  jump.value=iso(day)
  prev.disabled=y===1900&&m===0
  next.disabled=y===2100&&m===11
  $('.jump span').textContent=y+'年 '+(m+1)+'月 ▾'
  const offset=weekday(new Date(Date.UTC(y,m,1)))
  grid.replaceChildren()
  for(let i=0;i<42;i++){
   const date=new Date(Date.UTC(y,m,i+1-offset)),key=iso(date)
   const {free,badge,exact,moon,mark}=calendarDay(date)
   const cell=document.createElement('button')
   cell.classList.toggle('outside',date.getUTCMonth()!==m)
   cell.classList.toggle('scheduled',schedules.some(e=>e.day===key))
   cell.classList.toggle('free',free)
   cell.classList.toggle('work',badge==='班')
   cell.disabled=key<jump.min||key>jump.max
   cell.setAttribute('aria-pressed',key===jump.value)
   if(key===today)cell.setAttribute('aria-current','date')
   cell.setAttribute('aria-label',[key,'农历'+moon,exact,mark].filter(Boolean).join(' '))
   const line=document.createElement('span'),sub=document.createElement('small')
   line.textContent=date.getUTCDate()
   if(badge){const tag=document.createElement('sup');tag.textContent=badge;line.append(tag)}
   sub.textContent=exact||(moon.endsWith('初一')?moon.slice(0,-2):moon.slice(-2))
   if(exact)sub.className='solar'
   cell.append(line,sub)
   cell.onclick=e=>render(date,e.detail===0)
   grid.append(cell)
  }
  const {mark,moon,exact}=calendarDay(day)
  $('.day-detail b').textContent=(m+1)+'月'+day.getUTCDate()+'日  星期'+week[weekday(day)]
  $('.day-detail em').textContent=mark
  $('.moon').textContent='农历 '+moon+(exact?' · '+exact:'')
  const rows=pendingFor(day)
  $('#newEvent').style.display=iso(day)<today?'none':''
  $('#newEvent').onclick=()=>editSchedule(day)
  $('.agenda').replaceChildren()
  for(const e of schedules.filter(it=>it.day===iso(day)).sort((a,b)=>a.time.localeCompare(b.time))){
   const button=document.createElement('button')
   button.textContent=e.time+'　'+e.title;button.onclick=()=>editSchedule(day,e)
   $('.agenda').append(button)
  }
  $('.day-detail p').textContent=iso(day)<today?'':rows.length?'待响闹钟\n'+rows.join('\n'):'当天没有待响闹钟'
  if(refocus)grid.querySelector('[aria-pressed=true]').focus()
 }
 prev.onclick=()=>changeMonth(-1)
 next.onclick=()=>changeMonth(1)
 jump.onchange=()=>{if(jump.valueAsDate&&jump.validity.valid)render(jump.valueAsDate)}
 $('.month-nav .today').onclick=()=>render(new Date(iso(bj())))
 render(initial||new Date(iso(bj())))
}
$('.date').onclick=()=>showCalendar()
function edit(a){
 open(a?'编辑闹钟':'添加闹钟',`<form><input aria-label="时间" type="time" required><input aria-label="名称" required maxlength="28" placeholder="闹钟名称"><div class="days"></div>
 <label class="field">画面<select id="visual"><option>默认背景</option></select></label>
 <label class="field">铃声<select id="sound"><option>晨星铃音</option></select></label>
 <p class="hint"></p><div class="row spread"><button type="button" class="ghost">删除</button><button type="button" id="sample">试响</button><button class="primary">保存</button></div></form><p>网页仅预览，修改在刷新后重置。定时唤醒请在安卓端设置。</p>`)
 const f=$('form'),[time,name]=f.querySelectorAll('input')
 time.value=a?.time||'07:30';name.value=a?.title||'新闹钟'
 $('.days').innerHTML=[...week].map((s,i)=>'<label>'+s+'<input type="checkbox" '+(a?.days&1<<i?'checked':'')+'></label>').join('')
 const visuals=files.filter(it=>it.kind!=='audio'),sounds=[breeze,...files.filter(it=>it.kind==='audio')]
 for(const it of visuals)$('#visual').add(new Option((it.kind==='video'?'视频 · ':'')+it.name,it.id,false,it===a?.item))
 for(const it of sounds)$('#sound').add(new Option(it.name,it.id,false,it===a?.sound))
 const selection=()=>({item:visuals[$('#visual').selectedIndex-1],sound:sounds[$('#sound').selectedIndex-1]})
 $('#visual').onchange=()=>{
  const video=selection().item?.kind==='video'
  $('#sound').disabled=video
  $('.hint').textContent=video?'视频使用原声，换回图片后恢复所选铃声。':'图片和铃声独立选择，可在素材库中导入音频。'
 }
 $('#visual').onchange()
 $('#sample').onclick=()=>playPreview({...selection(),title:name.value},true)
 const del=$('form .ghost')
 if(!a)del.remove()
 del.onclick=()=>{alarms.splice(alarms.indexOf(a),1);modal.close();cards()}
 f.onsubmit=e=>{
  e.preventDefault()
  const days=[...$('.days').querySelectorAll('input')].reduce((n,v,i)=>v.checked?n|1<<i:n,0)
  const data={time:time.value,title:name.value,days,...selection(),on:true,later:null}
  if(a)Object.assign(a,data);else alarms.push(data)
  alarms.sort((x,y)=>x.time.localeCompare(y.time));modal.close();cards()
 }
}
$('#add').onclick=()=>edit()
$('.next').onclick=()=>edit(target)
function gallery(choices,click){
 const grid=$('.library')
 for(const a of choices){
  const b=document.createElement('button'),pic=new Image()
  pic.src=a.id;pic.alt='';pic.loading='lazy';b.append(pic,a.name);b.onclick=()=>click(a);grid.append(b)
 }
}
$('#options').onclick=()=>{
 open('时钟设置','<div class="prefs"><label class="row spread">试响音量<input type="range" min="0" max="100"></label><label class="row spread">浅蓝主题<input id="blue" type="checkbox"></label><label class="row spread">自动切换日历按钮表情<input id="auto" type="checkbox"></label><label class="row spread">背景轮播 · 每 15 秒<input id="rotate" type="checkbox"></label><b>表盘背景</b></div><div class="library"></div><p>要添加桌面时钟或日历，请在安卓端打开「设置 → 桌面小组件」。</p>')
 const level=$('input[type=range]');level.value=100*volume;level.oninput=()=>volume=level.value/100
 $('#blue').checked=blue;$('#blue').onchange=e=>{blue=e.target.checked;theme()}
 $('#auto').checked=auto;$('#auto').onchange=e=>{auto=e.target.checked;tick()}
 $('#rotate').checked=rotate;$('#rotate').onchange=e=>{rotate=e.target.checked;deadline=Date.now()+15000}
 gallery(pictures(),it=>{art=it;deadline=Date.now()+15000;theme();modal.close()})
}
function recycle(it,removed){
 if(removed){
  trash.add(it);files=files.filter(x=>x!==it)
  for(const a of alarms){
   if(a.item===it)a.item=undefined
   if(a.sound===it)a.sound=undefined
  }
  if(art===it)art=pictures()[0]
 }else{
  trash.delete(it);files.unshift(it)
  if(!art)art=pictures()[0]
 }
 theme();cards();library(!removed)
}
function purge(selection){
 const items=selection.filter(it=>trash.has(it))
 if(!items.length)return
 const title=items.length===1?'彻底删除「'+items[0].name+'」？':'清空回收站中的 '+items.length+' 项素材？'
 if(!confirm(title+'\n确认后无法从回收站恢复。网页仅清除本次预览中的素材，不修改设备原文件。'))return
 for(const it of items){
  trash.delete(it)
  if(it.id.startsWith('blob:')){
   if(audio.src===it.id){audio.pause();audio.removeAttribute('src');audio.load()}
   if($('#ring img').src===it.id)$('#ring img').removeAttribute('src')
   if($('.art').src===it.id)$('.art').removeAttribute('src')
   URL.revokeObjectURL(it.id)
  }
 }
 library(true)
}
function bind(it){
 open(it.name,'<div class="file-actions"><select aria-label="选择闹钟"></select><button class="primary">绑定</button><button id="back">返回</button></div>')
 const el=document.createElement(it.kind==='image'?'img':it.kind)
 el.className='view';el.src=it.id;el.controls=true;body.prepend(el)
 for(const a of alarms)$('select').add(new Option(a.time+' '+a.title))
 $('#back').onclick=()=>library()
 $('#body .primary').disabled=!alarms.length
 $('#body .primary').onclick=()=>{
  const a=alarms[$('select').selectedIndex]
  if(it.kind==='audio'){
   if(a.item?.kind==='video'){
    if(!confirm('视频使用原声。切回默认画面并绑定此铃声？'))return
    a.item=undefined
   }
   a.sound=it
  }else a.item=it
  cards();modal.close()
 }
}
modal.addEventListener('close',()=>body.replaceChildren())
function library(recycled=false){
 open(recycled?'素材回收站':'素材库','<div class="file-actions"><button id="import" class="primary">导入素材</button><button id="recycled"></button></div><p>点击名称预览。文件只在当前页面使用，刷新后重置。</p><div class="files"></div>')
 $('#recycled').textContent=recycled?'返回素材':'回收站 ('+trash.size+')'
 $('#recycled').onclick=()=>library(!recycled)
 if(recycled){
  $('#import').remove()
  $('#body p').textContent='可恢复素材，也可彻底删除。网页仅在当前页面生效。'
  if(trash.size>1){
   const empty=document.createElement('button')
   empty.className='danger';empty.textContent='清空回收站'
   empty.onclick=()=>purge([...trash])
   $('.file-actions').append(empty)
  }
 }
 else $('#import').onclick=()=>{
  const input=document.createElement('input')
  input.type='file';input.accept='image/*,audio/*,video/*';input.multiple=true
  input.onchange=()=>{
   for(const file of input.files){
    const kind=file.type.split('/')[0]
    if(!['image','video','audio'].includes(kind)||file.size>512*1024*1024){alert('请选择 512 MB 以内的图片、视频或音频');continue}
    files.unshift({id:URL.createObjectURL(file),name:file.name,kind})
   }
   if(!art)art=pictures()[0]
   theme();library()
  }
  input.click()
 }
 const choices=recycled?[...trash]:files
 if(!choices.length)$('.files').textContent=recycled?'回收站为空':'还没有素材'
 for(const it of choices){
  const row=document.createElement('div')
  row.className='file-row'
  row.innerHTML='<span></span><button class="filename"></button><button class="bind">绑定</button><button class="danger"></button>'
  const q=s=>row.querySelector(s)
  if(it.kind==='image'){const pic=new Image();pic.src=it.id;pic.alt='';q('span').append(pic)}
  else q('span').textContent=it.kind==='video'?'视频':'音频'
  q('.filename').textContent=it.name
  q('.filename').disabled=recycled
  q('.filename').onclick=()=>bind(it)
  q('.bind').textContent=recycled?'恢复':'绑定'
  q('.bind').onclick=()=>recycled?recycle(it,false):bind(it)
  q('.danger').textContent=recycled?'彻底删除':'删除'
  q('.danger').onclick=()=>{
   if(recycled)return purge([it])
   const reason=it.kind==='audio'?'关联闹钟改用内置铃声，画面保留。':'关联闹钟改用默认背景，单独选择的铃声保留。'
   if(confirm('将「'+it.name+'」移入回收站？'+reason))recycle(it,true)
  }
  $('.files').append(row)
 }
}
$('#media').onclick=()=>library()
const ring=$('#ring')
function playPreview(alarm,temporary=false){
 active=temporary?null:alarm
 $('#snooze').style.display=temporary?'none':''
 $('#ring h2').textContent=alarm?.title||'试响预览'
 const video=alarm?.item?.kind==='video'
 img($('#ring img'),video?null:(alarm?.item||face('14')))
 const player=video?document.createElement('video'):audio
 if(video){player.playsInline=true;player.loop=true;ring.prepend(player)}
 player.src=video?alarm.item.id:alarm?.sound?.id||'/chime.wav'
 player.volume=volume
 player.play().catch(()=>{$('#ring h2').textContent='浏览器无法播放此素材'})
 const wipe=$('#transition')
 wipe.classList.add('play')
 setTimeout(()=>{wipe.classList.remove('play');ring.showModal()},305)
}
$('#try').onclick=()=>playPreview(target||alarms[0])
$('#stop').onclick=()=>ring.close()
$('#snooze').onclick=()=>{
 if(active){active.later=new Date(+bj()+300000);active.on=true;cards()}
 ring.close()
}
ring.onclose=()=>{
 audio.pause()
 const video=$('#ring video')
 if(video){video.pause();video.remove()}
}
theme();cards();setInterval(tick,1000)
