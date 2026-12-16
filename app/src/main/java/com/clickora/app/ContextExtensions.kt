package com.clickora.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast

/**
 * Показывает Toast безопасно из фоновых корутин и AccessibilityService.
 * Сам показ всегда переносится на главный поток.
 */
fun Context.toastOnMain(text: String) {
    Handler(Looper.getMainLooper()).post {
        Toast.makeText(applicationContext, text, Toast.LENGTH_SHORT).show()
    }
}
