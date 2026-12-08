package com.jaryjay.defender.youtube

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.jaryjay.defender.core.YouTubeVideo
import com.jaryjay.defender.core.findYouTubeVideo

class PlayerActivity : ComponentActivity() {
    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val video = findYouTubeVideo(intent.dataString ?: intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
        if (video == null) {
            Toast.makeText(this, "Defender only opens single YouTube videos", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val container = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        webView = createWebView(container)
        container.addView(webView)
        setContentView(container)
        ViewCompat.setOnApplyWindowInsetsListener(webView) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            (view.layoutParams as FrameLayout.LayoutParams).setMargins(bars.left, bars.top, bars.right, bars.bottom)
            view.requestLayout()
            insets
        }
        play(video)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    override fun onPause() {
        super.onPause()
        isOpen = false
        if (::webView.isInitialized) webView.onPause()
    }

    override fun onResume() {
        super.onResume()
        isOpen = true
        if (::webView.isInitialized) webView.onResume()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(container: FrameLayout) = WebView(this).apply {
        setBackgroundColor(Color.BLACK)
        settings.javaScriptEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        webViewClient = StayOnVideo
        webChromeClient = FullScreen(container)
        addJavascriptInterface(Bridge(), "Defender")
    }

    private fun play(video: YouTubeVideo) {
        val origin = "https://$packageName"
        val html = assets.open("player.html").bufferedReader().use { it.readText() }
            .replace("VIDEO_ID", video.id)
            .replace("START", video.startSeconds.toString())
            .replace("ORIGIN", origin)
        webView.loadDataWithBaseURL(origin, html, "text/html", "utf-8", null)
    }

    private inner class Bridge {
        @JavascriptInterface
        fun close() = runOnUiThread { finish() }
    }

    private object StayOnVideo : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
            request.isForMainFrame || request.url.host != "www.youtube-nocookie.com"
    }

    private inner class FullScreen(private val container: FrameLayout) : WebChromeClient() {
        private val bars = WindowCompat.getInsetsController(window, container).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        private var video: View? = null
        private val exitOnBack = onBackPressedDispatcher.addCallback(enabled = false) { onHideCustomView() }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            video = view
            container.addView(view)
            bars.hide(WindowInsetsCompat.Type.systemBars())
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            exitOnBack.isEnabled = true
        }

        override fun onHideCustomView() {
            container.removeView(video ?: return)
            video = null
            bars.show(WindowInsetsCompat.Type.systemBars())
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            exitOnBack.isEnabled = false
        }
    }

    companion object {
        @Volatile var isOpen = false
            private set

        fun intent(context: Context, video: YouTubeVideo) = Intent(
            Intent.ACTION_VIEW,
            "https://youtu.be/${video.id}?t=${video.startSeconds}".toUri(),
            context,
            PlayerActivity::class.java,
        )
    }
}
