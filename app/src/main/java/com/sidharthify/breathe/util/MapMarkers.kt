// SPDX-License-Identifier: MIT
/*
 * MapMarkers.kt - Draws and caches the AQI bubbles shown on the map
 *
 * Copyright (C) 2026 The Breathe Open Source Project
 * Copyright (C) 2026 sidharthify <wednisegit@gmail.com>
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */


package com.sidharthify.breathe.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.DrawableCompat
import com.sidharthify.breathe.R

/**
 * Renders the round AQI bubbles for the map. Bitmaps are cached by what's
 * drawn on them, so a refresh where most numbers don't change costs nothing,
 * and the paints are made once instead of per marker.
 */
class MapMarkerIcons(context: Context) {
    data class Spec(
        val text: String,
        val fillColor: Int,
        val ringColor: Int,
        val diameterDp: Float,
        val showLiveDot: Boolean,
        // offline or spiking sensors get a badge instead of the live dot
        val status: SensorState? = null,
        // zones on modelled data get a dashed ring when they sit among real
        // sensors, so the two don't read the same. the fill stays solid
        // because a see through bubble shifts the AQI colour over the terrain
        val muted: Boolean = false,
        // how many bubbles were folded into this one, shown as a badge above 1
        val count: Int = 1,
    )

    private val density = context.resources.displayMetrics.density
    private val cache = LruCache<Spec, Bitmap>(96)

    private val offlineBadgeIcon: Drawable? =
        context.getDrawable(R.drawable.ic_sensor_offline_24)?.mutate()?.also {
            DrawableCompat.setTint(it, android.graphics.Color.WHITE)
        }
    private val spikeBadgeIcon: Drawable? =
        context.getDrawable(R.drawable.ic_sensor_spike_24)?.mutate()?.also {
            DrawableCompat.setTint(it, android.graphics.Color.WHITE)
        }

    // room around the circle for the drop shadow
    private val shadowPad = 4f * density

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }

    private val dashedRing = DashPathEffect(floatArrayOf(3f * density, 2.5f * density), 0f)

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun get(spec: Spec): Bitmap {
        cache.get(spec)?.let { return it }
        val bitmap = draw(spec)
        cache.put(spec, bitmap)
        return bitmap
    }

    private fun draw(spec: Spec): Bitmap {
        val diameter = spec.diameterDp * density
        val size = (diameter + shadowPad * 2).toInt()
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)

        val center = size / 2f
        val radius = diameter / 2f - ringPaint.strokeWidth / 2f
        val fillColor = if (spec.status != null) dimmed(spec.fillColor) else spec.fillColor

        // shadow sits a little low, like the bubble is floating over the map
        fillPaint.color = fillColor
        fillPaint.setShadowLayer(3f * density, 0f, 1f * density, 0x55000000)
        canvas.drawCircle(center, center, radius, fillPaint)
        fillPaint.clearShadowLayer()

        ringPaint.color = spec.ringColor
        ringPaint.pathEffect =
            if (spec.muted) {
                dashedRing
            } else {
                null
            }
        canvas.drawCircle(center, center, radius, ringPaint)
        ringPaint.pathEffect = null

        if (spec.text.isNotEmpty()) {
            // three digit readings need a smaller face to fit inside the ring
            val textScale =
                if (spec.text.length >= 3) {
                    0.36f
                } else {
                    0.42f
                }
            textPaint.textSize = diameter * textScale
            textPaint.color = readableTextColor(fillColor)
            val baseline = center - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(spec.text, center, baseline, textPaint)
        }

        if (spec.count > 1) {
            drawCountBadge(canvas, center, radius, diameter, spec)
        }

        if (spec.status != null) {
            drawStatusBadge(canvas, center, radius, diameter, spec)
        } else if (spec.showLiveDot) {
            val dotRadius = diameter * 0.15f
            val angle = Math.toRadians(-45.0)
            val dotX = center + (radius * kotlin.math.cos(angle)).toFloat()
            val dotY = center + (radius * kotlin.math.sin(angle)).toFloat()
            fillPaint.color = LIVE_GREEN
            canvas.drawCircle(dotX, dotY, dotRadius, fillPaint)
            val oldWidth = ringPaint.strokeWidth
            ringPaint.strokeWidth = 1.5f * density
            canvas.drawCircle(dotX, dotY, dotRadius, ringPaint)
            ringPaint.strokeWidth = oldWidth
        }

        return bitmap
    }

    // top right, in the same spot as the live dot, with the eye-off or bolt
    // glyph inside it
    private fun drawStatusBadge(
        canvas: Canvas,
        center: Float,
        radius: Float,
        diameter: Float,
        spec: Spec,
    ) {
        val badgeRadius = diameter * 0.24f
        val angle = Math.toRadians(-45.0)
        val badgeX = center + (radius * kotlin.math.cos(angle)).toFloat()
        val badgeY = center + (radius * kotlin.math.sin(angle)).toFloat()
        fillPaint.color = if (spec.status == SensorState.SPIKE) SPIKE_ORANGE else OFFLINE_GREY
        canvas.drawCircle(badgeX, badgeY, badgeRadius, fillPaint)

        val oldWidth = ringPaint.strokeWidth
        ringPaint.strokeWidth = 1.5f * density
        ringPaint.color = spec.ringColor
        ringPaint.pathEffect = null
        canvas.drawCircle(badgeX, badgeY, badgeRadius, ringPaint)
        ringPaint.strokeWidth = oldWidth

        val icon = if (spec.status == SensorState.SPIKE) spikeBadgeIcon else offlineBadgeIcon
        icon?.let {
            val iconSize = (badgeRadius * 1.15f).toInt()
            it.setBounds(
                (badgeX - iconSize / 2f).toInt(),
                (badgeY - iconSize / 2f).toInt(),
                (badgeX + iconSize / 2f).toInt(),
                (badgeY + iconSize / 2f).toInt(),
            )
            it.draw(canvas)
        }
    }

    // sits on the ring at the bottom right, opposite the live dot
    private fun drawCountBadge(
        canvas: Canvas,
        center: Float,
        radius: Float,
        diameter: Float,
        spec: Spec,
    ) {
        val badgeRadius = diameter * 0.2f
        val angle = Math.toRadians(45.0)
        val badgeX = center + (radius * kotlin.math.cos(angle)).toFloat()
        val badgeY = center + (radius * kotlin.math.sin(angle)).toFloat()
        fillPaint.color = spec.ringColor
        canvas.drawCircle(badgeX, badgeY, badgeRadius, fillPaint)
        textPaint.textSize = badgeRadius * 1.2f
        textPaint.color = readableTextColor(spec.ringColor)
        val baseline = badgeY - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(spec.count.toString(), badgeX, baseline, textPaint)
    }

    // grey sensor bubbles sit back so live ones stay the thing you notice
    private fun dimmed(color: Int): Int {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color, hsv)
        hsv[1] *= 0.55f
        hsv[2] *= 0.6f
        return android.graphics.Color.HSVToColor(hsv)
    }

    companion object {
        const val LIVE_GREEN = 0xFF4CAF50.toInt()
        const val NO_DATA_GREY = 0xFF9E9E9E.toInt()
        const val OFFLINE_GREY = 0xFF5F6368.toInt()
        const val SPIKE_ORANGE = 0xFFE8710A.toInt()

        fun readableTextColor(background: Int): Int = ComposeColor(background).onAqiColor().toArgb()
    }
}
