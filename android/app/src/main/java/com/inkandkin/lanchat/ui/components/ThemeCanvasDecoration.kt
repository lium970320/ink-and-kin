package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.ui.theme.InkAndKinExtendedPalette
import com.inkandkin.lanchat.ui.theme.ThemeCanvasPattern

/**
 * 轻量矢量主题背景氛围图案（原生 Canvas 绘制，零位图内存开销，不干扰文字阅读）。
 * 同时支持全屏聊天背景与主题画廊缩略卡片（compact = true）。
 */
@Composable
fun ThemeCanvasDecoration(
    palette: InkAndKinExtendedPalette,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    if (palette.canvasPattern == ThemeCanvasPattern.NONE) return

    Canvas(modifier = modifier) {
        when (palette.canvasPattern) {
            ThemeCanvasPattern.SODA_BUBBLES -> drawSodaBubbles(palette, compact)
            ThemeCanvasPattern.JOURNAL_GRID -> drawJournalGrid(palette, compact)
            ThemeCanvasPattern.COASTAL_WAVES -> drawCoastalWaves(palette, compact)
            ThemeCanvasPattern.MEMPHIS_POP -> drawMemphisPop(palette, compact)
            ThemeCanvasPattern.SPRING_PETALS -> drawSpringPetals(palette, compact)
            ThemeCanvasPattern.SUNSET_CLOUDS -> drawSunsetClouds(palette, compact)
            ThemeCanvasPattern.NONE -> Unit
        }
    }
}

private fun DrawScope.drawSodaBubbles(p: InkAndKinExtendedPalette, compact: Boolean) {
    val w = size.width
    val h = size.height
    val strokeW = (if (compact) 1.3f else 2.2f).dp.toPx()
    val alphaFill = if (compact) 0.16f else 0.11f
    val alphaRing = if (compact) 0.30f else 0.18f

    // 浮光彩球与汽水泡泡环，蓝 / 珊瑚 / 柠檬黄三色错落冒泡
    drawCircle(p.patternColorA.copy(alpha = alphaFill), radius = w * 0.19f, center = Offset(w * 0.88f, h * 0.14f))
    drawCircle(p.patternColorB.copy(alpha = alphaFill), radius = w * 0.16f, center = Offset(w * 0.10f, h * 0.72f))
    drawCircle(p.patternColorC.copy(alpha = alphaFill * 1.15f), radius = w * 0.14f, center = Offset(w * 0.84f, h * 0.84f))

    drawCircle(p.patternColorA.copy(alpha = alphaRing), radius = w * 0.075f, center = Offset(w * 0.16f, h * 0.22f), style = Stroke(strokeW))
    drawCircle(p.patternColorB.copy(alpha = alphaRing), radius = w * 0.055f, center = Offset(w * 0.78f, h * 0.45f), style = Stroke(strokeW))
    drawCircle(p.patternColorC.copy(alpha = alphaRing * 1.15f), radius = w * 0.045f, center = Offset(w * 0.24f, h * 0.48f), style = Stroke(strokeW))

    // 细小气泡实心点
    val dotR = (if (compact) 2.2f else 4.2f).dp.toPx()
    drawCircle(p.patternColorB.copy(alpha = alphaRing), radius = dotR, center = Offset(w * 0.34f, h * 0.15f))
    drawCircle(p.patternColorC.copy(alpha = alphaRing * 1.2f), radius = dotR * 1.2f, center = Offset(w * 0.62f, h * 0.28f))
    drawCircle(p.patternColorA.copy(alpha = alphaRing), radius = dotR * 0.9f, center = Offset(w * 0.45f, h * 0.78f))
    if (!compact) {
        drawCircle(p.patternColorC.copy(alpha = alphaRing), radius = w * 0.06f, center = Offset(w * 0.88f, h * 0.64f), style = Stroke(strokeW))
        drawCircle(p.patternColorB.copy(alpha = alphaRing), radius = dotR * 1.1f, center = Offset(w * 0.14f, h * 0.88f))
    }
}

