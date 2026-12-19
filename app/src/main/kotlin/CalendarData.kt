package local.lilja.clock.oss

import android.content.Context
import android.icu.util.ChineseCalendar
import org.json.JSONObject
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class Today(val lunar:String,val term:String,val mark:String,val free:Boolean,val termToday:String) {
    val badge get()=when {
        mark.endsWith("放假")->"休"
        mark=="调休上班"->"班"
        else->""
    }
    val caption get()=termToday.ifEmpty {
        if(lunar.endsWith("初一"))lunar.removePrefix("农历 ").removeSuffix("初一") else lunar.takeLast(2)
    }
}
class CalendarData(c:Context) {
    private val book=JSONObject(c.assets.open("calendar.json").bufferedReader().use { it.readText() })
    private val cache=c.getSharedPreferences("calendar",0)
    private val monthNames=listOf("正","二","三","四","五","六","七","八","九","十","冬","腊")
    private fun lunarDate(d:LocalDate):String {
        val m:Int
        val n:Int
        var leap=""
        if(d.year==book.getInt("year")){
            val first=book.getJSONArray("lunarStart")
            val ix=d.monthValue-1
            val prev=d.dayOfMonth<first.getInt(ix)
            m=(ix+11-(if(prev)1 else 0))%12
            n=if(!prev) d.dayOfMonth-first.getInt(ix)+1 else if(ix==0) d.dayOfMonth+12
              else d.minusMonths(1).lengthOfMonth()-first.getInt(ix-1)+1+d.dayOfMonth
        } else {
            val cal=ChineseCalendar(android.icu.util.TimeZone.getTimeZone("Asia/Shanghai"))
            cal.timeInMillis=d.atTime(12,0).atZone(china).toInstant().toEpochMilli()
            m=cal.get(android.icu.util.Calendar.MONTH)
            n=cal.get(android.icu.util.Calendar.DAY_OF_MONTH)
            if(cal.get(android.icu.util.Calendar.IS_LEAP_MONTH)==1)leap="闰"
        }
        val day=when(n){
            10->"初十";20->"二十";30->"三十"
            else->"初十廿"[n/10].toString()+"一二三四五六七八九"[n%10-1]
        }
        return "农历 "+leap+monthNames[m]+"月"+day
    }
    fun day(d:LocalDate):Today {
        val key=d.format(DateTimeFormatter.ofPattern("MMdd",java.util.Locale.ROOT))
        val local=d.year==book.getInt("year")
        val special=if(local)book.getJSONObject("off") else JSONObject()
        fun includes(list:org.json.JSONArray)=(0 until list.length()).any {list.getString(it)==key}
        val online=JSONObject(cache.getString("days"+d.year,"{}")!!)
        val name=online.optString(key).ifBlank {
            if(local && includes(book.getJSONArray("work"))) "调休上班"
            else special.keys().asSequence().firstOrNull {includes(special.getJSONArray(it))}?.plus("放假").orEmpty()
        }
        val free=if(name.isEmpty())d.dayOfWeek.value>=6 else name.endsWith("放假")
        val term=if(local)book.getJSONObject("terms").let { terms ->
            val date=terms.keys().asSequence().sorted().lastOrNull { it<=key }
            if(date==null)"冬至" else terms.getString(date)
        } else ""
        val mark=name.ifEmpty {
            if(!local && online.length()==0)"调休未收录" else if(free)"周末" else "工作日"
        }
        val termToday=if(local)book.getJSONObject("terms").optString(key) else ""
        return Today(lunarDate(d),term,mark,free,termToday)
    }
    fun refresh(year:Int) {
        val stamp=System.currentTimeMillis()
        if(stamp-cache.getLong("checked"+year,0) in 0L..86400000L)return
        val url=URL("https://raw.githubusercontent.com/NateScarlet/holiday-cn/master/"+year+".json")
        val connection=url.openConnection() as javax.net.ssl.HttpsURLConnection
        try {
            connection.connectTimeout=3500
            connection.readTimeout=3500
            connection.instanceFollowRedirects=false
            val bytes=connection.inputStream.use { input ->
                val buf=java.io.ByteArrayOutputStream()
                val chunk=ByteArray(4096)
                while(true){
                    val n=input.read(chunk)
                    if(n<0)break
                    require(buf.size()+n<=65536)
                    buf.write(chunk,0,n)
                }
                buf.toByteArray()
            }
            val data=JSONObject(String(bytes,Charsets.UTF_8)).getJSONArray("days")
            require(data.length() in 20..80)
            val result=JSONObject()
            for(i in 0 until data.length()){
                val row=data.getJSONObject(i)
                val date=LocalDate.parse(row.getString("date"))
                val name=row.getString("name")
                require(date.year==year && name.matches(Regex("[一-龥、]{1,12}")))
                val key=two(date.monthValue)+two(date.dayOfMonth)
                require(!result.has(key))
                result.put(key,if(row.getBoolean("isOffDay")) name+"放假" else "调休上班")
            }
            cache.edit().putString("days"+year,result.toString()).putLong("checked"+year,stamp).apply()
        } catch (_:Exception) { android.util.Log.i("Lilja","Using cached calendar") }
        finally {connection.disconnect()}
    }
}
