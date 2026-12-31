package it.navigatore.italia

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.core.graphics.PathParser
import androidx.core.graphics.drawable.IconCompat
import it.navigatore.core.Maneuver
import it.navigatore.core.NavEngine
import it.navigatore.core.Punti

/** I disegni che Android Auto mostra nei suoi riquadri: stessi segni dell'app, fatti qui perché lì si possono mandare solo immagini. */
internal object Segni {
    const val CASA = "M4 12.500L13 4.500l9 8M6.500 11v10.500h13V11M11 21.500v-6h4v6"; const val LAVORO = "M4 9h18v12H4zM10 9V6h6v3M4 14.500h18"
    const val CUORE = "M13 3.500l2.900 6 6.600 0.900-4.800 4.600 1.200 6.500L13 18.400l-5.900 3.100 1.200-6.500-4.800-4.600 6.600-0.900z"; const val OROLOGIO = "M22 13a9 9 0 1 1-18 0a9 9 0 0 1 18 0M13 7.500V13l3.500 2.500"
    const val POMPA = "M5 21.500V6.500A2 2 0 0 1 7 4.500h6a2 2 0 0 1 2 2v15M3.500 21.500h13M7.500 7.500h5v4h-5zM15 12h1.500a2 2 0 0 1 2 2v3.500a1.700 1.700 0 0 0 3.400 0V10l-3.400-3.500"
    const val LENTE = "M18 11.500a6.500 6.500 0 1 1-13 0a6.500 6.500 0 0 1 13 0M16.300 16.300L22 22"; const val EURO = "M20 7.500a7 7 0 1 0 0 11M3.500 11.500H14M3.500 14.500H13"; const val STRADE = "M7 22V15c0-4 5-4 5-8V4M17 22v-5c0-2.500-2-4-3.500-5.500M8.500 7.500L12 4l3.500 3.500"
    private val fatti = HashMap<String, Bitmap>()
    private fun tela(lato: Int, f: Canvas.() -> Unit): Bitmap = Bitmap.createBitmap(lato, lato, Bitmap.Config.ARGB_8888).also { Canvas(it).f() }
    /** Un segno a linee; [colore] null vuol dire che lo colora l'auto, chiaro o scuro. */
    fun icona(d: String, riquadro: Float = 26f, spesso: Float = 2.2f, colore: Int? = null): CarIcon {
        val b = synchronized(fatti) { fatti.getOrPut("$d|$colore") { val p = PathParser.createPathFromPathData(d) ?: Path(); tela(96) { scale(96 / riquadro, 96 / riquadro); drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = spesso; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = colore ?: -1 }) } } }
        return CarIcon.Builder(IconCompat.createWithBitmap(b)).apply { if (colore == null) setTint(CarColor.DEFAULT) }.build()
    }
    /** Il simbolo di una categoria di punti, uguale a quello sulla mappa. */
    fun simbolo(k: String): CarIcon? { val g = Punti.SEGNI.find { it[0] == k } ?: return null; fun t(x: String): Int { val h = x.removePrefix("#"); return (0xFF000000 or (if (h.length == 3) h.map { "$it$it" }.joinToString("") else h).toLong(16)).toInt() }
        return CarIcon.Builder(IconCompat.createWithBitmap(synchronized(fatti) { fatti.getOrPut("simbolo $k") { val r = g[6].toFloat(); val f = PathParser.createPathFromPathData(g[7]) ?: Path(); val q = RectF(1f, 1f, 25f, 25f); val p = Paint(Paint.ANTI_ALIAS_FLAG)
            tela(96) { scale(96 / 26f, 96 / 26f); p.color = t(g[1]); drawRoundRect(q, r, r, p); p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = t(g[2]); drawRoundRect(q, r, r, p); if (g[5] != "none") { p.style = Paint.Style.FILL; p.color = t(g[5]); drawPath(f, p) }; p.style = Paint.Style.STROKE; p.strokeWidth = g[4].toFloat(); p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = t(g[3]); drawPath(f, p) } } })).build() }
    /** La stella piena di chi è già fra i preferiti. */
    fun stella(): CarIcon = CarIcon.Builder(IconCompat.createWithBitmap(synchronized(fatti) { fatti.getOrPut("stella") { tela(96) { scale(96 / 26f, 96 / 26f); drawPath(PathParser.createPathFromPathData(Ic.STELLA20) ?: Path(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1 }) } } })).setTint(CarColor.YELLOW).build()
    /** La striscia colorata di un itinerario: lo stesso colore della sua linea sulla mappa. */
    fun striscia(colore: Int, scelto: Boolean): CarIcon = CarIcon.Builder(IconCompat.createWithBitmap(synchronized(fatti) { fatti.getOrPut("striscia $colore $scelto") { tela(96) { val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colore }; val l = if (scelto) 17f else 9f; drawRoundRect(RectF(48 - l, 6f, 48 + l, 90f), l, l, p) } } })).build()
    fun freccia(t: Maneuver.Type, colore: Int = -1): CarIcon = icona(FRECCE[t] ?: DRITTO, 52f, 5.2f, colore)
    /** La stessa freccia come immagine, bianca sul blu dei cartelli, per l'avviso. */
    fun disegno(t: Maneuver.Type): Bitmap = synchronized(fatti) { fatti.getOrPut("avviso $t") { tela(128) { drawRoundRect(RectF(0f, 0f, 128f, 128f), 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B4EA2.toInt() }); translate(16f, 16f); scale(96 / 52f, 96 / 52f); drawPath(PathParser.createPathFromPathData(FRECCE[t] ?: DRITTO) ?: Path(), Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5.2f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = -1 }) } } }
}

