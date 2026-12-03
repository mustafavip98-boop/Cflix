package com.ciflix.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.ciflix.app.ui.CifliXImageLoader
import com.lagradost.cloudstream3.CloudStreamHttpBridge
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class CifliXApplication : Application(), SingletonImageLoader.Factory {

    @Inject
    lateinit var okHttpClient: OkHttpClient

    override fun onCreate() {
        super.onCreate()
        CloudStreamHttpBridge.bindClient(okHttpClient)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return CifliXImageLoader.build(context, okHttpClient)
    }
}
