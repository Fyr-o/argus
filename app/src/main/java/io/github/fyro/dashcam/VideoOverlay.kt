package io.github.fyro.dashcam

import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.camera.core.CameraEffect
import androidx.camera.effects.Frame
import androidx.camera.effects.OverlayEffect

/**
 * Dessine la date, la vitesse et la position directement dans la vidéo
 * enregistrée (pas seulement à l'écran), en haut à droite de l'image.
 */
class VideoOverlay(
    private val fixProvider: () -> GpsFix?,
    onError: (Throwable) -> Unit,
) {
    val effect = OverlayEffect(
        CameraEffect.VIDEO_CAPTURE,
        0,
        Handler(Looper.getMainLooper()),
    ) { t ->
        Log.e("DashcamOverlay", "Incrustation impossible", t)
        onError(t)
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    private val stroke = Paint(fill).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    init {
        effect.setOnDrawListener { frame -> draw(frame); true }
    }

    private fun draw(frame: Frame) {
        val canvas = frame.overlayCanvas
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val w = frame.size.width.toFloat()
        val h = frame.size.height.toFloat()
        val rotation = frame.rotationDegrees
        canvas.save()
        // On se place dans le repère de l'image telle qu'elle sera lue (droite),
        // quelle que soit l'orientation du capteur.
        val (uprightW, uprightH) = when (rotation) {
            90 -> { canvas.translate(0f, h); canvas.rotate(-90f); h to w }
            180 -> { canvas.translate(w, h); canvas.rotate(180f); w to h }
            270 -> { canvas.translate(w, 0f); canvas.rotate(90f); h to w }
            else -> w to h
        }

        val textSize = uprightH / 24f
        fill.textSize = textSize
        stroke.textSize = textSize
        stroke.strokeWidth = textSize / 6f
        val margin = textSize * 0.8f
        val x = uprightW - margin
        var y = margin + textSize
        for (line in OverlayText.lines(System.currentTimeMillis(), fixProvider())) {
            canvas.drawText(line, x, y, stroke)
            canvas.drawText(line, x, y, fill)
            y += textSize * 1.3f
        }
        canvas.restore()
    }

    fun close() = effect.close()
}
