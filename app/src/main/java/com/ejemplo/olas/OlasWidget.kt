package com.ejemplo.olas

import android.app.PendingIntent
import android.app.usage.NetworkStatsManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.ConnectivityManager
import android.widget.RemoteViews
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

// Cambia estos límites (en GB) por los de tu plan
private const val LIMITE_WIFI = 100.0
private const val LIMITE_MOVIL = 20.0

class OlasWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        val wifi = gb(c, ConnectivityManager.TYPE_WIFI)
        val movil = gb(c, ConnectivityManager.TYPE_MOBILE)
        val v = RemoteViews(c.packageName, R.layout.widget)
        intArrayOf(R.id.f0, R.id.f1, R.id.f2, R.id.f3, R.id.f4, R.id.f5)
            .forEachIndexed { i, id -> v.setImageViewBitmap(id, dibujar(wifi, movil, i / 6.0)) }
        val tocar = Intent(c, OlasWidget::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        v.setOnClickPendingIntent(R.id.flipper, PendingIntent.getBroadcast(
            c, 0, tocar, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        m.updateAppWidget(ids, v)
    }

    // Consumo desde el día 1 del mes; null si falta el permiso
    private fun gb(c: Context, tipo: Int): Double? = try {
        val inicio = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val s = c.getSystemService(NetworkStatsManager::class.java)
        val b = s.querySummaryForDevice(tipo, null, inicio, System.currentTimeMillis())
        (b.rxBytes + b.txBytes) / 1e9
    } catch (e: Exception) { null }

    private fun dibujar(wifi: Double?, movil: Double?, fase: Double): Bitmap {
        val bmp = Bitmap.createBitmap(400, 360, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.parseColor("#10141F")
        cv.drawRoundRect(0f, 0f, 400f, 360f, 44f, 44f, p)
        tanque(cv, p, 24f, "Wi-Fi", wifi, LIMITE_WIFI, "#1D6FB8", fase)
        tanque(cv, p, 210f, "Móvil", movil, LIMITE_MOVIL, "#A85A12", fase + 0.5)
        return bmp
    }

    private fun tanque(cv: Canvas, p: Paint, x: Float, nombre: String, gb: Double?,
                       limite: Double, color: String, fase: Double) {
        val r = RectF(x, 24f, x + 166f, 336f)
        cv.save()
        cv.clipPath(Path().apply { addRoundRect(r, 32f, 32f, Path.Direction.CW) })
        p.color = Color.parseColor("#232B40"); cv.drawRect(r, p)
        val nivel = ((gb ?: 0.0) / limite).coerceIn(0.05, 0.95)
        val y = r.bottom - r.height() * nivel.toFloat()
        val ola = Path().apply {
            moveTo(r.left, r.bottom)
            for (i in 0..166 step 2) lineTo(r.left + i, y + 9f * sin(2 * PI * (i / 166.0 + fase)).toFloat())
            lineTo(r.right, r.bottom); close()
        }
        p.color = Color.parseColor(color); cv.drawPath(ola, p)
        cv.restore()
        p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER
        p.textSize = 26f; cv.drawText(nombre, r.centerX(), 68f, p)
        p.textSize = 34f
        cv.drawText(if (gb == null) "Sin permiso" else "%.1f GB".format(gb), r.centerX(), 112f, p)
    }

    companion object {
        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, OlasWidget::class.java))
            if (ids.isNotEmpty()) OlasWidget().onUpdate(c, m, ids)
        }
    }
}
