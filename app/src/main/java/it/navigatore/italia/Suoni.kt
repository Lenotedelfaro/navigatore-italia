package it.navigatore.italia

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Il suono degli autovelox: due note morbide, come una marimba, che si sentono senza spaventare. */
object Suoni {
    private const val F = 44100
    private val onda: ShortArray by lazy {
        val n = (F * 1.15).toInt(); val o = DoubleArray(n)
        fun nota(hz: Double, da: Double, forza: Double) { val i0 = (da * F).toInt(); for (i in i0 until n) { val t = (i - i0).toDouble() / F; val attacco = 1 - exp(-t * 320)
            o[i] += forza * attacco * (exp(-t * 5.2) * sin(2 * PI * hz * t) + 0.28 * exp(-t * 14) * sin(2 * PI * hz * 4 * t) + 0.12 * exp(-t * 9) * sin(2 * PI * hz * 2 * t)) } }
        nota(659.25, 0.0, 0.55); nota(987.77, 0.17, 0.6)
        ShortArray(n) { i -> val coda = ((n - i) / (F * 0.08)).coerceAtMost(1.0); (o[i] * coda * 26000).coerceIn(-32000.0, 32000.0).toInt().toShort() }
    }
    fun autovelox() {
        try {
            val t = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(F).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(onda.size * 2).build()
            t.write(onda, 0, onda.size); t.notificationMarkerPosition = onda.size - 1
            t.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener { override fun onMarkerReached(x: AudioTrack) { x.release() }; override fun onPeriodicNotification(x: AudioTrack) {} }, android.os.Handler(android.os.Looper.getMainLooper()))
            t.play()
        } catch (e: Exception) { /* il telefono non può suonare adesso: resta l'avviso a voce */ }
    }
}
