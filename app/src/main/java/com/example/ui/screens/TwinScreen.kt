package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.AgronomyEngine
import com.example.ui.BiogenesisUiState
import com.example.ui.components.BiogenesisCard
import com.example.ui.theme.InferredBlue
import com.example.ui.theme.LineBorder
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TwinCanvasBg
import com.example.ui.theme.TwinSkyBg
import com.example.ui.theme.TwinStemGreen
import kotlin.math.roundToInt

@Composable
fun TwinScreen(state: BiogenesisUiState) {
    val textMeasurer = rememberTextMeasurer()
    val primaryCropName = state.settings.crops.firstOrNull()?.crop
    val rootDepth = remember(primaryCropName) {
        AgronomyEngine.cropRootDepthLevel(primaryCropName)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.twin_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )

        BiogenesisCard {
            if (state.twinMoistures.isEmpty()) {
                Text(
                    text = "No soil moisture model loaded yet. Refresh live data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(640f / 420f)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, LineBorder, RoundedCornerShape(10.dp))
                        .testTag("biological_twin_canvas")
                ) {
                    val w = size.width
                    val h = size.height
                    val skyH = h * (90f / 420f)
                    val layerH = h * (82f / 420f)

                    drawRect(color = TwinCanvasBg, size = size)
                    drawRect(color = TwinSkyBg, size = Size(w, skyH))

                    state.twinMoistures.forEachIndexed { idx, layer ->
                        val m = layer.moistureFraction.toFloat()
                        val r = ((60f - m * 80f).coerceIn(0f, 255f)) / 255f
                        val g = ((40f + m * 150f).coerceIn(0f, 255f)) / 255f
                        val b = ((30f + m * 70f).coerceIn(0f, 255f)) / 255f
                        val yTop = skyH + idx * layerH

                        drawRect(
                            color = Color(r, g, b, 1f),
                            topLeft = Offset(0f, yTop),
                            size = Size(w, layerH)
                        )

                        val labelText = "${layer.depthLabel} · ${(m * 100f).roundToInt()}% moisture"
                        val measured = textMeasurer.measure(
                            text = labelText,
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                color = TextPrimary
                            )
                        )
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(w * (10f / 640f), yTop + h * (8f / 420f))
                        )
                    }

                    val stemW = w * (4f / 640f)
                    val stemTop = h * (30f / 420f)
                    val stemH = h * (60f / 420f)
                    val leafRx = w * (16f / 640f)
                    val leafRy = h * (7f / 420f)

                    for (p in 0 until 4) {
                        val px = w * ((100f + p * 150f) / 640f)
                        drawRect(
                            color = TwinStemGreen,
                            topLeft = Offset(px, stemTop),
                            size = Size(stemW, stemH)
                        )

                        val leftCenter = Offset(px - w * (14f / 640f), h * (45f / 420f))
                        rotate(degrees = -28.6f, pivot = leftCenter) {
                            drawOval(
                                color = TwinStemGreen,
                                topLeft = Offset(leftCenter.x - leafRx, leftCenter.y - leafRy),
                                size = Size(leafRx * 2f, leafRy * 2f)
                            )
                        }

                        val rightCenter = Offset(px + w * (20f / 640f), h * (58f / 420f))
                        rotate(degrees = 28.6f, pivot = rightCenter) {
                            drawOval(
                                color = TwinStemGreen,
                                topLeft = Offset(rightCenter.x - leafRx, rightCenter.y - leafRy),
                                size = Size(leafRx * 2f, leafRy * 2f)
                            )
                        }
                    }

                    val rootStroke = Stroke(width = 2.2f)
                    for (p in 0 until 4) {
                        val px = w * ((102f + p * 150f) / 640f)
                        for (rIdx in 0 until 6) {
                            val ctrlX = px + ((rIdx - 3) * 14f) * (w / 640f)
                            val ctrlY = skyH + (rootDepth * 40f) * (h / 420f)
                            val endX = px + ((rIdx - 3) * 24f) * (w / 640f)
                            val endY = skyH + (rootDepth * 82f - (rIdx % 2) * 20f) * (h / 420f)
                            val path = Path().apply {
                                moveTo(px, skyH)
                                quadraticTo(ctrlX, ctrlY, endX, endY)
                            }
                            drawPath(
                                path = path,
                                color = InferredBlue,
                                style = rootStroke
                            )
                        }
                    }
                }

                Text(
                    text = "Moisture: modelled by Open-Meteo (satellite and weather model), not a field probe. " +
                        "Roots: schematic estimate for ${primaryCropName ?: "maize"}. " +
                        "No microbes are shown because none are measured.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}
