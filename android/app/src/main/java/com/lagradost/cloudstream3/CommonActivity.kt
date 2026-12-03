package com.lagradost.cloudstream3

import android.content.Context
import android.widget.Toast
import com.lagradost.api.Log

object CommonActivity {
    fun showToast(act: Context?, text: String, duration: Int = Toast.LENGTH_SHORT) {
        if (act == null) return
        Log.i("CloudStreamToast", text)
    }

    fun showToast(text: String, duration: Int = Toast.LENGTH_SHORT) {
        Log.i("CloudStreamToast", text)
    }
}