private fun DrawScope.drawJournalGrid(p: InkAndKinExtendedPalette, compact: Boolean) {
    val w = size.width
    val h = size.height
    val step = (if (compact) 11f else 24f).dp.toPx()
    val lineColor = p.patternColorA.copy(alpha = if (compact) 0.18f else 0.10f)
    val strokeW = (if (compact) 0.6f else 0.75f).dp.toPx()

    var x = step
    while (x < w) {
        drawLine(lineColor, Offset(x, 0f), Offset(x, h), strokeWidth = strokeW)
        x += step
    }
    var y = step
    while (y < h) {
        drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = strokeW)
        y += step
    }

    // 右上与左下斜贴半透明彩色和纸胶带
    val tapeW = w * (if (compact) 0.34f else 0.28f)
    val tapeH = (if (compact) 8f else 18f).dp.toPx()
    rotate(degrees = 18f, pivot = Offset(w * 0.86f, h * 0.12f)) {
        drawRoundRect(
            color = p.patternColorB.copy(alpha = if (compact) 0.28f else 0.18f),
            topLeft = Offset(w * 0.86f - tapeW / 2f, h * 0.12f - tapeH / 2f),
            size = Size(tapeW, tapeH),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
    rotate(degrees = -14f, pivot = Offset(w * 0.15f, h * 0.84f)) {
        drawRoundRect(
            color = p.patternColorC.copy(alpha = if (compact) 0.26f else 0.16f),
            topLeft = Offset(w * 0.15f - tapeW / 2f, h * 0.84f - tapeH / 2f),
            size = Size(tapeW, tapeH),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}

private fun DrawScope.drawCoastalWaves(p: InkAndKinExtendedPalette, compact: Boolean) {
    val w = size.width
    val h = size.height
    val waveAlpha = if (compact) 0.22f else 0.13f

    fun wavePath(yBase: Float, amp: Float, phaseShift: Float): Path = Path().apply {
        moveTo(0f, yBase)
        cubicTo(
            w * 0.28f, yBase - amp + phaseShift,
            w * 0.65f, yBase + amp - phaseShift,
            w, yBase - amp * 0.3f
        )
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }

    drawPath(wavePath(h * 0.78f, h * 0.08f, 0f), color = p.patternColorA.copy(alpha = waveAlpha * 0.85f))
    drawPath(wavePath(h * 0.87f, h * 0.06f, h * 0.04f), color = p.patternColorA.copy(alpha = waveAlpha))

    // 顶部柠檬黄柔光日轮与小星芒
    drawCircle(p.patternColorB.copy(alpha = if (compact) 0.26f else 0.15f), radius = w * 0.15f, center = Offset(w * 0.86f, h * 0.16f))
    drawSparkle(Offset(w * 0.18f, h * 0.22f), (if (compact) 5f else 9f).dp.toPx(), p.patternColorB.copy(alpha = if (compact) 0.45f else 0.26f))
    drawSparkle(Offset(w * 0.74f, h * 0.38f), (if (compact) 4f else 7f).dp.toPx(), p.patternColorC.copy(alpha = if (compact) 0.40f else 0.24f))
}

private fun DrawScope.drawMemphisPop(p: InkAndKinExtendedPalette, compact: Boolean) {
    val w = size.width
    val h = size.height
    val strokeW = (if (compact) 1.5f else 2.4f).dp.toPx()
    val a1 = if (compact) 0.36f else 0.20f
    val a2 = if (compact) 0.34f else 0.18f

    // 1. 迷你实心/空心三角
    val triR = (if (compact) 6.5f else 13f).dp.toPx()
    fun drawTri(cx: Float, cy: Float, color: Color, filled: Boolean) {
        val path = Path().apply {
            moveTo(cx, cy - triR)
            lineTo(cx + triR * 0.9f, cy + triR * 0.75f)
            lineTo(cx - triR * 0.9f, cy + triR * 0.75f)
            close()
        }
        if (filled) drawPath(path, color) else drawPath(path, color, style = Stroke(strokeW))
    }
    drawTri(w * 0.14f, h * 0.18f, p.patternColorC.copy(alpha = a1), filled = true)
    drawTri(w * 0.86f, h * 0.72f, p.patternColorB.copy(alpha = a1), filled = false)

    // 2. 小波浪折线（孟菲斯标志性锯齿波）
    val zigW = (if (compact) 22f else 44f).dp.toPx()
    val zigH = (if (compact) 4.5f else 8f).dp.toPx()
    fun drawZigZag(startX: Float, startY: Float, color: Color) {
        val step = zigW / 4f
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(startX + step, startY - zigH)
            lineTo(startX + step * 2, startY)
            lineTo(startX + step * 3, startY - zigH)
            lineTo(startX + step * 4, startY)
        }
        drawPath(path, color, style = Stroke(strokeW, cap = StrokeCap.Round))
    }
    drawZigZag(w * 0.66f, h * 0.18f, p.patternColorB.copy(alpha = a1))
    drawZigZag(w * 0.08f, h * 0.80f, p.patternColorA.copy(alpha = a2))

    // 3. 空心彩环与小十字星
    drawCircle(p.patternColorA.copy(alpha = a2), radius = (if (compact) 5.5f else 11f).dp.toPx(), center = Offset(w * 0.88f, h * 0.36f), style = Stroke(strokeW))
    drawSparkle(Offset(w * 0.24f, h * 0.50f), (if (compact) 5f else 9f).dp.toPx(), p.patternColorB.copy(alpha = a1))
    drawCircle(p.patternColorC.copy(alpha = a1), radius = (if (compact) 3.2f else 6f).dp.toPx(), center = Offset(w * 0.56f, h * 0.86f))
}

private fun DrawScope.drawSpringPetals(p: InkAndKinExtendedPalette, compact: Boolean) {
    val w = size.width
    val h = size.height
    val petalAlpha = if (compact) 0.28f else 0.16f

    // 暖阳柔和角落光斑
    drawCircle(p.patternColorC.copy(alpha = if (compact) 0.22f else 0.13f), radius = w * 0.22f, center = Offset(w * 0.90f, h * 0.12f))
    drawCircle(p.patternColorB.copy(alpha = if (compact) 0.18f else 0.10f), radius = w * 0.20f, center = Offset(w * 0.08f, h * 0.88f))

    // 飘落花瓣与嫩叶椭圆
    val pw = (if (compact) 9f else 18f).dp.toPx()
    val ph = (if (compact) 5f else 10f).dp.toPx()
    val spots = listOf(
        Triple(Offset(w * 0.18f, h * 0.20f), -25f, p.patternColorA),
        Triple(Offset(w * 0.78f, h * 0.28f), 32f, p.patternColorB),
        Triple(Offset(w * 0.26f, h * 0.56f), 18f, p.patternColorC),
        Triple(Offset(w * 0.82f, h * 0.74f), -35f, p.patternColorA),
        Triple(Offset(w * 0.48f, h * 0.84f), 22f, p.patternColorB)
    )
    spots.forEach { (center, angle, color) ->
        rotate(degrees = angle, pivot = center) {
            drawOval(
                color = color.copy(alpha = petalAlpha),
                topLeft = Offset(center.x - pw / 2f, center.y - ph / 2f),
                size = Size(pw, ph)
            )
        }
    }
}

private fun DrawScope.drawSunsetClouds(p: InkAndKinExtendedPalette, compact: Boolean) {
    val w = size.width
    val h = size.height
    val cloudAlpha = if (compact) 0.24f else 0.14f

    // 顶部暖橘云团弧影
    drawCircle(p.patternColorA.copy(alpha = cloudAlpha), radius = w * 0.22f, center = Offset(w * 0.18f, h * 0.12f))
    drawCircle(p.patternColorC.copy(alpha = cloudAlpha * 0.85f), radius = w * 0.16f, center = Offset(w * 0.36f, h * 0.10f))

    // 底部晴蓝流云弧影
    drawCircle(p.patternColorB.copy(alpha = cloudAlpha), radius = w * 0.24f, center = Offset(w * 0.84f, h * 0.86f))
    drawCircle(p.patternColorB.copy(alpha = cloudAlpha * 0.75f), radius = w * 0.16f, center = Offset(w * 0.64f, h * 0.90f))

    // 晴空微光星芒
    drawSparkle(Offset(w * 0.82f, h * 0.22f), (if (compact) 4.5f else 8.5f).dp.toPx(), p.patternColorC.copy(alpha = if (compact) 0.42f else 0.24f))
    drawSparkle(Offset(w * 0.16f, h * 0.64f), (if (compact) 4f else 7.5f).dp.toPx(), p.patternColorB.copy(alpha = if (compact) 0.40f else 0.22f))
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val strokeW = (radius * 0.24f).coerceAtLeast(1.4f)
    drawLine(color, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), strokeWidth = strokeW, cap = StrokeCap.Round)
    drawLine(color, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), strokeWidth = strokeW, cap = StrokeCap.Round)
}
