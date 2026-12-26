package com.serkodesign.tepera.debug

import android.content.Context
import com.serkodesign.tepera.BuildConfig
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Остання помилка, що завершила застосунок, — лише в debug-збірках: тестові APK не шлють збоїв у Crashlytics, тож
 * показуємо їх на екрані тестувальника. Нікуди не передається.
 */
object CrashNote {
    private const val PREFS = "debug_crash_note"
    private const val KEY_TEXT = "text"
    private const val FRAMES = 6

    fun install(context: Context) {
        if (!BuildConfig.DEBUG) return
        val app = context.applicationContext
        val next = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val root = generateSequence(error) { it.cause }.last()
                val at = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM HH:mm:ss"))
                val text = "$at · ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n$root\n" +
                    root.stackTrace.take(FRAMES).joinToString("\n") { "  ${it.fileName}:${it.lineNumber} ${it.methodName}" }
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TEXT, text).commit()
            }
            next?.uncaughtException(thread, error)
        }
    }

    fun last(context: Context): String? = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TEXT, null)
}
