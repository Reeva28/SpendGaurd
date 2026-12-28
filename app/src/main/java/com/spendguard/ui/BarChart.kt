package com.spendguard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.spendguard.util.Money
import com.spendguard.util.Months
import java.time.YearMonth

/** Simple monthly bar chart drawn with Canvas (no chart library). */
@Composable
fun BarChart(
    data: List<Pair<YearMonth, Long>>,
    selected: YearMonth,
    barColor: Color = MaterialTheme.colorScheme.primary,
) {
    if (data.isEmpty()) return
    val max = (data.maxOf { it.second }).coerceAtLeast(1L)
    val primary = barColor
    val muted = barColor.copy(alpha = 0.30f)

    Column {
        Row(Modifier.fillMaxWidth()) {
            data.forEach { (_, v) ->
                Text(
                    if (v > 0) Money.compact(v) else "",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / data.size
            val barWidth = slot * 0.55f
            data.forEachIndexed { i, (month, value) ->
                val h = if (value == 0L) 2.dp.toPx() else (value.toFloat() / max) * size.height
                drawRoundRect(
                    color = if (month == selected) primary else muted,
                    topLeft = Offset(i * slot + (slot - barWidth) / 2, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            data.forEach { (m, _) ->
                Text(
                    Months.shortLabel(m),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
