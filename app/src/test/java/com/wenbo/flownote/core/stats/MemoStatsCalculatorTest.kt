package com.wenbo.flownote.core.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

class MemoStatsCalculatorTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisOf(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `今日计数含当天零点`() {
        val now = LocalDateTime.of(2026, 11, 6, 10, 55)
        val stats = MemoStatsCalculator.compute(
            listOf(millisOf(2026, 11, 6, 0, 0), millisOf(2026, 11, 5, 23, 59)),
            now, zone,
        )
        assertEquals(1, stats.todayCount)
    }

    @Test
    fun `本周从周一起算`() {
        // 2026-11-04 是周三；11-02 是本周周一，11-01 是上周日
        val now = LocalDateTime.of(2026, 11, 4, 12, 0)
        val stats = MemoStatsCalculator.compute(
            listOf(millisOf(2026, 11, 2, 0, 0), millisOf(2026, 11, 1, 23, 59)),
            now, zone,
        )
        assertEquals(1, stats.weekCount)
    }

    @Test
    fun `周日属于本周而上周日不算`() {
        // 2026-11-08 是周日；上周日是 11-01
        val now = LocalDateTime.of(2026, 11, 8, 10, 0)
        val thisSunday = MemoStatsCalculator.compute(listOf(millisOf(2026, 11, 8, 9, 0)), now, zone)
        assertEquals(1, thisSunday.weekCount)
        val lastSunday = MemoStatsCalculator.compute(listOf(millisOf(2026, 11, 1, 23, 0)), now, zone)
        assertEquals(0, lastSunday.weekCount)
    }

    @Test
    fun `本月从1号开始`() {
        val now = LocalDateTime.of(2026, 11, 6, 10, 55)
        val stats = MemoStatsCalculator.compute(
            listOf(millisOf(2026, 11, 1, 0, 0), millisOf(2026, 10, 31, 23, 59)),
            now, zone,
        )
        assertEquals(1, stats.monthCount)
    }

    @Test
    fun `今年跨年边界`() {
        val now = LocalDateTime.of(2026, 11, 6, 10, 55)
        val stats = MemoStatsCalculator.compute(
            listOf(millisOf(2026, 1, 1, 0, 0), millisOf(2025, 12, 31, 23, 59)),
            now, zone,
        )
        assertEquals(1, stats.yearCount)
    }

    @Test
    fun `热力图首列对齐周一`() {
        val now = LocalDateTime.of(2026, 11, 6, 10, 55)
        val stats = MemoStatsCalculator.compute(emptyList(), now, zone, weeks = 20)
        assertEquals(DayOfWeek.MONDAY, stats.dailyCounts.first().date.dayOfWeek)
        assertEquals(java.time.LocalDate.of(2026, 6, 22), stats.dailyCounts.first().date)
        // (20-1)*7 + 周五(索引4) + 1 = 138
        assertEquals(138, stats.dailyCounts.size)
        assertEquals(java.time.LocalDate.of(2026, 11, 6), stats.dailyCounts.last().date)
    }

    @Test
    fun `未来时间戳计入今日但不进热力图`() {
        val now = LocalDateTime.of(2026, 11, 6, 10, 55)
        val stats = MemoStatsCalculator.compute(listOf(millisOf(2026, 11, 7, 8, 0)), now, zone)
        assertEquals(1, stats.todayCount)
        assertTrue(stats.dailyCounts.none { it.date > now.toLocalDate() })
    }

    @Test
    fun `时区决定日期归属`() {
        // 2026-11-07 06:00 上海时间 == 2026-11-06 22:00 UTC
        val epoch = millisOf(2026, 11, 7, 6, 0)
        val shanghai = MemoStatsCalculator.compute(
            listOf(epoch), LocalDateTime.of(2026, 11, 7, 10, 0), zone,
        )
        assertEquals(1, shanghai.todayCount)
        val utc = MemoStatsCalculator.compute(
            listOf(epoch), LocalDateTime.of(2026, 11, 7, 10, 0), ZoneId.of("UTC"),
        )
        assertEquals(0, utc.todayCount)
        assertTrue(utc.dailyCounts.any { it.date == java.time.LocalDate.of(2026, 11, 6) && it.count == 1 })
    }

    @Test
    fun `空列表全为0`() {
        val now = LocalDateTime.of(2026, 11, 6, 10, 55)
        val stats = MemoStatsCalculator.compute(emptyList(), now, zone)
        assertEquals(0, stats.todayCount)
        assertEquals(0, stats.weekCount)
        assertEquals(0, stats.monthCount)
        assertEquals(0, stats.yearCount)
        assertTrue(stats.dailyCounts.all { it.count == 0 })
    }

    @Test
    fun `窗口跨年包含去年日期`() {
        val now = LocalDateTime.of(2026, 1, 3, 10, 0)
        val stats = MemoStatsCalculator.compute(emptyList(), now, zone, weeks = 2)
        assertEquals(java.time.LocalDate.of(2025, 12, 22), stats.dailyCounts.first().date)
        assertTrue(stats.dailyCounts.any { it.date.year == 2025 })
        assertFalse(stats.dailyCounts.any { it.date > now.toLocalDate() })
    }
}
