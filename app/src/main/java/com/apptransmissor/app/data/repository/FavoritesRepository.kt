package com.apptransmissor.app.data.repository

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * "Minha lista": ids de conteúdo favoritado, persistidos no aparelho.
 *
 * A Home mostra uma faixa **Minha lista** e as telas de detalhe têm um botão de
 * favoritar. Como o estado é um [StateFlow], a UI reage imediatamente.
 */
object FavoritesRepository {

    private const val PREFS = "apptransmissor_favorites"
    private const val KEY = "ids"

    private val _ids = MutableStateFlow<Set<String>>(emptySet())
    val ids: StateFlow<Set<String>> = _ids.asStateFlow()

    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _ids.value = prefs?.getStringSet(KEY, emptySet())?.toSet() ?: emptySet()
    }

    fun toggle(id: String) {
        val next = _ids.value.toMutableSet()
        if (!next.add(id)) next.remove(id)
        val snapshot = next.toSet()
        _ids.value = snapshot
        prefs?.edit()?.putStringSet(KEY, snapshot)?.apply()
    }

    fun isFavorite(id: String): Boolean = id in _ids.value
}
