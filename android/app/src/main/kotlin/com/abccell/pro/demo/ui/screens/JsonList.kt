package com.abccell.pro.demo.ui.screens

import org.json.JSONArray

/**
 * El org.json de Android NO tiene `toList()` en JSONArray (solo el de
 * JSON.org de referencia lo tiene). Esta extensión lo proporciona para
 * convertir el resultado de `AbcellCore.callArray(...)` en una List.
 */
fun JSONArray.toList(): List<Any> = (0 until length()).map { get(it) }
