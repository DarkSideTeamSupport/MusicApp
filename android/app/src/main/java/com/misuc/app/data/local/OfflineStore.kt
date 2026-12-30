package com.misuc.app.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import java.io.File

class OfflineStore(context: Context) {
    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "offline").also { it.mkdirs() }

    fun fileFor(trackId: String): File = File(dir, safeName(trackId))

    fun localUri(trackId: String): String? {
        val file = fileFor(trackId)
        return if (file.exists() && file.length() > 1024L) Uri.fromFile(file).toString() else null
    }

    fun isReady(trackId: String): Boolean = localUri(trackId) != null

    fun downloadedCount(): Int = dir.listFiles()?.count { it.isFile && !it.name.endsWith(".part") && it.length() > 1024L } ?: 0

    fun clear() {
        dir.listFiles()?.forEach { file -> file.delete() }
    }

    fun isWifi(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun safeName(trackId: String): String {
        return trackId.replace(Regex("[^A-Za-z0-9._-]"), "_")
    }
}
