package org.onemusic.zionyasvan.logic.utils.playtime

/**
 * 统一的时长格式化。
 * 不足 60 分钟 → "X分钟"；达到 60 分钟 → "X小时YY分钟"（分钟补两位，如 2小时01分钟）。
 */
object PlayTimeFormat {

    fun of(totalMs: Long): String {
        if (totalMs <= 0L) return "0分钟"
        val totalMinutes = totalMs / 60_000L
        return if (totalMinutes < 60L) {
            "${totalMinutes}分钟"
        } else {
            val h = totalMinutes / 60L
            val m = totalMinutes % 60L
            "${h}小时${m.toString().padStart(2, '0')}分钟"
        }
    }

    /** 列表里用的短横线拼接形式：歌手 · 111分钟 */
    fun suffix(totalMs: Long): String = if (totalMs <= 0L) "" else " · " + of(totalMs)
}
