package com.example.ui.components

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.annotation.DrawableRes
import kotlin.math.roundToInt

/**
 * Pixel-faithful, non-ghosting rig layers segmented once from `img_aarti_avatar.png`:
 * - [baseBodyBitmap]: full torso, head, hair, shorts, legs, and sneakers with forearm/hand pixels
 *   cleanly removed below the elbow blend zone and any occluded outer-thigh silhouette smoothly
 *   reconstructed from adjacent photographic thigh pixels.
 * - [leftArmBitmap] / [rightArmBitmap]: authentic photographic blue hoodie sleeve, ribbed cuff,
 *   wrist, palm, and five fingers from `img_aarti_avatar.png`, feathered at the shoulder/torso
 *   seam so deformable mesh rigging blends invisibly without double-ghosting or cartoon cutouts.
 */
data class AartiAvatarRigBitmaps(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val baseBodyBitmap: Bitmap,
    val leftArmBitmap: Bitmap,
    val rightArmBitmap: Bitmap
)

object AartiAvatarRigAssets {
    const val LEFT_ARM_U0 = 0.238f
    const val LEFT_ARM_U1 = 0.362f
    const val LEFT_ARM_V0 = 0.252f
    const val LEFT_ARM_V1 = 0.542f

    const val RIGHT_ARM_U0 = 0.610f
    const val RIGHT_ARM_U1 = 0.784f
    const val RIGHT_ARM_V0 = 0.248f
    const val RIGHT_ARM_V1 = 0.538f

    @Volatile
    private var cachedRig: AartiAvatarRigBitmaps? = null

    @Volatile
    private var cachedResId: Int = 0

    fun getOrCreate(resources: Resources, @DrawableRes resId: Int): AartiAvatarRigBitmaps? {
        val existing = cachedRig
        if (existing != null && cachedResId == resId && !existing.baseBodyBitmap.isRecycled) {
            return existing
        }
        synchronized(this) {
            val recheck = cachedRig
            if (recheck != null && cachedResId == resId && !recheck.baseBodyBitmap.isRecycled) {
                return recheck
            }
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeResource(resources, resId, opts) ?: return null
            val source = if (decoded.config == Bitmap.Config.ARGB_8888) {
                decoded
            } else {
                decoded.copy(Bitmap.Config.ARGB_8888, false).also { decoded.recycle() }
            }
            val built = buildRigBitmaps(source)
            if (source !== built.baseBodyBitmap) {
                source.recycle()
            }
            cachedRig = built
            cachedResId = resId
            return built
        }
    }

    /**
     * Exposed for deterministic Robolectric pixel-level verification of segmentation seams,
     * thigh skin healing, and alpha-preserved 5-finger crops.
     */
    internal fun buildRigBitmaps(source: Bitmap): AartiAvatarRigBitmaps {
        val w = source.width
        val h = source.height
        val srcPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)

        val basePixels = srcPixels.copyOf()
        clearAndHealLeftRegion(basePixels, srcPixels, w, h)
        clearAndHealRightRegion(basePixels, srcPixels, w, h)

