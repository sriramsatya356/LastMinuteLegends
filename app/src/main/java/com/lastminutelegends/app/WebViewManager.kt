package com.lastminutelegends.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.View
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.ValueCallback
import android.widget.Toast

class WebViewManager(
    private val context: Context,
    private val webView: WebView,
    private val onLoadingChanged: (Boolean, Int) -> Unit,
    private val onPageError: () -> Unit,
    private val onFileChooser: (
        WebChromeClient.FileChooserParams,
        ValueCallback<Array<Uri>>,
    ) -> Boolean,
    private val onDownload: (String, String?, String?) -> Unit,
) {
    fun configure() {
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mediaPlaybackRequiresUserGesture = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onLoadingChanged(newProgress < 100, newProgress)
            }

            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams,
            ): Boolean {
                return onFileChooser(fileChooserParams, filePathCallback)
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                onLoadingChanged(true, 0)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                onLoadingChanged(false, 100)
                CookieManager.getInstance().flush()
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame) return false
                return routeUrl(request.url)
            }

            @Suppress("DEPRECATION")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url.isNullOrBlank()) return true
                return routeUrl(Uri.parse(url))
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: android.webkit.WebResourceError?,
            ) {
                if (request?.isForMainFrame == true) {
                    onLoadingChanged(false, 0)
                    onPageError()
                }
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                view?.visibility = View.INVISIBLE
                onLoadingChanged(false, 0)
                onPageError()
                return true
            }
        }

        webView.setDownloadListener { url, userAgent, _, mimeType, _ ->
            onDownload(url, userAgent, mimeType)
        }
    }

    fun load(url: String) {
        webView.loadUrl(url)
    }

    private fun routeUrl(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase()
        if (scheme == "https" && isTrustedWebHost(uri.host)) return false

        if (scheme == "https" || scheme == "mailto" || scheme == "tel") {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.page_error_message, Toast.LENGTH_SHORT).show()
            }
        }
        return true
    }

    private fun isTrustedWebHost(host: String?): Boolean {
        val normalized = host?.lowercase()?.trimEnd('.') ?: return false
        return normalized == "lastminutelegends.base44.app" ||
            normalized.endsWith(".base44.app") ||
            normalized == "base44.com" ||
            normalized.endsWith(".base44.com") ||
            normalized in AUTHENTICATION_HOSTS
    }

    private companion object {
        val AUTHENTICATION_HOSTS = setOf(
            "accounts.google.com",
            "appleid.apple.com",
            "login.microsoftonline.com",
            "github.com",
        )
    }
}
