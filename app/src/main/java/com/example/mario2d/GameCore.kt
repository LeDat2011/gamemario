package com.example.mario2d

import android.content.Context

/** Độ khó dùng chung cho cả Menu và Game */
enum class Level { EASY, NORMAL, HARD }

/** Định dạng thời gian kiểu mm:ss.xx hoặc ss.xx */
fun formatTime(sec: Float): String {
    val s = kotlin.math.max(0f, sec)
    val mm = (s / 60f).toInt()
    val ss = (s % 60f)
    return if (mm > 0) "%d:%05.2f".format(mm, ss) else "%.2f s".format(ss)
}

/** Lưu & đọc Top 3 thời gian nhanh nhất cho từng level (SharedPreferences) */
object ScoreStore {
    private const val PREF = "mario_score_pref"
    private fun key(level: Level) = "scores_${level.name}" // CSV float

    fun getTopTimes(ctx: Context, level: Level): List<Float> {
        val str = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(key(level), "") ?: ""
        return str.split(',')
            .filter { it.isNotBlank() }
            .mapNotNull { it.toFloatOrNull() }
            .sorted()
            .take(3)
    }

    fun addTime(ctx: Context, level: Level, timeSec: Float) {
        val pref = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val cur = getTopTimes(ctx, level).toMutableList()
        cur.add(timeSec)
        val top3 = cur.sorted().take(3)
        pref.edit().putString(key(level), top3.joinToString(",")).apply()
    }

    fun getAllTimes(ctx: Context): List<Float> {
        val all = mutableListOf<Float>()
        Level.values().forEach { lvl -> all += getTopTimes(ctx, lvl) }
        return all
    }
}
