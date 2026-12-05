package com.example.focuslock

import android.content.Context

object FocusStore {
    private fun p(c: Context) = c.getSharedPreferences("focus", Context.MODE_PRIVATE)

    fun allowed(c: Context): Set<String> =
        p(c).getStringSet("allowed", emptySet()) ?: emptySet()

    fun setAllowed(c: Context, s: Set<String>) =
        p(c).edit().putStringSet("allowed", s.toSet()).apply()

    fun endTime(c: Context): Long = p(c).getLong("end", 0L)

    fun start(c: Context, minutes: Int) =
        p(c).edit().putLong("end", System.currentTimeMillis() + minutes * 60_000L).apply()

    fun isLocked(c: Context) = System.currentTimeMillis() < endTime(c)
}
