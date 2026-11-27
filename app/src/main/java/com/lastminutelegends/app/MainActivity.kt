package com.lastminutelegends.app

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {
    private lateinit var root: FrameLayout
    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar
    private lateinit var errorPanel: LinearLayout
    private lateinit var errorTitle: TextView
    private lateinit var errorMessage: TextView
    private lateinit var networkManager: NetworkManager
    private lateinit var webViewManager: WebViewManager
    private lateinit var downloadManager: DownloadManager
    private var isOnline = false
    private var pageErrorVisible = false
    private var pendingFileChooser: android.webkit.ValueCallback<Array<android.net.Uri>>? = null

    private val fileChooser = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        pendingFileChooser?.onReceiveValue(uris.takeIf { it.isNotEmpty() }?.toTypedArray())
        pendingFileChooser = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        createContent()

        downloadManager = DownloadManager(this)
        webViewManager = WebViewManager(
            context = this,
            webView = webView,
            onLoadingChanged = ::updateLoading,
            onPageError = ::showPageError,
            onFileChooser = ::openFileChooser,
            onDownload = { url, userAgent, mimeType ->
                downloadManager.enqueue(url, userAgent, mimeType) {
                    Toast.makeText(this, R.string.download_error, Toast.LENGTH_LONG).show()
                }
            },
        )
        webViewManager.configure()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else finish()
            }
        })

        networkManager = NetworkManager(this) { online ->
            runOnUiThread {
                val wasOnline = isOnline
                isOnline = online
                if (!online) showOfflineError()
                else if (!wasOnline && pageErrorVisible) updateErrorContent()
            }
        }

        val restored = savedInstanceState?.let { webView.restoreState(it) } != null
        if (!restored && networkManager.isOnline()) loadHomePage()
        else if (!restored) showOfflineError()
    }

    override fun onResume() {
        super.onResume()
        if (::networkManager.isInitialized) {
            networkManager.start()
            isOnline = networkManager.isOnline()
        }
    }

    override fun onPause() {
        if (::networkManager.isInitialized) networkManager.stop()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::webView.isInitialized) webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        pendingFileChooser?.onReceiveValue(null)
        pendingFileChooser = null
        if (::networkManager.isInitialized) networkManager.stop()
        if (::webView.isInitialized) {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }

    private fun createContent() {
        root = FrameLayout(this).apply { setBackgroundColor(getColor(R.color.splash_background)) }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(getColor(R.color.splash_background))
        }
        root.addView(webView)

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            progress = 0
            visibility = View.GONE
            contentDescription = getString(R.string.loading)
        }
        root.addView(progressBar, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(3),
            Gravity.TOP,
        ))

        createErrorPanel()
        setContentView(root)
        ViewCompat.requestApplyInsets(root)
    }

    private fun createErrorPanel() {
        errorPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(24), dp(32), dp(24))
            setBackgroundColor(getColor(R.color.splash_background))
            visibility = View.GONE
        }
        errorTitle = TextView(this).apply {
            text = getString(R.string.page_error_title)
            textSize = 22f
            setTextColor(getColor(R.color.white))
            gravity = Gravity.CENTER
        }
        errorMessage = TextView(this).apply {
            text = getString(R.string.page_error_message)
            textSize = 16f
            setTextColor(getColor(R.color.white))
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(20))
        }
        val retryButton = Button(this).apply {
            text = getString(R.string.retry)
            setOnClickListener {
                if (networkManager.isOnline()) loadHomePage() else showOfflineError()
            }
        }
        errorPanel.addView(errorTitle, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ))
        errorPanel.addView(errorMessage, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ))
        errorPanel.addView(retryButton)
        root.addView(errorPanel, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ))
    }

    private fun openFileChooser(
        params: WebChromeClient.FileChooserParams,
        callback: android.webkit.ValueCallback<Array<android.net.Uri>>,
    ): Boolean {
        pendingFileChooser?.onReceiveValue(null)
        pendingFileChooser = callback
        return try {
            val acceptedTypes = params.acceptTypes.filter { it.isNotBlank() }.toTypedArray()
            fileChooser.launch(acceptedTypes.ifEmpty { arrayOf("*/*") })
            true
        } catch (_: Exception) {
            pendingFileChooser?.onReceiveValue(null)
            pendingFileChooser = null
            false
        }
    }

    private fun loadHomePage() {
        pageErrorVisible = false
        errorPanel.visibility = View.GONE
        webView.visibility = View.VISIBLE
        webViewManager.load(HOME_URL)
    }

    private fun showOfflineError() {
        showError(getString(R.string.offline_title), getString(R.string.offline_message))
    }

    private fun showPageError() {
        if (!isOnline) showOfflineError()
        else showError(getString(R.string.page_error_title), getString(R.string.page_error_message))
    }

    private fun showError(title: String, message: String) {
        pageErrorVisible = true
        errorTitle.text = title
        errorMessage.text = message
        errorPanel.visibility = View.VISIBLE
        progressBar.visibility = View.GONE
    }

    private fun updateErrorContent() {
        if (isOnline) {
            errorTitle.text = getString(R.string.page_error_title)
            errorMessage.text = getString(R.string.page_error_message)
        } else {
            errorTitle.text = getString(R.string.offline_title)
            errorMessage.text = getString(R.string.offline_message)
        }
    }

    private fun updateLoading(loading: Boolean, value: Int) {
        progressBar.progress = value
        progressBar.isIndeterminate = value == 0
        progressBar.visibility = if (loading && !pageErrorVisible) View.VISIBLE else View.GONE
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val HOME_URL = "https://lastminutelegends.base44.app/"
    }
}
