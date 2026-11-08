package com.wenbo.flownote.core.stats

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 侧边栏统计：四个计数 + 热力图逐日计数（周一为一周起点）。 */
data class MemoStats(
    val todayCount: Int,
    val weekCount: Int,
    val monthCount: Int,
    val yearCount: Int,
    /** 自窗口首周（周一）起按天升序；最后一周可能不足 7 天（截止今天）。 */
    val dailyCounts: List<DailyCount>,
) {
    data class DailyCount(val date: LocalDate, val count: Int)
}

/**
 * 纯 JVM 统计计算（无 Android 依赖），可注入 now/zone 便于测试。
 * 四个计数只设下界（无上界）：时钟偏差的未来时间戳仍计入今日/本周等总数；
 * 热力图则丢弃未来日期，保证格子窗口固定。
 */
object MemoStatsCalculator {

    const val DEFAULT_WEEKS = 20

    fun compute(
        createdAtEpochMillis: List<Long>,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
        weeks: Int = DEFAULT_WEEKS,
    ): MemoStats {
        val today = now.toLocalDate()
        val todayIdx = today.dayOfWeek.value - 1 // Mon=0 .. Sun=6

        fun startMillis(date: LocalDate): Long =
            date.atStartOfDay(zone).toInstant().toEpochMilli()

        val todayStart = startMillis(today)
        val weekStart = startMillis(today.minusDays(todayIdx.toLong()))
        val monthStart = startMillis(today.withDayOfMonth(1))
        val yearStart = startMillis(today.withDayOfYear(1))

        val windowStart = today.minusWeeks((weeks - 1).toLong()).minusDays(todayIdx.toLong())

        val byDate = createdAtEpochMillis.groupBy { millis ->
            Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        }
        val days = ChronoUnit.DAYS.between(windowStart, today).toInt() + 1
        val dailyCounts = (0 until days).map { offset ->
            val date = windowStart.plusDays(offset.toLong())
            MemoStats.DailyCount(date, byDate[date]?.size ?: 0)
        }

        return MemoStats(
            todayCount = createdAtEpochMillis.count { it >= todayStart },
            weekCount = createdAtEpochMillis.count { it >= weekStart },
            monthCount = createdAtEpochMillis.count { it >= monthStart },
            yearCount = createdAtEpochMillis.count { it >= yearStart },
            dailyCounts = dailyCounts,
        )
    }
}
