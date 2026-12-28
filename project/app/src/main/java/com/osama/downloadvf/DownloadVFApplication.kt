package com.osama.downloadvf

import android.app.Application
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.osama.downloadvf.data.DownloadCenter
import com.osama.downloadvf.data.YtDlpMaintenance
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DownloadVFApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DownloadCenter.initialize(this)
        try {
            YoutubeDL.getInstance().init(this)
            FFmpeg.getInstance().init(this)
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { YtDlpMaintenance.updateIfDue(this@DownloadVFApplication) }
                    .onFailure { Log.w("DownloadVF", "yt-dlp automatic update failed; keeping the installed version.", it) }
            }
        } catch (error: Exception) {
            Log.e("DownloadVF", "Failed to initialize the download engine", error)
        }
    }
}
