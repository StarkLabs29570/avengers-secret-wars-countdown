package com.secretwars.countdown

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Responsive layout tiers for the widget.
 * All three preserve the exact same visual identity:
 * dark blurred background + single rounded glass panel + 5 serif columns.
 */
enum class WidgetSizeClass {
    COMPACT,
    STANDARD,
    EXPANDED;

    companion object {
        fun fromDp(widthDp: Int, heightDp: Int): WidgetSizeClass {
            return when {
                widthDp < 240 || heightDp < 95 -> COMPACT
                widthDp >= 360 && heightDp >= 145 -> EXPANDED
                else -> STANDARD
            }
        }
    }
}

/**
 * Renders the frosted glassmorphism countdown widget into a crisp Bitmap
 * for RemoteViews (and the companion screen preview).
 *
 * RemoteViews cannot render real Gaussian background blur, layered glass
 * reflections, or subtle edge illumination natively. Rendering at the exact
 * widget dimensions ensures zero cropping and faithful visual parity.
 */
object WidgetRenderer {

    private val LABELS = arrayOf("MONTHS", "DAYS", "HOURS", "MINUTES", "SECONDS")

    @Volatile
    private var cachedSourceBg: Bitmap? = null

    private fun getBackgroundBitmap(context: Context): Bitmap? {
        cachedSourceBg?.let {
            if (!it.isRecycled) return it
        }
        return try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.secret_wars_bg, opts)
            cachedSourceBg = bmp
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    fun render(
        context: Context,
        snapshot: CountdownCalculator.CountdownSnapshot,
        widthPx: Int,
        heightPx: Int,
        sizeClass: WidgetSizeClass
    ): Bitmap {
        val w = widthPx.coerceIn(320, 1400)
        val h = heightPx.coerceIn(140, 800)

        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val outerRadius = when (sizeClass) {
            WidgetSizeClass.COMPACT -> h * 0.14f
            WidgetSizeClass.STANDARD -> h * 0.13f
            WidgetSizeClass.EXPANDED -> h * 0.11f
        }.coerceIn(18f, 44f)

        val outerRect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val outerClip = Path().apply {
            addRoundRect(outerRect, outerRadius, outerRadius, Path.Direction.CW)
        }

        // 1. Clip to rounded widget frame
        canvas.save()
        canvas.clipPath(outerClip)

        // Base dark fill (fallback if asset missing)
        canvas.drawColor(Color.parseColor("#070A0F"))

        // 2. User-supplied background image (centerCrop + subtle blur)
        val bg = getBackgroundBitmap(context)
        if (bg != null) {
            val cropped = scaleCenterCrop(bg, w, h)
            val blurScale = 0.25f
            val smallW = max(16, (w * blurScale).roundToInt())
            val smallH = max(16, (h * blurScale).roundToInt())
            val downscaled = Bitmap.createScaledBitmap(cropped, smallW, smallH, true)
            val blurRadius = when (sizeClass) {
                WidgetSizeClass.COMPACT -> 4
                WidgetSizeClass.STANDARD -> 5
                WidgetSizeClass.EXPANDED -> 6
            }
            val blurredSmall = stackBlur(downscaled, blurRadius)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(blurredSmall, null, outerRect, paint)
            if (blurredSmall !== downscaled) blurredSmall.recycle()
            downscaled.recycle()
            if (cropped !== bg) cropped.recycle()
        }

        // 3. Dark readability overlay (keeps artwork recognizable)
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(
                    Color.argb(120, 4, 6, 10),
                    Color.argb(85, 6, 8, 12),
                    Color.argb(130, 3, 5, 9)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(outerRect, scrimPaint)

        // 4. Very subtle red illumination (left) & blue illumination (right)
        val edgeAlphaRed = if (sizeClass == WidgetSizeClass.EXPANDED) 42 else 34
        val edgeAlphaBlue = if (sizeClass == WidgetSizeClass.EXPANDED) 44 else 36

        val redGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.08f, h * 0.52f, w * 0.48f,
                intArrayOf(Color.argb(edgeAlphaRed, 220, 38, 38), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(outerRect, redGlow)

        val blueGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.92f, h * 0.48f, w * 0.48f,
                intArrayOf(Color.argb(edgeAlphaBlue, 37, 99, 235), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(outerRect, blueGlow)

        // 5. Inner rectangular glass countdown panel (moderate corners, NOT pill/capsule)
        val panelMarginX = when (sizeClass) {
            WidgetSizeClass.COMPACT -> w * 0.042f
            WidgetSizeClass.STANDARD -> w * 0.052f
            WidgetSizeClass.EXPANDED -> w * 0.060f
        }
        val panelHeight = when (sizeClass) {
            WidgetSizeClass.COMPACT -> (h * 0.64f).coerceAtMost(h - 24f)
            WidgetSizeClass.STANDARD -> (h * 0.54f).coerceAtMost(h - 40f)
            WidgetSizeClass.EXPANDED -> (h * 0.48f).coerceAtMost(h - 64f)
        }
        val panelTop = (h - panelHeight) / 2f
        val panelRect = RectF(panelMarginX, panelTop, w - panelMarginX, panelTop + panelHeight)
        val panelRadius = (panelHeight * 0.21f).coerceIn(14f, 34f)
        val panelPath = Path().apply {
            addRoundRect(panelRect, panelRadius, panelRadius, Path.Direction.CW)
        }

        // Translucent dark frosted glass fill
        val glassFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                panelRect.left, panelRect.top, panelRect.left, panelRect.bottom,
                intArrayOf(
                    Color.argb(46, 255, 255, 255),
                    Color.argb(30, 14, 18, 26),
                    Color.argb(44, 10, 14, 22)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(panelPath, glassFill)

        // Soft top-edge white glass reflection inside panel
        canvas.save()
        canvas.clipPath(panelPath)
        val reflectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                panelRect.left, panelRect.top, panelRect.left, panelRect.top + panelHeight * 0.36f,
                intArrayOf(Color.argb(34, 255, 255, 255), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(
            panelRect.left,
            panelRect.top,
            panelRect.right,
            panelRect.top + panelHeight * 0.36f,
            reflectionPaint
        )
        canvas.restore()

        // Thin crisp translucent white border around glass panel
        val panelBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (w / 480f).coerceIn(1.2f, 2.4f)
            shader = LinearGradient(
                panelRect.left, panelRect.top, panelRect.right, panelRect.bottom,
                intArrayOf(
                    Color.argb(130, 255, 225, 225),
                    Color.argb(105, 255, 255, 255),
                    Color.argb(130, 220, 235, 255)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(panelPath, panelBorder)

        // 6. Countdown content inside the glass panel
        val serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        val serifNormal = Typeface.create(Typeface.SERIF, Typeface.NORMAL)

        if (snapshot.isFinished) {
            drawFinishedMessage(canvas, panelRect, serifBold)
        } else {
            drawCountdownColumns(canvas, panelRect, snapshot, serifBold, serifNormal, sizeClass)
        }

        // Subtle outer widget frame stroke
        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (w / 320f).coerceIn(1.5f, 3.0f)
            color = Color.argb(65, 255, 255, 255)
        }
        canvas.drawRoundRect(
            outerRect.left + outerBorder.strokeWidth / 2f,
            outerRect.top + outerBorder.strokeWidth / 2f,
            outerRect.right - outerBorder.strokeWidth / 2f,
            outerRect.bottom - outerBorder.strokeWidth / 2f,
            outerRadius,
            outerRadius,
            outerBorder
        )

        canvas.restore()
        return output
    }

    private fun drawCountdownColumns(
        canvas: Canvas,
        panelRect: RectF,
        snapshot: CountdownCalculator.CountdownSnapshot,
        serifBold: Typeface,
        serifNormal: Typeface,
        sizeClass: WidgetSizeClass
    ) {
        val values = arrayOf(
            snapshot.formattedMonths(),
            snapshot.formattedDays(),
            snapshot.formattedHours(),
            snapshot.formattedMinutes(),
            snapshot.formattedSeconds()
        )

        val innerPadX = panelRect.width() * 0.022f
        val contentLeft = panelRect.left + innerPadX
        val contentWidth = panelRect.width() - innerPadX * 2f
        val colWidth = contentWidth / 5f
        val panelHeight = panelRect.height()

        // Scale typography so neither numbers nor labels ever clip
        val maxNumByHeight = panelHeight * when (sizeClass) {
            WidgetSizeClass.COMPACT -> 0.44f
            WidgetSizeClass.STANDARD -> 0.42f
            WidgetSizeClass.EXPANDED -> 0.40f
        }
        val maxNumByWidth = colWidth * 0.62f
        val numSize = min(maxNumByHeight, maxNumByWidth)

        val maxLabelByHeight = panelHeight * 0.145f
        val maxLabelByWidth = colWidth * 0.165f
        val labelSize = min(maxLabelByHeight, maxLabelByWidth).coerceAtLeast(10f)

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = serifBold
            textSize = numSize
            textAlign = Paint.Align.CENTER
            setShadowLayer(numSize * 0.08f, 0f, numSize * 0.03f, Color.argb(120, 0, 0, 0))
        }

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(238, 245, 247, 250)
            typeface = serifNormal
            textSize = labelSize
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.06f
            setShadowLayer(labelSize * 0.12f, 0f, 1f, Color.argb(110, 0, 0, 0))
        }

        // Measure vertical metrics to center number + label pair symmetrically
        val numBounds = Rect()
        numPaint.getTextBounds("08", 0, 2, numBounds)
        val labelBounds = Rect()
        labelPaint.getTextBounds("MINUTES", 0, 7, labelBounds)

        val gap = panelHeight * 0.105f
        val totalTextHeight = numBounds.height() + gap + labelBounds.height()
        val groupTop = panelRect.centerY() - totalTextHeight / 2f
        val numBaseline = groupTop + numBounds.height()
        val labelBaseline = numBaseline + gap + labelBounds.height()

        // Vertical separators between columns
        val sepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 255, 255, 255)
            strokeWidth = (panelRect.width() / 560f).coerceIn(1.2f, 2.2f)
            strokeCap = Paint.Cap.ROUND
        }
        val sepTop = panelRect.top + panelHeight * 0.14f
        val sepBottom = panelRect.bottom - panelHeight * 0.14f

        for (i in 0 until 5) {
            val centerX = contentLeft + colWidth * i + colWidth / 2f
            canvas.drawText(values[i], centerX, numBaseline, numPaint)
            canvas.drawText(LABELS[i], centerX, labelBaseline, labelPaint)

            if (i < 4) {
                val sepX = contentLeft + colWidth * (i + 1)
                canvas.drawLine(sepX, sepTop, sepX, sepBottom, sepPaint)
            }
        }
    }

    private fun drawFinishedMessage(
        canvas: Canvas,
        panelRect: RectF,
        serifBold: Typeface
    ) {
        val text = CountdownCalculator.FINISHED_MESSAGE
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = serifBold
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
            textSize = (panelRect.height() * 0.30f).coerceAtMost(panelRect.width() * 0.068f)
            setShadowLayer(8f, 0f, 2f, Color.argb(140, 0, 0, 0))
        }
        val fm = textPaint.fontMetrics
        val baseline = panelRect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, panelRect.centerX(), baseline, textPaint)
    }

