package com.wenbo.flownote.feature.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wenbo.flownote.core.stats.MemoStats
import com.wenbo.flownote.ui.theme.FlomoBackground
import com.wenbo.flownote.ui.theme.FlomoDivider
import com.wenbo.flownote.ui.theme.FlomoTagGreen
import com.wenbo.flownote.ui.theme.FlomoTextPrimary
import com.wenbo.flownote.ui.theme.FlomoTextSecondary

private val CellSize = 11.dp
private val CellGap = 3.dp
private val CellCorner = 2.dp

/**
 * flomo 式统计卡片：今日/本周/本月/今年四个计数 + GitHub 风格每日热力图。
 * 20 周 × 7 行、11dp 格子 + 3dp 间距 ≈ 277dp，在 360dp 抽屉宽度内。
 */
@Composable
fun MemoStatsCard(stats: MemoStats, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(FlomoBackground, RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            StatCell("今日", stats.todayCount, Modifier.weight(1f))
            StatCell("本周", stats.weekCount, Modifier.weight(1f))
            StatCell("本月", stats.monthCount, Modifier.weight(1f))
            StatCell("今年", stats.yearCount, Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))

        val weeks = stats.dailyCounts.chunked(7)
        // 月份标签：每列一个固定宽度槽位，列首日进入新月时标注（首列必标）
        Row(horizontalArrangement = Arrangement.spacedBy(CellGap)) {
            weeks.forEachIndexed { index, week ->
                val label = when {
                    index == 0 -> "${week.first().date.monthValue}月"
                    week.first().date.dayOfMonth <= 7 -> "${week.first().date.monthValue}月"
                    else -> null
                }
                Box(
                    modifier = Modifier.width(CellSize + CellGap).height(12.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    label?.let {
                        Text(
                            it,
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            color = FlomoTextSecondary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(CellGap)) {
            weeks.forEach { week ->
                Column(verticalArrangement = Arrangement.spacedBy(CellGap)) {
                    week.forEach { day ->
                        Box(
                            modifier = Modifier
                                .size(CellSize)
                                .clip(RoundedCornerShape(CellCorner))
                                .background(levelColor(day.count)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, count: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "$count",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = FlomoTextPrimary,
        )
        Text(label, fontSize = 10.sp, color = FlomoTextSecondary)
    }
}

/** 0 空 / 1 / 2-3 / 4-6 / ≥7 五档绿色。 */
private fun levelColor(count: Int) = when {
    count <= 0 -> FlomoDivider
    count == 1 -> FlomoTagGreen.copy(alpha = 0.30f)
    count <= 3 -> FlomoTagGreen.copy(alpha = 0.55f)
    count <= 6 -> FlomoTagGreen.copy(alpha = 0.80f)
    else -> FlomoTagGreen
}
