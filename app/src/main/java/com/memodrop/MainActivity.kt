package com.memodrop

import android.media.MediaPlayer
import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

class MainActivity : AppCompatActivity() {

    private lateinit var canvas: HandwritingCanvas
    private var tearSound: MediaPlayer? = null
    private lateinit var billing: BillingManager
    private lateinit var adContainer: FrameLayout
    private lateinit var removeAds: TextView
    private lateinit var colorBar: LinearLayout
    private val penColors = intArrayOf(Color.BLACK, 0xFFD32F2F.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFFF2B600.toInt(), 0xFF6D4C41.toInt())
    private var adView: AdView? = null
    private lateinit var removeAdsRow: LinearLayout
    private lateinit var privacySettings: TextView
    private var consentDone = false
    private var canRequestAds = false
    private var privacyRequired = false
    private var adsRemoved = false
    private var stateApplied = false

    private companion object {
        const val TEST_DEVICE_ID = "BCB1D0C7B4DE8532FEE26216513D0A84"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, insets ->
            val bars: Insets = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

        canvas = findViewById(R.id.handwriting_canvas)
        tearSound = MediaPlayer.create(this, R.raw.tear_sound)
        canvas.onTearStartListener = ::playTearSound

        adContainer = findViewById(R.id.ad_banner_container)
        removeAdsRow = findViewById(R.id.remove_ads_row)
        privacySettings = findViewById(R.id.privacy_settings)
        removeAds = findViewById(R.id.remove_ads)
        colorBar = findViewById(R.id.color_bar)
        buildColorBar()
        billing = BillingManager(this, ::applyAdsRemoved) { price ->
            if (price != null) removeAds.text = getString(R.string.remove_ads, price)
        }
        removeAds.setOnClickListener { billing.purchase() }
        privacySettings.setOnClickListener {
            UserMessagingPlatform.showPrivacyOptionsForm(this) {}
        }
        applyAdsRemoved(BillingManager.isAdsRemoved(this))
        billing.start()
        requestConsent()

        canvas.loadFromStorage()
        if (!canvas.hasMemo()) canvas.startIntro()
    }

    private fun requestConsent() {
        val info = UserMessagingPlatform.getConsentInformation(this)
        val params = ConsentRequestParameters.Builder().apply {
            if (BuildConfig.DEBUG) setConsentDebugSettings(
                ConsentDebugSettings.Builder(this@MainActivity)
                    .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                    .apply { if (TEST_DEVICE_ID.isNotBlank()) addTestDeviceHashedId(TEST_DEVICE_ID) }
                    .build()
            )
        }.build()
        fun finish() {
            if (isDestroyed) return
            consentDone = true
            canRequestAds = info.canRequestAds()
            privacyRequired = info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            applyAdsRemoved(adsRemoved)
        }
        if (info.canRequestAds()) finish()
        info.requestConsentInfoUpdate(this, params,
            {
                if (isDestroyed) return@requestConsentInfoUpdate
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(this) { finish() }
            },
            { finish() }
        )
    }

    private fun applyAdsRemoved(removed: Boolean) {
        val changed = !stateApplied || removed != adsRemoved
        adsRemoved = removed
        stateApplied = true
        if (changed) {
            val vis = if (removed) View.GONE else View.VISIBLE
            adContainer.visibility = vis
            removeAdsRow.visibility = vis
            colorBar.visibility = if (removed) View.VISIBLE else View.GONE
            canvas.eraserMode = false
            canvas.penColor = if (removed) getSharedPreferences("MemoDrop", MODE_PRIVATE).getInt("pen_color", Color.BLACK) else Color.BLACK
            updateColorSelection()
        }
        privacySettings.visibility = if (!removed && privacyRequired) View.VISIBLE else View.GONE
        updateAdView()
    }

    private fun updateAdView() {
        if (adsRemoved) {
            adView?.destroy()
            adContainer.removeAllViews()
            adView = null
        } else if (adView == null && consentDone && canRequestAds) {
            MobileAds.initialize(this)
            adView = AdView(this).apply {
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this@MainActivity, (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()))
                adUnitId = getString(R.string.admob_banner_id)
                adContainer.addView(this, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
                loadAd(AdRequest.Builder().build())
            }
        }
    }

    private fun buildColorBar() {
        val d = resources.displayMetrics.density
        fun lp(w: Float, h: Float) = LinearLayout.LayoutParams((w * d).toInt(), (h * d).toInt()).apply { marginStart = (10 * d).toInt(); marginEnd = (10 * d).toInt() }
        penColors.forEach { color ->
            colorBar.addView(View(this).apply {
                tag = color
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
                layoutParams = lp(24f, 24f)
                setOnClickListener {
                    canvas.eraserMode = false
                    canvas.penColor = color
                    getSharedPreferences("MemoDrop", MODE_PRIVATE).edit().putInt("pen_color", color).apply()
                    updateColorSelection()
                }
            })
        }
        colorBar.addView(View(this).apply {
            tag = "eraser"
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 5 * d
                setColor(0xFFF4B6C2.toInt())
                setStroke((2 * d).toInt(), 0xFF8A8A8A.toInt())
            }
            layoutParams = lp(30f, 20f)
            setOnClickListener {
                canvas.eraserMode = true
                updateColorSelection()
            }
        })
    }

    private fun updateColorSelection() {
        for (i in 0 until colorBar.childCount) {
            val dot = colorBar.getChildAt(i)
            val selected = if (canvas.eraserMode) dot.tag == "eraser" else dot.tag == canvas.penColor
            dot.scaleX = if (selected) 1.3f else 1f
            dot.scaleY = dot.scaleX
            dot.alpha = if (selected) 1f else 0.6f
        }
    }

    private fun playTearSound() {
        tearSound?.let { if (it.isPlaying) it.seekTo(0) else it.start() }
    }

    override fun onResume() {
        super.onResume()
        adView?.resume()
        billing.refreshOwned()
    }

    override fun onPause() {
        adView?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        tearSound?.release()
        adView?.destroy()
        billing.end()
    }
}
