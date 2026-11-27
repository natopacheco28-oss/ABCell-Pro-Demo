package com.abccell.pro.demo.bridge

import com.chaquo.python.PyException
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Puente con el núcleo Python (facade `abcell_core` ejecutado por Chaquopy).
 * Todas las funciones devuelven JSON; las llamadas se hacen fuera del hilo
 * principal.
 */
object AbcellCore {

    private val module: PyObject by lazy { Python.getInstance().getModule("abcell_core") }

    fun init(
        dataDir: String,
        hwidComponents: List<String>,
        spTrial: String,
        spEnroll: String,
    ): JSONObject {
        val raw = module.callAttr(
            "init", dataDir, hwidComponents.toTypedArray(), spTrial, spEnroll,
        )
        return JSONObject(raw.toString())
    }

    private suspend fun invoke(function: String, vararg args: Any?): String =
        withContext(Dispatchers.IO) { module.callAttr(function, *args).toString() }

    suspend fun callObject(function: String, vararg args: Any?): JSONObject =
        JSONObject(invoke(function, *args))

    suspend fun callArray(function: String, vararg args: Any?): JSONArray =
        JSONArray(invoke(function, *args))

    suspend fun call(function: String, vararg args: Any?): String = invoke(function, *args)

    fun isTrialBlocked(e: Throwable): Boolean =
        e is PyException && e.message?.contains("TrialBlocked") == true

    fun blockedMessage(e: Throwable): String =
        (e as? PyException)?.message?.lines()
            ?.lastOrNull { it.isNotEmpty() }?.removePrefix("trial_android.TrialBlocked: ")
            ?: e.message ?: "La prueba no se pudo verificar."
}
