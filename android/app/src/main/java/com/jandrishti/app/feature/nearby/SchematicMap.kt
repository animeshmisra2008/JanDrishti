package com.jandrishti.app.feature.nearby

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.jandrishti.app.core.common.AppLocation
import com.jandrishti.app.core.designsystem.JdNavy
import com.jandrishti.app.core.designsystem.JdSlate
import com.jandrishti.app.core.designsystem.JdWhite
import com.jandrishti.app.core.designsystem.statusColors
import com.jandrishti.app.core.network.ReportSummary
import kotlin.math.cos
import kotlin.math.min

/**
 * Schematic (not a street basemap) map of nearby reports drawn with Compose Canvas.
 * No paid Maps SDK or API key is required; a real map provider can replace this composable later.
 */
@Composable
fun SchematicMap(
    reports: List<ReportSummary>,
    center: AppLocation,
    radiusM: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(380.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFFE8EEFA)),
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(380.dp)) {
            val w = size.width
            val h = size.height

            // Blocks
            val blockColor = Color(0xFFDDE6F7)
            for (row in 0..5) {
                for (col in 0..4) {
                    drawRoundRect(
                        color = blockColor,
                        topLeft = Offset(w * (0.05f + col * 0.19f), h * (0.06f + row * 0.155f)),
                        size = Size(w * 0.14f, h * 0.1f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
                    )
                }
            }

            // Roads
            val road = Color(0xFFF7F9FE)
            val roadStroke = Stroke(width = 14f, cap = StrokeCap.Round)
            drawLine(road, Offset(0f, h * 0.52f), Offset(w, h * 0.46f), strokeWidth = 16f)
            drawLine(road, Offset(w * 0.32f, 0f), Offset(w * 0.38f, h), strokeWidth = 14f)
            drawLine(road, Offset(w * 0.74f, 0f), Offset(w * 0.68f, h), strokeWidth = 10f)
            drawLine(Color(0xFFE2E9F8), Offset(0f, h * 0.82f), Offset(w, h * 0.78f), strokeWidth = roadStroke.width * 0.6f)

            // Radius ring
            val maxPx = min(w, h) * 0.42f
            drawCircle(
                color = JdNavy.copy(alpha = 0.12f),
                radius = maxPx,
                center = Offset(w / 2f, h / 2f),
                style = Stroke(width = 3f),
            )

            // Report markers
            reports.take(30).forEach { report ->
                val dxMeters = (report.longitude - center.longitude) * 111_320.0 * cos(Math.toRadians(center.latitude))
                val dyMeters = (report.latitude - center.latitude) * 110_540.0
                val scale = maxPx / radiusM.coerceAtLeast(100)
                val x = (w / 2f + (dxMeters * scale).toFloat()).coerceIn(18f, w - 18f)
                val y = (h / 2f - (dyMeters * scale).toFloat()).coerceIn(18f, h - 18f)
                val marker = statusColors(report.status).second
                drawCircle(color = JdWhite, radius = 13f, center = Offset(x, y))
                drawCircle(color = marker, radius = 9f, center = Offset(x, y))
            }

            // Current location pin
            drawCircle(color = JdWhite, radius = 17f, center = Offset(w / 2f, h / 2f))
            drawCircle(color = JdNavy, radius = 11f, center = Offset(w / 2f, h / 2f))
            val pin = Path().apply {
                moveTo(w / 2f - 7f, h / 2f + 8f)
                lineTo(w / 2f + 7f, h / 2f + 8f)
                lineTo(w / 2f, h / 2f + 22f)
                close()
            }
            drawPath(pin, color = JdNavy)
        }

        Surface(
            modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
            shape = RoundedCornerShape(50),
            color = JdWhite.copy(alpha = 0.92f),
        ) {
            Text(
                text = "Schematic map · ${reports.size} reports",
                style = MaterialTheme.typography.labelSmall,
                color = JdSlate,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
            shape = RoundedCornerShape(50),
            color = JdWhite.copy(alpha = 0.92f),
        ) {
            Text(
                text = "${center.label} · ${radiusM / 1000.0} km radius",
                style = MaterialTheme.typography.labelSmall,
                color = JdSlate,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}
