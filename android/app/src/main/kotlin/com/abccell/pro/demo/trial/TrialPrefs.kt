package com.abccell.pro.demo.trial

import android.content.Context
import android.os.Build
import android.provider.Settings

/**
 * Huella de hardware del dispositivo para la prueba de 7 días, y la copia de
 * respaldo del registro en SharedPreferences (que no reinicia la prueba si se
 * borra el archivo local).
 */
object TrialPrefs {

    private const val PREFS = "abcell_trial"
    private const val KEY_TRIAL = "trial_json"
    private const val KEY_ENROLL = "enroll_json"

    fun hwidComponents(context: Context): List<String> {
        val androidId = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ANDROID_ID,
        ) ?: ""
        return listOf(
            androidId,
            Build.MODEL,
            Build.MANUFACTURER,
            Build.BRAND,
            Build.VERSION.INCREMENTAL,
        ).filter { it.isNotBlank() }
    }

    fun mirror(context: Context): Pair<String, String> {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return (sp.getString(KEY_TRIAL, "") ?: "") to
            (sp.getString(KEY_ENROLL, "") ?: "")
    }

    fun saveMirror(context: Context, trialJson: String, enrollJson: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TRIAL, trialJson)
            .putString(KEY_ENROLL, enrollJson)
            .apply()
    }
}
