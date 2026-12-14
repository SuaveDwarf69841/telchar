package com.telchar.codex.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf

/**
 * Comfort settings: how much the app moves, glows, buzzes and celebrates. ADHD brains differ, so
 * the things that help one person focus (rewards, haptics) distract another, and each can be
 * switched off. Stored on the phone, read anywhere through Compose state.
 */
object Comfort {
    private var prefs: SharedPreferences? = null

    /** Hold looping and celebratory animation still, whatever the phone's own setting says. */
    val stillMotion = mutableStateOf(false)
    /** Text about 15% larger across the app. */
    val largeText = mutableStateOf(false)
    /** Drop the blueprint grid behind screens: a plain dark ground is less visual noise. */
    val plainBackground = mutableStateOf(false)
    /** A small buzz when you tick a step or a timer ends, so progress is felt as well as seen. */
    val haptics = mutableStateOf(true)
    /** EXP pops, achievement toasts and rank-up screens. Off means progress is still counted, quietly. */
    val rewards = mutableStateOf(true)
    /** After a forge session, suggest a short break, then call you back to the bench. */
    val breakNudges = mutableStateOf(true)

    private val all: Map<String, MutableState<Boolean>> get() = mapOf(
        "still" to stillMotion, "large" to largeText, "plain" to plainBackground,
        "haptics" to haptics, "rewards" to rewards, "breaks" to breakNudges,
    )

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.getSharedPreferences("telchar_comfort", Context.MODE_PRIVATE)
        prefs = p
        all.forEach { (k, s) -> s.value = p.getBoolean(k, s.value) }
    }

    fun set(state: MutableState<Boolean>, value: Boolean) {
        state.value = value
        val key = all.entries.firstOrNull { it.value === state }?.key ?: return
        prefs?.edit()?.putBoolean(key, value)?.apply()
    }

    /** Minutes to read a block of text at a relaxed 180 words a minute, never less than one. */
    fun readMinutes(words: Int): Int = maxOf(1, (words + 179) / 180)

    fun wordCount(texts: List<String>): Int = texts.sumOf { t -> t.split(Regex("\\s+")).count { it.isNotBlank() } }
}
