package local.lilja.clock.oss

import android.content.Context
import android.graphics.*
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.widget.ImageView
import org.json.*
import java.io.File
import java.util.UUID
import java.time.ZonedDateTime

data class Item(val id:String,val name:String,val kind:String,val key:String="")
class Library(private val c:Context){
    private val index=c.getSharedPreferences("media",0)
    private val catalog=JSONObject(c.assets.open("catalog.json").bufferedReader().use {it.readText()})
    private fun group(key:String):List<Item> {
        val list=catalog.getJSONArray(key)
        return List(list.length()) {
            val obj=list.getJSONObject(it)
            Item(obj.getString("id"),obj.getString("name"),"image",obj.getString("key"))
        }
    }
    private val art=group("art")
    private val trash=c.getSharedPreferences("trash",0)
    val styles=group("style")
    private val faces=group("face")
    fun face(key:String)=faces.find {it.key==key}?:faces.firstOrNull()
    fun mood(t:ZonedDateTime,free:Boolean,soon:Boolean,auto:Boolean):Item? {
        if(!auto)return face("06")
        val keys=when {
            soon->listOf("04","18","10")
            t.hour<6 || t.hour>=22->listOf("05","07","12")
            free->listOf("06","19","09","14")
            t.hour<10->listOf("02","09","14")
            t.hour<17->listOf("01","13","16","17","11","15")
            else->listOf("07","08","03","06")
        }
        return face(keys[(t.dayOfWeek.value+t.minute/5)%keys.size])
    }
    private fun all():List<Item> = index.all.map { (id,raw) ->
        val data=JSONObject(raw as String)
        Item(id,data.getString("name"),data.getString("kind"))
    }+art
    fun items(recycled:Boolean=false)=all().filter {
        if(recycled)trash.getBoolean(it.id,false) else !trash.contains(it.id)
    }
    fun backgrounds()=items().filter {it.kind=="image"}
    fun background(key:String)=backgrounds().let {list->list.find{it.id==key || it.key==key}?:list.firstOrNull()}
    private val breeze=Item("builtin-breeze","清风和弦","audio","breeze")
    fun tones()=listOf(breeze)+items().filter {it.kind=="audio"}
    fun forPlayback(id:String)=when(id){
        ""->null
        breeze.id->breeze
        else->items().find {it.id==id}?:faces.find {it.id==id}
    }
    fun setTrashed(item:Item,recycled:Boolean){
        if(recycled)trash.edit().putBoolean(item.id,true).apply()
        else if(trash.getBoolean(item.id,false))trash.edit().remove(item.id).apply()
    }
    // Only accept items still in the bin. Built-in APK assets are read-only.
    fun purge(selection:List<Item>):Int {
        val current=items(true).associateBy {it.id}
        val removed=mutableListOf<String>()
        val bin=trash.edit()
        var count=0
        for(item in selection.distinctBy {it.id}){
            if(current[item.id]!=item)continue
            if(item in art){
                bin.putBoolean(item.id,false)
            } else {
                if(!index.contains(item.id) || !removeCopy(item))continue
                removed.add(item.id)
                bin.remove(item.id)
            }
            count++
        }
        if(removed.isNotEmpty()){
            val change=index.edit()
            removed.forEach {change.remove(it)}
            if(!change.commit())throw java.io.IOException("Media index not persisted")
        }
        if(!bin.commit())throw java.io.IOException("Recycle bin not persisted")
        return count
    }
    private fun removeCopy(item:Item):Boolean {
        if(runCatching { UUID.fromString(item.id).toString() }.getOrNull()!=item.id)return false
        val target=file(item)
        return try {
            val folder=File(c.filesDir.canonicalFile,"media")
            if(folder.canonicalFile!=folder || target.canonicalFile!=File(folder,item.id))return false
            val path=target.toPath()
            if(java.nio.file.Files.notExists(path,java.nio.file.LinkOption.NOFOLLOW_LINKS))return true
            if(!java.nio.file.Files.isRegularFile(path,java.nio.file.LinkOption.NOFOLLOW_LINKS))return false
            java.nio.file.Files.deleteIfExists(path)
            true
        } catch (_:java.io.IOException){false} catch (_:SecurityException){false}
    }
    fun file(item:Item)=File(File(c.filesDir,"media"),item.id)
    fun importFile(uri:Uri):Item {
        require(uri.scheme=="content")
        val r=c.contentResolver
        val kind=r.getType(uri)?.substringBefore('/')?:""
        require(kind in listOf("video","audio","image"))
        val title=r.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
            if(it.moveToFirst()) it.getString(0) else null
        }?.take(90)?:kind
        val item=Item(UUID.randomUUID().toString(),title,kind)
        val target=file(item)
        target.parentFile!!.mkdirs()
        val part=File(c.cacheDir,item.id+".part")
        val count=requireNotNull(r.openInputStream(uri)).use { stream ->
            part.outputStream().use { dest ->
                val buffer=ByteArray(65536)
                var total=0L
                while(true) {
                    val n=stream.read(buffer)
                    if(n<0)break
                    total+=n
                    require(total<=512L*1024*1024)
                    dest.write(buffer,0,n)
                }
                total
            }
        }
        require(count>0)
        if(kind=="image"){
            val info=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            BitmapFactory.decodeFile(part.path,info)
            require(info.outWidth in 1..16000 && info.outHeight in 1..16000)
        } else {
            val meta=android.media.MediaMetadataRetriever()
            try {
                meta.setDataSource(part.path)
                val field=if(kind=="video")android.media.MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO
                    else android.media.MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO
                require(meta.extractMetadata(field)=="yes")
            } finally {meta.release()}
        }
        check(part.renameTo(target))
        check(index.edit().putString(item.id,JSONObject().put("name",title).put("kind",kind).toString()).commit())
        return item
    }
    fun image(view:ImageView,item:Item?,limit:Int=900,animate:Boolean=true){
        if(Build.VERSION.SDK_INT>=28)(view.drawable as? AnimatedImageDrawable)?.stop()
        view.setImageDrawable(null)
        if(item==null){view.setBackgroundColor(Color.rgb(241,228,245));return}
        view.contentDescription=item.name
        try {
            if(Build.VERSION.SDK_INT>=28){
                val src=if(item.key.isEmpty()) ImageDecoder.createSource(file(item)) else ImageDecoder.createSource(c.assets,item.id)
                val img=ImageDecoder.decodeDrawable(src){ decoder,info,_ ->
                    val size=maxOf(info.size.width,info.size.height)
                    if(size>limit)decoder.setTargetSize(maxOf(1,info.size.width*limit/size),maxOf(1,info.size.height*limit/size))
                }
                view.setImageDrawable(img)
                if(animate && img is AnimatedImageDrawable)img.start()
            } else {
                fun stream()=if(item.key.isEmpty())file(item).inputStream() else c.assets.open(item.id)
                val o=BitmapFactory.Options().apply {inJustDecodeBounds=true}
                stream().use {BitmapFactory.decodeStream(it,null,o)}
                o.inJustDecodeBounds=false
                while(maxOf(o.outWidth,o.outHeight)/o.inSampleSize>limit*2)o.inSampleSize*=2
                view.setImageBitmap(stream().use {BitmapFactory.decodeStream(it,null,o)})
            }
        } catch (_:Exception){view.contentDescription="图片不可用"}
    }
}