/**
 * Quello che PartiOra disegna da sé sopra la mappa dell'auto: velocità e limite, autovelox o curva in arrivo, area di servizio.
 * Sta nella parte che i riquadri di Android Auto lasciano libera, in basso a destra come nel cruscotto del telefono.
 */
internal class QuadroAuto(c: Context, private val m: Motore) : View(c) {
    var libera: Rect? = null; set(v) { field = v; invalidate() }
    var scuro = false; set(v) { if (field != v) { field = v; invalidate() } }
    private val d get() = resources.displayMetrics.density
    private val grosso: Typeface = c.resources.getFont(R.font.overpass_bold)
    private val medio: Typeface = c.resources.getFont(R.font.overpass_medium)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = grosso }

    override fun onDraw(c: Canvas) {
        val r = libera?.takeIf { it.width() > 60 && it.height() > 60 } ?: return
        t.typeface = medio; t.textAlign = Paint.Align.LEFT; t.textSize = 10 * d; t.color = if (scuro) 0xB0FFFFFF.toInt() else 0xB014202B.toInt(); c.drawText("© OpenStreetMap", r.left + 8 * d, r.bottom - 6 * d, t); t.typeface = grosso
        if (m.guida == null) return
        val s = m.stato; val lim = if (m.modo == "piedi") 0 else s?.limit ?: 0; val kmh = Math.round(m.velocita * 3.6).toInt(); val troppo = lim > 0 && kmh > lim + 5
        val alto = 58 * d; val margine = 10 * d; val fondo = r.bottom - margine; val destra = r.right - margine
        // velocità e limite
        t.textAlign = Paint.Align.CENTER; val largo = (if (lim > 0) 128 else 72) * d; val q = RectF(destra - largo, fondo - alto, destra, fondo)
        riquadro(c, q, if (troppo) ROSSO else if (scuro) 0xF01E242C.toInt() else 0xF5FFFFFF.toInt()); val x = q.left + 36 * d; val testo = if (troppo || scuro) -1 else 0xFF14202B.toInt()
        t.color = testo; t.textSize = 32 * d; c.drawText("$kmh", x, q.top + 34 * d, t); t.textSize = 13 * d; t.alpha = 200; c.drawText("km/h", x, q.top + 50 * d, t); t.alpha = 255
        if (lim > 0) { val cx = q.right - 32 * d; val cy = q.centerY(); p.style = Paint.Style.FILL; p.color = -1; c.drawCircle(cx, cy, 23 * d, p); p.style = Paint.Style.STROKE; p.strokeWidth = 5.5f * d; p.color = ROSSO; c.drawCircle(cx, cy, 20.5f * d, p); t.color = 0xFF14202B.toInt(); t.textSize = (if (lim > 99) 16 else 20) * d; c.drawText("$lim", cx, cy + t.textSize * .36f, t) }
        // quello che arriva: fra la curva e l'autovelox il più vicino, come sul telefono
        var su = q.top - 8 * d; val curva = m.pericoli.segno?.takeIf { y -> m.allerta.let { a -> a == null || y.tra <= a.tra } }; val a = m.allerta
        if (curva != null) su = avviso(c, r, su, destra, curva.titolo, curva.nota, GIALLO, 0xFF161A16.toInt())
        else if (a != null) su = avviso(c, r, su, destra, if (a.mobile) "Autovelox mobile segnalato" else "Autovelox", "tra " + NavEngine.shortDistance(a.tra.toDouble()) + if (a.limite > 0) ", limite ${a.limite}" else "", ROSSO, -1)
        m.area?.let { z -> su = avviso(c, r, su, destra, (if (z.nome.startsWith("Area", true)) z.nome else "Area ${z.nome}") + ", " + NavEngine.shortDistance(z.tra.toDouble()), z.prezzo, VERDE, -1, .82f) }
        if (m.stimata) avviso(c, r, su, destra, "Senza GPS: posizione stimata", "", if (scuro) 0xF01E242C.toInt() else 0xF5FFFFFF.toInt(), if (scuro) -1 else 0xFF14202B.toInt(), .8f)
    }
    private fun riquadro(c: Canvas, q: RectF, colore: Int) { p.style = Paint.Style.FILL; p.color = colore; p.setShadowLayer(5 * d, 0f, 2 * d, 0x50000000); c.drawRoundRect(q, 13 * d, 13 * d, p); p.clearShadowLayer() }
    /** Una scritta su uno o due righi, allineata a destra; se non c'è posto si stringe. Torna dove comincia, per metterne un'altra sopra. */
    private fun avviso(c: Canvas, r: Rect, fondo: Float, destra: Float, uno: String, due: String, colore: Int, testo: Int, scala: Float = 1f): Float {
        val max = r.width() - 20 * d; t.textAlign = Paint.Align.LEFT; var g = 17 * d * scala; t.textSize = g; val largo = maxOf(t.measureText(uno), t.measureText(due) * .86f) + 24 * d; if (largo > max) g *= max / largo; val h = (if (due.isEmpty()) 32 else 50) * d * scala
        val q = RectF(destra - minOf(largo, max), fondo - h, destra, fondo); if (q.top < r.top) return fondo; riquadro(c, q, colore); t.color = testo; t.textSize = g; c.drawText(uno, q.left + 12 * d, q.top + 21 * d * scala, t); if (due.isNotEmpty()) { t.textSize = g * .86f; c.drawText(due, q.left + 12 * d, q.top + 40 * d * scala, t) }
        return q.top - 7 * d
    }
    private companion object { const val ROSSO = 0xFFC8171E.toInt(); const val VERDE = 0xFF00703C.toInt(); const val GIALLO = 0xFFFFC21A.toInt() }
}
