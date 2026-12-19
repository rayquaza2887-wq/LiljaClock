package local.lilja.clock.oss

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import java.net.*
import java.nio.ByteBuffer
import java.time.*

val china: ZoneId = ZoneId.of("Asia/Shanghai")
fun two(n:Int) = n.toString().padStart(2,'0')
fun Long.beijing(): ZonedDateTime = Instant.ofEpochMilli(this).atZone(china)
fun ZonedDateTime.hm() = two(hour)+":"+two(minute)

class Clock(private val c: Context) {
    private val prefs = c.getSharedPreferences("time",0)
    val offset get() = prefs.getLong("offset",0)
    val status get() = prefs.getString("state","本机时间")!!
    fun now() = System.currentTimeMillis()+offset
    fun reset() = prefs.edit().clear().apply()
    fun online():Boolean {
        val m = c.getSystemService(ConnectivityManager::class.java)!!
        return m.getNetworkCapabilities(m.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true
    }
    fun sync() {
        if (!online()) return
        val start = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        try {
            val packet = ByteArray(48)
            packet[0] = 0x23
            val nonce = java.security.SecureRandom().nextLong()
            ByteBuffer.wrap(packet).putLong(40,nonce)
            DatagramSocket().use {
                it.soTimeout=2400
                it.connect(InetAddress.getByName("ntp.aliyun.com"),123)
                it.send(DatagramPacket(packet,48))
                val reply=DatagramPacket(packet,48)
                it.receive(reply)
                require(reply.length==48 && (packet[0].toInt() and 7)==4 &&
                    (packet[0].toInt() and 192)!=192 && packet[1].toInt() in 1..15)
            }
            val b=ByteBuffer.wrap(packet)
            require(b.getLong(24)==nonce)
            val rtt=SystemClock.elapsedRealtime()-elapsed
            val stamp=((b.getInt(40).toLong() and 0xffffffffL)-2208988800L)*1000 +
                ((b.getInt(44).toLong() and 0xffffffffL)*1000 ushr 32)
            val diff=stamp-start-rtt/2
            require(rtt<3000 && kotlin.math.abs(diff)<120000 &&
                kotlin.math.abs(System.currentTimeMillis()-start-rtt)<500)
            prefs.edit().putLong("offset",diff).putLong("last",stamp).putString("state","已对时 "+stamp.beijing().hm()).apply()
        } catch (_:Exception) {
            prefs.edit().putString("state",if(prefs.contains("last")) "沿用上次校时" else "对时失败 · 本机").apply()
        }
    }
}
