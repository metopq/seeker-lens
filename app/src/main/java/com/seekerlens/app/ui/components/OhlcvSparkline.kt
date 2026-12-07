package com.seekerlens.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seekerlens.app.model.OhlcvCandle
import com.seekerlens.app.ui.theme.RiskDanger
import com.seekerlens.app.ui.theme.SolanaMint
import com.seekerlens.app.ui.theme.TextSecondary

@Composable
fun OhlcvSparkline(
    candles: List<OhlcvCandle>,
    modifier: Modifier = Modifier
) {
    if (candles.size < 2) {
        Text(
            text = "24h OHLCV chart data unavailable for this pool.",
            color = TextSecondary,
            fontSize = 12.sp
        )
        return
    }

    val closes = candles.map { it.close }
    val minVal = closes.minOrNull() ?: 0.0
    val maxVal = closes.maxOrNull() ?: 1.0
    val isUp = closes.last() >= closes.first()
    val strokeColor = if (isUp) SolanaMint else RiskDanger

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            val width = size.width
            val height = size.height
            val range = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
            val padY = height * 0.1f
            val usableH = height - padY * 2f

            val linePath = Path()
            val fillPath = Path()

            closes.forEachIndexed { index, value ->
                val x = (index.toFloat() / (closes.size - 1).coerceAtLeast(1)) * width
                val normY = ((value - minVal) / range).toFloat()
                val y = height - padY - (normY * usableH)

                if (index == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (index == closes.lastIndex) {
                    fillPath.lineTo(x, height)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(strokeColor.copy(alpha = 0.28f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = strokeColor,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "24h Low: ${Formatters.formatUsdPrice(minVal)}",
                color = TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = "24h High: ${Formatters.formatUsdPrice(maxVal)}",
                color = TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}
