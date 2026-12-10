package com.telchar.codex.data

import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf

/** What you looked at recently, so the hall can offer it again. */
class JournalStore(context: Context) {
    private val prefs = context.getSharedPreferences("telchar_journal", Context.MODE_PRIVATE)

    private val _recent = mutableStateOf(prefs.getString("recent", "")!!.split(',').filter { it.isNotBlank() })
    val recent: State<List<String>> = _recent

    fun viewed(techniqueId: String) {
        val r = (listOf(techniqueId) + _recent.value.filter { it != techniqueId }).take(8)
        if (r == _recent.value) return
        _recent.value = r; prefs.edit().putString("recent", r.joinToString(",")).apply()
    }

}
