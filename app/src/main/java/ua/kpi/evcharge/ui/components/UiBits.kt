package ua.kpi.evcharge.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import ua.kpi.evcharge.domain.StationStatus

fun statusColor(status: String): Color = when (status) {
    StationStatus.FREE -> Color(0xFF0F6E56)
    StationStatus.CHARGING -> Color(0xFFB86E00)
    StationStatus.BUSY -> Color(0xFF1B3A4B)
    StationStatus.FAULT -> Color(0xFFB42318)
    else -> Color.Gray
}

@Composable
fun PowerChart(points: List<Float>, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        drawLine(
            color = Color(0xFFD9E2DC),
            start = Offset(0f, size.height - 1f),
            end = Offset(size.width, size.height - 1f),
            strokeWidth = 2f
        )
        if (points.size < 2) return@Canvas
        val max = points.max().coerceAtLeast(1f)
        val step = size.width / (points.size - 1)
        val path = Path()
        points.forEachIndexed { index, value ->
            val x = index * step
            val y = size.height - (value / max) * (size.height - 8f)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = Color(0xFF0F6E56),
            style = Stroke(width = 5f, cap = StrokeCap.Round)
        )
    }
}
