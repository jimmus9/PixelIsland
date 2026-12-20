package com.pixelisland.app.ui.island

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Pure parametric geometry for the liquid camera-stemmed Dynamic Island silhouette.
 * At expandProgress == 0 it degenerates cleanly into a standard rounded pill.
 * At expandProgress == 1 it renders a smooth dome hugging the camera punch-hole that flows
 * through concave C1-smooth fillets down into the expanded frosted card below the status bar.
 */
data class LiquidIslandMetrics(
    val isPillOnly: Boolean,
    val neckHeightPx: Float,
    val bodyHeightPx: Float,
    val bodyCornerPx: Float,
    val halfNeckPx: Float,
    val domeRadiusPx: Float,
    val filletXPx: Float
)

fun computeLiquidIslandMetrics(
    widthPx: Float,
    heightPx: Float,
    expandProgress: Float,
    targetNeckWidthPx: Float,
    targetNeckHeightPx: Float,
    targetFilletPx: Float,
    bodyCornerPx: Float
): LiquidIslandMetrics {
    val safeW = widthPx.coerceAtLeast(2f)
    val safeH = heightPx.coerceAtLeast(2f)
    val t = expandProgress.coerceIn(0f, 1f)

    if (t <= 0.005f || targetNeckHeightPx <= 1f || safeW <= targetNeckWidthPx * 1.15f) {
        val pillCorner = bodyCornerPx.coerceIn(0f, minOf(safeW / 2f, safeH / 2f))
        return LiquidIslandMetrics(
            isPillOnly = true,
            neckHeightPx = 0f,
            bodyHeightPx = safeH,
            bodyCornerPx = pillCorner,
            halfNeckPx = safeW / 2f,
            domeRadiusPx = pillCorner,
            filletXPx = 0f
        )
    }

    val nh = (targetNeckHeightPx * t).coerceAtMost(safeH * 0.45f)
    val bodyH = (safeH - nh).coerceAtLeast(2f)
    val r = bodyCornerPx.coerceIn(0f, minOf(safeW / 2f, bodyH / 2f))
    val maxHalfNeck = (safeW / 2f - r).coerceAtLeast(1f)
    val desiredHalf = (targetNeckWidthPx / 2f).coerceIn(1f, (safeW / 2f - r - 4f).coerceAtLeast(1f))
    val halfNeck = maxHalfNeck + (desiredHalf - maxHalfNeck) * t
    val domeRadius = minOf(halfNeck, desiredHalf.coerceAtMost(nh.coerceAtLeast(1f)))
    val maxFillet = (safeW / 2f - r - halfNeck).coerceAtLeast(0f)
    val filletX = (targetFilletPx * t).coerceAtMost(maxFillet)

    return LiquidIslandMetrics(
        isPillOnly = false,
        neckHeightPx = nh,
        bodyHeightPx = bodyH,
        bodyCornerPx = r,
        halfNeckPx = halfNeck,
        domeRadiusPx = domeRadius,
        filletXPx = filletX
    )
}

class LiquidIslandShape(
    private val expandProgress: Float,
    private val neckWidthDp: Dp = 48.dp,
    private val neckHeightDp: Dp = 40.dp,
    private val filletDp: Dp = 20.dp,
    private val bodyCornerDp: Dp = 32.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val m = with(density) {
            computeLiquidIslandMetrics(
                widthPx = size.width,
                heightPx = size.height,
                expandProgress = expandProgress,
                targetNeckWidthPx = neckWidthDp.toPx(),
                targetNeckHeightPx = neckHeightDp.toPx(),
                targetFilletPx = filletDp.toPx(),
                bodyCornerPx = bodyCornerDp.toPx()
            )
        }

        if (m.isPillOnly) {
            return Outline.Rounded(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    cornerRadius = CornerRadius(m.bodyCornerPx, m.bodyCornerPx)
                )
            )
        }

        val w = size.width
        val h = size.height
        val cx = w / 2f
        val nh = m.neckHeightPx
        val r = m.bodyCornerPx
        val hn = m.halfNeckPx
        val dr = m.domeRadiusPx
        val fx = m.filletXPx
        val neckRun = (nh - dr).coerceAtLeast(0f)

        val path = Path().apply {
            // Start on the top-left flat shoulder of the card body
            moveTo(r, nh)
            lineTo(cx - hn - fx, nh)

            // Concave liquid fillet curving smoothly UP into the camera dome
            cubicTo(
                x1 = cx - hn - fx * 0.35f,
                y1 = nh,
                x2 = cx - hn,
                y2 = nh - neckRun * 0.35f,
                x3 = cx - hn,
                y3 = dr
            )

            // Semicircular camera dome around the front punch-hole lens
            arcTo(
                rect = Rect(left = cx - hn, top = 0f, right = cx + hn, bottom = dr * 2f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )

            // Mirror concave liquid fillet curving smoothly DOWN onto the right shoulder
            cubicTo(
                x1 = cx + hn,
                y1 = nh - neckRun * 0.35f,
                x2 = cx + hn + fx * 0.35f,
                y2 = nh,
                x3 = cx + hn + fx,
                y3 = nh
            )

            // Top-right corner
            lineTo(w - r, nh)
            arcTo(
                rect = Rect(left = w - 2f * r, top = nh, right = w, bottom = nh + 2f * r),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )

            // Bottom-right corner
            lineTo(w, h - r)
            arcTo(
                rect = Rect(left = w - 2f * r, top = h - 2f * r, right = w, bottom = h),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )

            // Bottom-left corner
            lineTo(r, h)
            arcTo(
                rect = Rect(left = 0f, top = h - 2f * r, right = 2f * r, bottom = h),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )

            // Left edge and top-left corner
            lineTo(0f, nh + r)
            arcTo(
                rect = Rect(left = 0f, top = nh, right = 2f * r, bottom = nh + 2f * r),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )

            close()
        }

        return Outline.Generic(path)
    }
}
