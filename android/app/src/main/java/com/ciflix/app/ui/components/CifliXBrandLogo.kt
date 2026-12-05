package com.ciflix.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXTextPrimary

/**
 * Lossless vector/typographic CifliX brand wordmark:
 * Crisp bold white "Cifli" tightly paired with an oversized golden-gradient geometric "X".
 * Always rendered LTR regardless of app RTL direction so "CifliX" reads accurately.
 */
@Composable
fun CifliXBrandLogo(
    modifier: Modifier = Modifier,
    textSize: TextUnit = 26.sp,
    xHeight: Dp = 32.dp
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cifli",
                color = Color.White,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Black,
                fontSize = textSize,
                letterSpacing = (-0.8).sp
            )
            // Oversized geometric golden-gradient X (vector canvas so it scales sharply at any density)
            val xWidth = xHeight * 0.92f
            Canvas(
                modifier = Modifier
                    .offset(x = (-1).dp, y = (-0.5).dp)
                    .width(xWidth)
                    .height(xHeight)
            ) {
                val w = size.width
                val h = size.height
                val stroke = w * 0.23f

                val goldGradient = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFF1B8),
                        Color(0xFFF6C453),
                        Color(0xFFE5A93C),
                        Color(0xFFC88218)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )

                val warmShadowBrush = Brush.radialGradient(
                    colors = listOf(
                        CifliXAmber.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = maxOf(w * 0.72f, 1f)
                )
                drawCircle(
                    brush = warmShadowBrush,
                    radius = maxOf(w * 0.72f, 1f),
                    center = Offset(w * 0.5f, h * 0.5f)
                )

                // Primary top-left -> bottom-right diagonal bar
                val slash1 = Path().apply {
                    moveTo(w * 0.04f, h * 0.04f)
                    lineTo(w * 0.04f + stroke, h * 0.04f)
                    lineTo(w * 0.96f, h * 0.96f)
                    lineTo(w * 0.96f - stroke, h * 0.96f)
                    close()
                }
                drawPath(path = slash1, brush = goldGradient, style = Fill)

                // Secondary top-right -> bottom-left diagonal bar
                val slash2 = Path().apply {
                    moveTo(w * 0.96f - stroke, h * 0.04f)
                    lineTo(w * 0.96f, h * 0.04f)
                    lineTo(w * 0.04f + stroke, h * 0.96f)
                    lineTo(w * 0.04f, h * 0.96f)
                    close()
                }
                drawPath(path = slash2, brush = goldGradient, style = Fill)

                // Subtle specular highlight along upper-left edge of X
                drawLine(
                    color = Color.White.copy(alpha = 0.42f),
                    start = Offset(w * 0.08f, h * 0.06f),
                    end = Offset(w * 0.44f, h * 0.42f),
                    strokeWidth = (stroke * 0.14f).coerceAtLeast(1f),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun CifliXHeroQualityTagsRow(
    tags: List<String>,
    modifier: Modifier = Modifier
) {
    if (tags.isEmpty()) return
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tags.forEach { tag ->
                when {
                    tag.contains("4K", ignoreCase = true) || tag.contains("UHD", ignoreCase = true) -> {
                        Surface(
                            color = Color.Black.copy(alpha = 0.58f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.85f))
                        ) {
                            Text(
                                text = tag,
                                color = Color(0xFFF6C453),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    letterSpacing = 0.4.sp
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    tag.equals("HDR", ignoreCase = true) -> {
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = tag,
                                color = CifliXAmber,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    letterSpacing = 0.4.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    else -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            Text(
                                text = "DO",
                                color = CifliXTextPrimary,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = (-0.5).sp
                                ),
                                fontWeight = FontWeight.Black
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = tag,
                                color = CifliXTextPrimary.copy(alpha = 0.92f),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
