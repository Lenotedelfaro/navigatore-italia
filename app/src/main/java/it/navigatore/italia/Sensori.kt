package it.navigatore.italia

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import it.navigatore.core.Fusione
import kotlin.math.sqrt

/** Giroscopio, accelerometro e bussola: i loro valori entrano nella fusione con il GPS. Lavorano solo quando servono. */
class Sensori(private val c: Context, private val f: Fusione) : SensorEventListener {
    private val sm = c.getSystemService(SensorManager::class.java)
    private var filo: HandlerThread? = null; private var ritmo = 0
    private val su = FloatArray(3); private var haSu = false; private val r = FloatArray(9); private val r2 = FloatArray(9); private val o = FloatArray(3)
    private var declino = 3.7f; private var ultimaBussola = 0L
    val presenti get() = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null || sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
    val giroscopio get() = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null

    /** [passo] in microsecondi: 20.000 in guida, più lento quando si risparmia. */
    fun accendi(passo: Int) {
        if (ritmo == passo) return; spegni(); ritmo = passo; val t = HandlerThread("sensori").apply { start() }; filo = t; val h = Handler(t.looper)
        for ((s, p) in listOf(Sensor.TYPE_GRAVITY to passo * 3, Sensor.TYPE_GYROSCOPE to passo, Sensor.TYPE_LINEAR_ACCELERATION to passo, Sensor.TYPE_ROTATION_VECTOR to 100_000)) sm.getDefaultSensor(s)?.let { sm.registerListener(this, it, p, h) }
    }
    fun spegni() { if (ritmo == 0) return; ritmo = 0; sm.unregisterListener(this); filo?.quitSafely(); filo = null }
    fun luogo(lat: Double, lon: Double, quota: Double) { declino = GeomagneticField(lat.toFloat(), lon.toFloat(), quota.toFloat(), System.currentTimeMillis()).declination }

    override fun onSensorChanged(e: SensorEvent) { val t = e.timestamp / 1e9; val v = e.values
        when (e.sensor.type) {
            Sensor.TYPE_GRAVITY -> { val m = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); if (m > 5) { for (i in 0..2) su[i] = v[i] / m; haSu = true } }
            Sensor.TYPE_GYROSCOPE -> if (haSu) { val y = v[0] * su[0] + v[1] * su[1] + v[2] * su[2]; val tot = v[0] * v[0] + v[1] * v[1] + v[2] * v[2]
                synchronized(f) { f.giro(-Math.toDegrees(y.toDouble()), Math.toDegrees(sqrt(maxOf(0f, tot - y * y)).toDouble()), t) } }
            Sensor.TYPE_LINEAR_ACCELERATION -> synchronized(f) { f.scossa(sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).toDouble(), t) }
            Sensor.TYPE_ROTATION_VECTOR -> { val ora = SystemClock.elapsedRealtime(); if (ora - ultimaBussola < 90) return; ultimaBussola = ora
                SensorManager.getRotationMatrixFromVector(r, v)
                // telefono in piedi: conta dove guarda la fotocamera; sdraiato: conta il bordo in alto dello schermo
                val giro = c.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                val inPiedi = Math.abs(r[8]) < 0.7f
                val (x, y) = if (inPiedi) SensorManager.AXIS_X to SensorManager.AXIS_Z else when (giro) { Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X; Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X; Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y; else -> SensorManager.AXIS_X to SensorManager.AXIS_Y }
                SensorManager.remapCoordinateSystem(r, x, y, r2); SensorManager.getOrientation(r2, o)
                val err = if (v.size > 4 && v[4] >= 0) Math.toDegrees(v[4].toDouble()) else if (e.accuracy >= SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) 15.0 else 40.0
                synchronized(f) { f.bussola((Math.toDegrees(o[0].toDouble()) + declino + 720) % 360, err, t) } }
        } }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
}
