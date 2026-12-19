package com.ice2322.videodownloader

import android.app.Application
import android.util.Log
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class App : Application() {

    override fun onCreate() {
        super.onCreate()

        // youtubedl-android 초기화는 시간이 걸릴 수 있으므로(내장 python/ffmpeg 압축 해제)
        // 백그라운드 스레드에서 진행합니다.
        Thread {
            try {
                YoutubeDL.getInstance().init(this)
                FFmpeg.getInstance().init(this)
                Aria2c.getInstance().init(this)
                initialized = true
                Log.i(TAG, "youtubedl-android 초기화 완료")
            } catch (t: Throwable) {
                initError = t
                Log.e(TAG, "youtubedl-android 초기화 실패", t)
            } finally {
                latch.countDown()
            }
        }.start()
    }

    companion object {
        private const val TAG = "App"
        private val latch = CountDownLatch(1)

        @Volatile
        var initialized: Boolean = false
            private set

        @Volatile
        var initError: Throwable? = null
            private set

        /**
         * 초기화가 끝날 때까지(최대 [timeoutSeconds]초) 기다립니다.
         * UI 스레드가 아닌 백그라운드 스레드에서 호출하세요.
         */
        fun awaitInit(timeoutSeconds: Long = 120): Boolean {
            latch.await(timeoutSeconds, TimeUnit.SECONDS)
            return initialized
        }
    }
}