        val baseBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(basePixels, 0, w, 0, 0, w, h)
        }

        val leftCrop = cropArmBitmap(
            srcPixels = srcPixels,
            w = w,
            h = h,
            u0 = LEFT_ARM_U0,
            u1 = LEFT_ARM_U1,
            v0 = LEFT_ARM_V0,
            v1 = LEFT_ARM_V1,
            isLeft = true
        )
        val rightCrop = cropArmBitmap(
            srcPixels = srcPixels,
            w = w,
            h = h,
            u0 = RIGHT_ARM_U0,
            u1 = RIGHT_ARM_U1,
            v0 = RIGHT_ARM_V0,
            v1 = RIGHT_ARM_V1,
            isLeft = false
        )

        return AartiAvatarRigBitmaps(
            sourceWidth = w,
            sourceHeight = h,
            baseBodyBitmap = baseBitmap,
            leftArmBitmap = leftCrop,
            rightArmBitmap = rightCrop
        )
    }

    internal fun leftArmInnerSeamX(v: Float): Float = when {
        v <= 0.410f -> 0.348f
        v <= 0.445f -> lerp(0.348f, 0.338f, (v - 0.410f) / 0.035f)
        v <= 0.486f -> 0.337f
        v <= 0.511f -> 0.339f
        v <= 0.525f -> lerp(0.339f, 0.346f, (v - 0.511f) / 0.014f)
        else -> 0.343f
    }

    internal fun rightArmInnerSeamX(v: Float): Float = when {
        v <= 0.435f -> 0.623f
        v <= 0.466f -> lerp(0.623f, 0.630f, (v - 0.435f) / 0.031f)
        v <= 0.506f -> lerp(0.630f, 0.638f, (v - 0.466f) / 0.040f)
        v <= 0.524f -> lerp(0.638f, 0.654f, (v - 0.506f) / 0.018f)
        else -> 0.665f
    }

    private fun rightThighOuterContourX(v: Float): Float {
        val t = ((v - 0.460f) / (0.523f - 0.460f)).coerceIn(0f, 1f)
        // Natural convex hip-to-thigh silhouette flare below shorts hem (0.633 -> 0.660)
        val convexT = kotlin.math.sin(t * (kotlin.math.PI.toFloat() * 0.5f))
        return lerp(0.633f, 0.660f, convexT)
    }

    private fun clearAndHealLeftRegion(
        basePixels: IntArray,
        srcPixels: IntArray,
        w: Int,
        h: Int
    ) {
        val yStart = (0.366f * h).toInt().coerceIn(0, h - 1)
        val yBlendEnd = (0.382f * h).toInt().coerceIn(yStart + 1, h - 1)
        val yEnd = (0.542f * h).toInt().coerceIn(0, h - 1)
        val xMin = (0.236f * w).toInt().coerceIn(0, w - 1)
        val featherWidthPx = (0.004f * w).coerceAtLeast(2.5f)

        for (y in yStart..yEnd) {
            val v = y.toFloat() / h
            val seamX = leftArmInnerSeamX(v) * w
            val verticalCutRatio = if (y < yBlendEnd) {
                (y - yStart).toFloat() / (yBlendEnd - yStart).toFloat()
            } else {
                1f
            }

            val xMax = (seamX + featherWidthPx).toInt().coerceAtMost(w - 1)
            for (x in xMin..xMax) {
                val idx = y * w + x
                val px = basePixels[idx]
                val a = AndroidColor.alpha(px)
                if (a == 0) continue

                val horizKeep = ((x - (seamX - 1.5f)) / featherWidthPx).coerceIn(0f, 1f)
                val removeMask = verticalCutRatio * (1f - horizKeep)
                val newAlpha = (a * (1f - removeMask)).roundToInt().coerceIn(0, 255)
                basePixels[idx] = (newAlpha shl 24) or (px and 0x00FFFFFF)
            }

            // Smooth tiny 2-4px contact notch on viewer-left outer thigh around y=0.508..0.522
            if (v in 0.506f..0.524f) {
                val gapStart = (seamX - 0.5f).toInt().coerceIn(0, w - 1)
                val gapEnd = (0.348f * w).toInt().coerceIn(gapStart, w - 1)
                val refY = (0.528f * h).toInt().coerceIn(0, h - 1)
                for (x in gapStart..gapEnd) {
                    val idx = y * w + x
                    if (AndroidColor.alpha(basePixels[idx]) < 120) {
                        val refSample = srcPixels[refY * w + (x + 2).coerceAtMost(w - 1)]
                        if (AndroidColor.alpha(refSample) > 180) {
                            basePixels[idx] = refSample
                        }
                    }
                }
            }
        }
    }

    private fun clearAndHealRightRegion(
        basePixels: IntArray,
        srcPixels: IntArray,
        w: Int,
        h: Int
    ) {
        val yStart = (0.362f * h).toInt().coerceIn(0, h - 1)
        val yBlendEnd = (0.378f * h).toInt().coerceIn(yStart + 1, h - 1)
        val yEnd = (0.538f * h).toInt().coerceIn(0, h - 1)
        val xMaxAll = (0.784f * w).toInt().coerceIn(0, w - 1)
        val featherWidthPx = (0.004f * w).coerceAtLeast(2.5f)

        // First clear the dynamic right sleeve + hand cleanly
        for (y in yStart..yEnd) {
            val v = y.toFloat() / h
            val seamX = rightArmInnerSeamX(v) * w
            val verticalCutRatio = if (y < yBlendEnd) {
                (y - yStart).toFloat() / (yBlendEnd - yStart).toFloat()
            } else {
                1f
            }

            val xMin = (seamX - featherWidthPx).toInt().coerceAtLeast(0)
            for (x in xMin..xMaxAll) {
                val idx = y * w + x
                val px = basePixels[idx]
                val a = AndroidColor.alpha(px)
                if (a == 0) continue

                val horizKeep = (((seamX + 1.5f) - x) / featherWidthPx).coerceIn(0f, 1f)
                val removeMask = verticalCutRatio * (1f - horizKeep)
                val newAlpha = (a * (1f - removeMask)).roundToInt().coerceIn(0, 255)
                basePixels[idx] = (newAlpha shl 24) or (px and 0x00FFFFFF)
            }
        }

        // Next, seamlessly heal the right outer-thigh contour behind where the hand overlapped (v = 0.462..0.524)
        // by sampling real adjacent thigh pixels horizontally + lower exposed thigh row vertically.
        val healYStart = (0.460f * h).toInt().coerceIn(0, h - 1)
        val healYEnd = (0.525f * h).toInt().coerceIn(healYStart, h - 1)
        val refLowerY = (0.528f * h).toInt().coerceIn(0, h - 1)

        for (y in healYStart..healYEnd) {
            val v = y.toFloat() / h
            val innerCleanX = (rightArmInnerSeamX(v) * w - 5f).toInt().coerceIn(10, w - 2)
            val outerEdgeX = rightThighOuterContourX(v) * w
            val outerInt = (outerEdgeX + 2f).toInt().coerceAtMost(w - 1)

            // Find clean inner thigh reference pixel (warm skin, high alpha, non-blue, non-crease)
            val rowAnchorX = findCleanSkinAnchorX(srcPixels, w, y, innerCleanX)
            val anchorPx = srcPixels[y * w + rowAnchorX]

            for (x in (rowAnchorX + 1)..outerInt) {
                val idx = y * w + x
                val span = (outerEdgeX - rowAnchorX).coerceAtLeast(1f)
                val frac = ((x - rowAnchorX).toFloat() / span).coerceIn(0f, 1f)

                // Map proportionally to the genuine unoccluded thigh row right below the fingertips (v=0.528)
                val lowerInnerX = (0.618f * w).toInt()
                val lowerOuterX = (0.6605f * w).toInt()
                val mappedLowerX = (lowerInnerX + frac * (lowerOuterX - lowerInnerX)).roundToInt().coerceIn(0, w - 1)
                val lowerPx = srcPixels[refLowerY * w + mappedLowerX]

                // Subtle 3D cylindrical limb shading toward the outer edge, matching photographic lighting
                val shadeFactor = 1f - (frac * frac * 0.11f)
                val anchorR = AndroidColor.red(anchorPx)
                val anchorG = AndroidColor.green(anchorPx)
                val anchorB = AndroidColor.blue(anchorPx)

                val lowR = AndroidColor.red(lowerPx)
                val lowG = AndroidColor.green(lowerPx)
                val lowB = AndroidColor.blue(lowerPx)

                // Blend row horizontal tone (upper thigh warmth) with lower photographic edge profile
                val vertBlend = ((v - 0.460f) / (0.525f - 0.460f)).coerceIn(0f, 1f)
                val edgeWeight = (0.35f + 0.55f * vertBlend).coerceIn(0.35f, 0.90f)

                val outR = (lerp(anchorR * shadeFactor, lowR.toFloat(), edgeWeight)).roundToInt().coerceIn(0, 255)
                val outG = (lerp(anchorG * shadeFactor, lowG.toFloat(), edgeWeight)).roundToInt().coerceIn(0, 255)
                val outB = (lerp(anchorB * shadeFactor, lowB.toFloat(), edgeWeight)).roundToInt().coerceIn(0, 255)

                val edgeAlpha = ((outerEdgeX + 1.2f - x) / 2.2f).coerceIn(0f, 1f)
                val targetAlpha = (edgeAlpha * 255f).roundToInt().coerceIn(0, 255)

                val existing = basePixels[idx]
                val existingA = AndroidColor.alpha(existing)
                // Preserve clean inner pixels and fill any cleared or dark-crease edge pixels
                if (existingA < targetAlpha || x >= innerCleanX - 2) {
                    val blendFactor = ((x - (rowAnchorX + 1)).toFloat() / 6f).coerceIn(0f, 1f)
                    val finalR = lerp(AndroidColor.red(anchorPx).toFloat(), outR.toFloat(), blendFactor).roundToInt().coerceIn(0, 255)
                    val finalG = lerp(AndroidColor.green(anchorPx).toFloat(), outG.toFloat(), blendFactor).roundToInt().coerceIn(0, 255)
                    val finalB = lerp(AndroidColor.blue(anchorPx).toFloat(), outB.toFloat(), blendFactor).roundToInt().coerceIn(0, 255)
                    basePixels[idx] = (targetAlpha shl 24) or (finalR shl 16) or (finalG shl 8) or finalB
                }
            }
        }
    }

    private fun findCleanSkinAnchorX(srcPixels: IntArray, w: Int, y: Int, maxSearchX: Int): Int {
        val minSearchX = (0.585f * w).toInt().coerceAtLeast(0)
        for (x in maxSearchX downTo minSearchX) {
            val px = srcPixels[y * w + x]
            val a = AndroidColor.alpha(px)
            val r = AndroidColor.red(px)
            val g = AndroidColor.green(px)
            val b = AndroidColor.blue(px)
            // Warm peach-ivory thigh pixel (not blue shorts/sleeve, not dark shadow crease)
            if (a > 235 && r > 195 && g > 155 && r > b + 8) {
                return x
            }
        }
        return (0.616f * w).toInt().coerceIn(0, w - 1)
    }

    private fun cropArmBitmap(
        srcPixels: IntArray,
        w: Int,
        h: Int,
        u0: Float,
        u1: Float,
        v0: Float,
        v1: Float,
        isLeft: Boolean
    ): Bitmap {
        val x0 = (u0 * w).toInt().coerceIn(0, w - 1)
        val x1 = (u1 * w).toInt().coerceIn(x0 + 1, w)
        val y0 = (v0 * h).toInt().coerceIn(0, h - 1)
        val y1 = (v1 * h).toInt().coerceIn(y0 + 1, h)
        val cw = x1 - x0
        val ch = y1 - y0
        val out = IntArray(cw * ch)

        val shoulderFadeStartV = if (isLeft) 0.256f else 0.252f
        val shoulderFadeFullV = if (isLeft) 0.296f else 0.292f
        val topKeepCutoffV = if (isLeft) 0.366f else 0.362f
        val seamFeatherPx = (0.0045f * w).coerceAtLeast(2.5f)

        for (cy in 0 until ch) {
            val sy = y0 + cy
            val v = sy.toFloat() / h
            // Gentle vertical shoulder alpha ramp so upper arm melts invisibly onto torso hoodie
            val shoulderAlpha = if (v < topKeepCutoffV) {
                ((v - shoulderFadeStartV) / (shoulderFadeFullV - shoulderFadeStartV)).coerceIn(0f, 1f)
            } else {
                1f
            }

            val seamX = (if (isLeft) leftArmInnerSeamX(v) else rightArmInnerSeamX(v)) * w

            for (cx in 0 until cw) {
                val sx = x0 + cx
                val px = srcPixels[sy * w + sx]
                val a = AndroidColor.alpha(px)
                if (a == 0) {
                    out[cy * cw + cx] = 0
                    continue
                }

                // Above the torso-elbow split, keep upper-arm pixels up to the torso inner boundary;
                // below it, feather out strictly at the arm/hand inner seam so zero thigh is included.
                val effectiveSeamX = if (v < topKeepCutoffV) {
                    if (isLeft) lerp(0.354f * w, seamX, shoulderAlpha) else lerp(0.618f * w, seamX, shoulderAlpha)
                } else {
                    seamX
                }

                val sideAlpha = if (isLeft) {
                    ((effectiveSeamX + 1.5f - sx) / seamFeatherPx).coerceIn(0f, 1f)
                } else {
                    ((sx - (effectiveSeamX - 1.5f)) / seamFeatherPx).coerceIn(0f, 1f)
                }

                val finalA = (a * shoulderAlpha * sideAlpha).roundToInt().coerceIn(0, 255)
                out[cy * cw + cx] = (finalA shl 24) or (px and 0x00FFFFFF)
            }
        }

        return Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, cw, 0, 0, cw, ch)
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)
}
