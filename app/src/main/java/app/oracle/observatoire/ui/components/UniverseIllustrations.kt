package app.oracle.observatoire.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import app.oracle.observatoire.ui.theme.OracleColors

/**
 * Illustrations vectorielles géométriques intégrées pour chacun des 6 univers
 * (sans texte ni emoji), avec visuel neutre par défaut si une catégorie est inconnue.
 */
@Composable
fun UniverseIllustration(
    illustrationKey: String,
    modifier: Modifier = Modifier,
    tint: Color = OracleColors.CardInk
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val inkSoft = tint.copy(alpha = 0.14f)
        val inkMid = tint.copy(alpha = 0.28f)
        val inkStrong = tint.copy(alpha = 0.85f)
        val strokeWidth = (w * 0.025f).coerceAtLeast(3f)

        when (illustrationKey) {
            "ringed_planet" -> {
                val center = Offset(w * 0.56f, h * 0.5f)
                val radius = minOf(w, h) * 0.28f
                rotate(-18f, pivot = center) {
                    drawOval(
                        color = inkSoft,
                        topLeft = Offset(center.x - radius * 1.75f, center.y - radius * 0.44f),
                        size = Size(radius * 3.5f, radius * 0.88f)
                    )
                }
                drawCircle(color = inkMid, radius = radius, center = center)
                drawCircle(
                    color = inkStrong,
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )
                rotate(-18f, pivot = center) {
                    drawArc(
                        color = inkStrong,
                        startAngle = -15f,
                        sweepAngle = 210f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius * 1.75f, center.y - radius * 0.44f),
                        size = Size(radius * 3.5f, radius * 0.88f),
                        style = Stroke(width = strokeWidth * 1.15f, cap = StrokeCap.Round)
                    )
                }
                drawCircle(color = inkStrong, radius = radius * 0.14f, center = Offset(w * 0.2f, h * 0.26f))
            }

            "monument_columns" -> {
                val baseY = h * 0.84f
                val topY = h * 0.26f
                drawRoundRect(
                    color = inkMid,
                    topLeft = Offset(w * 0.14f, topY - h * 0.08f),
                    size = Size(w * 0.72f, h * 0.08f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val colWidth = w * 0.12f
                listOf(0.22f, 0.44f, 0.66f).forEach { xFrac ->
                    drawRoundRect(
                        color = inkSoft,
                        topLeft = Offset(w * xFrac, topY),
                        size = Size(colWidth, baseY - topY),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                    drawRoundRect(
                        color = inkStrong,
                        topLeft = Offset(w * xFrac, topY),
                        size = Size(colWidth, baseY - topY),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = strokeWidth)
                    )
                }
                drawLine(
                    color = inkStrong,
                    start = Offset(w * 0.1f, baseY),
                    end = Offset(w * 0.9f, baseY),
                    strokeWidth = strokeWidth * 1.2f,
                    cap = StrokeCap.Round
                )
            }

            "prism" -> {
                val prismPath = Path().apply {
                    moveTo(w * 0.5f, h * 0.14f)
                    lineTo(w * 0.82f, h * 0.8f)
                    lineTo(w * 0.18f, h * 0.8f)
                    close()
                }
                val facetPath = Path().apply {
                    moveTo(w * 0.5f, h * 0.14f)
                    lineTo(w * 0.82f, h * 0.8f)
                    lineTo(w * 0.5f, h * 0.68f)
                    close()
                }
                drawPath(prismPath, color = inkSoft)
                drawPath(facetPath, color = inkMid)
                drawPath(prismPath, color = inkStrong, style = Stroke(width = strokeWidth))
                drawLine(
                    color = inkStrong,
                    start = Offset(w * 0.5f, h * 0.14f),
                    end = Offset(w * 0.5f, h * 0.68f),
                    strokeWidth = strokeWidth
                )
                drawLine(
                    color = inkStrong,
                    start = Offset(w * 0.06f, h * 0.54f),
                    end = Offset(w * 0.32f, h * 0.48f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = inkStrong,
                    start = Offset(w * 0.68f, h * 0.46f),
                    end = Offset(w * 0.94f, h * 0.36f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = inkMid,
                    start = Offset(w * 0.7f, h * 0.54f),
                    end = Offset(w * 0.94f, h * 0.58f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            }

            "lake_eclipse" -> {
                val horizonY = h * 0.58f
                val sunCenter = Offset(w * 0.5f, h * 0.38f)
                val sunR = minOf(w, h) * 0.22f
                drawCircle(color = inkSoft, radius = sunR * 1.28f, center = sunCenter)
                drawCircle(color = inkStrong, radius = sunR, center = sunCenter)
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f),
                    radius = sunR * 0.72f,
                    center = Offset(sunCenter.x + sunR * 0.22f, sunCenter.y - sunR * 0.08f)
                )
                drawLine(
                    color = inkStrong,
                    start = Offset(w * 0.12f, horizonY),
                    end = Offset(w * 0.88f, horizonY),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                listOf(0.67f to 0.58f, 0.76f to 0.42f, 0.85f to 0.26f).forEach { (yF, widthF) ->
                    val half = w * widthF / 2f
                    drawLine(
                        color = inkMid,
                        start = Offset(w * 0.5f - half, h * yF),
                        end = Offset(w * 0.5f + half, h * yF),
                        strokeWidth = strokeWidth * 1.1f,
                        cap = StrokeCap.Round
                    )
                }
            }

            "cloud_volcano" -> {
                val mountainPath = Path().apply {
                    moveTo(w * 0.14f, h * 0.84f)
                    lineTo(w * 0.41f, h * 0.36f)
                    lineTo(w * 0.59f, h * 0.36f)
                    lineTo(w * 0.86f, h * 0.84f)
                    close()
                }
                drawPath(mountainPath, color = inkMid)
                drawPath(mountainPath, color = inkStrong, style = Stroke(width = strokeWidth))
                drawCircle(color = inkSoft, radius = w * 0.13f, center = Offset(w * 0.34f, h * 0.25f))
                drawCircle(color = inkSoft, radius = w * 0.16f, center = Offset(w * 0.52f, h * 0.2f))
                drawCircle(color = inkSoft, radius = w * 0.12f, center = Offset(w * 0.68f, h * 0.26f))
                drawArc(
                    color = inkStrong,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.36f, h * 0.08f),
                    size = Size(w * 0.32f, h * 0.24f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            "astronaut_visor" -> {
                val center = Offset(w * 0.5f, h * 0.52f)
                val helmetR = minOf(w, h) * 0.35f
                drawCircle(color = inkSoft, radius = helmetR, center = center)
                drawCircle(
                    color = inkStrong,
                    radius = helmetR,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )
                drawRoundRect(
                    color = inkMid,
                    topLeft = Offset(center.x - helmetR * 0.72f, center.y - helmetR * 0.42f),
                    size = Size(helmetR * 1.44f, helmetR * 0.84f),
                    cornerRadius = CornerRadius(helmetR * 0.42f, helmetR * 0.42f)
                )
                drawRoundRect(
                    color = inkStrong,
                    topLeft = Offset(center.x - helmetR * 0.72f, center.y - helmetR * 0.42f),
                    size = Size(helmetR * 1.44f, helmetR * 0.84f),
                    cornerRadius = CornerRadius(helmetR * 0.42f, helmetR * 0.42f),
                    style = Stroke(width = strokeWidth)
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.45f),
                    startAngle = 200f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(center.x - helmetR * 0.52f, center.y - helmetR * 0.26f),
                    size = Size(helmetR * 0.7f, helmetR * 0.5f),
                    style = Stroke(width = strokeWidth * 1.2f, cap = StrokeCap.Round)
                )
            }

            else -> {
                val center = Offset(w * 0.5f, h * 0.5f)
                val r = minOf(w, h) * 0.3f
                drawCircle(color = inkSoft, radius = r * 1.25f, center = center)
                drawCircle(
                    color = inkStrong,
                    radius = r,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )
                drawCircle(color = inkMid, radius = r * 0.35f, center = center)
            }
        }
    }
}
