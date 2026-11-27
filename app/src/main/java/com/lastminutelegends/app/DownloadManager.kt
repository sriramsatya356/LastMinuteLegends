package com.lastminutelegends.app

import android.app.DownloadManager as AndroidDownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil

class DownloadManager(private val context: Context) {
    fun enqueue(
        rawUrl: String,
        userAgent: String?,
        mimeType: String?,
        onRejected: () -> Unit,
    ) {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull()
        if (uri?.scheme != "https" || uri.host.isNullOrBlank()) {
            onRejected()
            return
        }

        val request = AndroidDownloadManager.Request(uri)
            .setTitle(URLUtil.guessFileName(rawUrl, null, mimeType))
            .setDescription(context.getString(R.string.app_name))
            .setNotificationVisibility(AndroidDownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                URLUtil.guessFileName(rawUrl, null, mimeType),
            )

        if (!userAgent.isNullOrBlank()) request.addRequestHeader("User-Agent", userAgent)
        CookieManager.getInstance().getCookie(rawUrl)?.let { request.addRequestHeader("Cookie", it) }

        runCatching {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as AndroidDownloadManager
            manager.enqueue(request)
        }.onFailure { onRejected() }
    }
}
