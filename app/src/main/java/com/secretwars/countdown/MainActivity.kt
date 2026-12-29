package com.secretwars.countdown

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat

/**
 * Lightweight single-screen companion app for the home-screen widget.
 *
 * Displays:
 * - A live, second-by-second preview of the exact widget renderer
 * - A button to pin the widget directly to the home screen (when launcher supports it)
 * - Short instructions for adding it through the Android widget picker
 */
class MainActivity : AppCompatActivity() {

    private lateinit var previewImage: ImageView
    private lateinit var addWidgetButton: Button
    private lateinit var instructionsText: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            renderPreview()
            val delayMs = 1000L - (System.currentTimeMillis() % 1000L)
            handler.postDelayed(this, delayMs.coerceIn(100L, 1000L))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        previewImage = findViewById(R.id.preview_widget_image)
        addWidgetButton = findViewById(R.id.btn_add_widget)
        instructionsText = findViewById(R.id.txt_instructions)

        addWidgetButton.setOnClickListener {
            requestPinWidget()
        }

        val manager = AppWidgetManager.getInstance(this)
        val canPin = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            manager.isRequestPinAppWidgetSupported
        addWidgetButton.visibility = if (canPin) View.VISIBLE else View.GONE

        renderPreview()
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tickRunnable)
    }

    private fun renderPreview() {
        val snapshot = CountdownCalculator.calculate()
        val widthPx = previewImage.width.takeIf { it > 0 } ?: 960
        val heightPx = (widthPx * 0.46f).toInt().coerceIn(360, 520)

        val bitmap = WidgetRenderer.render(
            context = this,
            snapshot = snapshot,
            widthPx = widthPx,
            heightPx = heightPx,
            sizeClass = WidgetSizeClass.STANDARD
        )
        previewImage.setImageBitmap(bitmap)

        previewImage.contentDescription = if (snapshot.isFinished) {
            getString(R.string.widget_description_finished)
        } else {
            getString(
                R.string.widget_description_active,
                snapshot.months,
                snapshot.days,
                snapshot.hours,
                snapshot.minutes,
                snapshot.seconds
            )
        }
    }

    private fun requestPinWidget() {
        val appWidgetManager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, SecretWarsWidgetProvider::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            appWidgetManager.isRequestPinAppWidgetSupported
        ) {
            val requested = appWidgetManager.requestPinAppWidget(provider, null, null)
            if (!requested) {
                Toast.makeText(
                    this,
                    R.string.pin_widget_manual_hint,
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            Toast.makeText(
                this,
                R.string.pin_widget_manual_hint,
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
