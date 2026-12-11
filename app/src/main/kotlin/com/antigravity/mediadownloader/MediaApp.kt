package com.antigravity.mediadownloader

import android.app.Application
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MediaApp : Application() {

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                YoutubeDL.getInstance().init(this@MediaApp)
                FFmpeg.getInstance().init(this@MediaApp)
                Log.d("MediaApp", "YoutubeDL and FFmpeg initialized successfully.")
            } catch (e: Exception) {
                Log.e("MediaApp", "Failed to initialize YoutubeDL / FFmpeg", e)
            }
        }
    }
}
