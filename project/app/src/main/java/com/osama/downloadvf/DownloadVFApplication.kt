package com.osama.downloadvf

import android.app.Application
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.osama.downloadvf.data.DownloadCenter
import com.yausername.youtubedl_android.YoutubeDL

class DownloadVFApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DownloadCenter.initialize(this)
        try {
            YoutubeDL.getInstance().init(this)
            FFmpeg.getInstance().init(this)
        } catch (error: Exception) {
            Log.e("DownloadVF", "Failed to initialize the download engine", error)
        }
    }
}