    private fun scaleCenterCrop(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        val scale = max(targetWidth / srcW, targetHeight / srcH)
        val scaledW = scale * srcW
        val scaledH = scale * srcH
        val left = (targetWidth - scaledW) / 2f
        val top = (targetHeight - scaledH) / 2f

        val dest = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dest)
        val rect = RectF(left, top, left + scaledW, top + scaledH)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, null, rect, paint)
        return dest
    }

    /**
     * Lightweight StackBlur implementation (no RenderScript dependency,
     * works identically on Android 8 through Android 16+).
     */
    private fun stackBlur(sentBitmap: Bitmap, radius: Int): Bitmap {
        if (radius < 1) return sentBitmap
        val bitmap = sentBitmap.copy(sentBitmap.config ?: Bitmap.Config.ARGB_8888, true)

        val w = bitmap.width
        val h = bitmap.height
        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = radius + radius + 1

        val r = IntArray(wh)
        val g = IntArray(wh)
        val b = IntArray(wh)
        var rsum: Int
        var gsum: Int
        var bsum: Int
        var x: Int
        var y: Int
        var i: Int
        var p: Int
        var yp: Int
        var yi: Int
        var yw: Int
        val vmin = IntArray(max(w, h))

        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        for (idx in 0 until 256 * divsum) {
            dv[idx] = idx / divsum
        }

        yw = 0
        yi = 0

        val stack = Array(div) { IntArray(3) }
        var stackpointer: Int
        var stackstart: Int
        var sir: IntArray
        var rbs: Int
        val r1 = radius + 1
        var routsum: Int
        var goutsum: Int
        var boutsum: Int
        var rinsum: Int
        var ginsum: Int
        var binsum: Int

        y = 0
        while (y < h) {
            rinsum = 0; ginsum = 0; binsum = 0
            routsum = 0; goutsum = 0; boutsum = 0
            rsum = 0; gsum = 0; bsum = 0
            i = -radius
            while (i <= radius) {
                p = pix[yi + min(wm, max(i, 0))]
                sir = stack[i + radius]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                rbs = r1 - abs(i)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
                i++
            }
            stackpointer = radius

            x = 0
            while (x < w) {
                r[yi] = dv[rsum]
                g[yi] = dv[gsum]
                b[yi] = dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                stackstart = stackpointer - radius + div
                sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (y == 0) {
                    vmin[x] = min(x + radius + 1, wm)
                }
                p = pix[yw + vmin[x]]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]
                routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                rinsum -= sir[0]; ginsum -= sir[1]; binsum -= sir[2]
                yi++
                x++
            }
            yw += w
            y++
        }

        x = 0
        while (x < w) {
            rinsum = 0; ginsum = 0; binsum = 0
            routsum = 0; goutsum = 0; boutsum = 0
            rsum = 0; gsum = 0; bsum = 0
            yp = -radius * w
            i = -radius
            while (i <= radius) {
                yi = max(0, yp) + x
                sir = stack[i + radius]
                sir[0] = r[yi]; sir[1] = g[yi]; sir[2] = b[yi]
                rbs = r1 - abs(i)
                rsum += r[yi] * rbs
                gsum += g[yi] * rbs
                bsum += b[yi] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
                if (i < hm) yp += w
                i++
            }
            yi = x
            stackpointer = radius
            y = 0
            while (y < h) {
                pix[yi] = (0xff000000.toInt() and pix[yi]) or
                    (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                stackstart = stackpointer - radius + div
                sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (x == 0) {
                    vmin[y] = min(y + r1, hm) * w
                }
                p = x + vmin[y]
                sir[0] = r[p]; sir[1] = g[p]; sir[2] = b[p]
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer]
                routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                rinsum -= sir[0]; ginsum -= sir[1]; binsum -= sir[2]
                yi += w
                y++
            }
            x++
        }

        bitmap.setPixels(pix, 0, w, 0, 0, w, h)
        return bitmap
    }
}
