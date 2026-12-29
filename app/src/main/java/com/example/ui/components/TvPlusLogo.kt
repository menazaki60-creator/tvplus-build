package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.i18n.tr
import com.example.ui.theme.TvBackground
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvIsLightTheme
import com.example.ui.theme.TvSurface
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

// Immutable launcher asset constants — Launcher Icon & TV Banner never recolour
val TvMarkBackground = Color(0xFF0B0B0D)
val TvMarkWhite = Color(0xFFFFFFFF)
val TvMarkCrimson = Color(0xFFE11D2E)
val TvMarkDarkInk = Color(0xFF0F172A)

private const val VIEWBOX_W = 560f
private const val VIEWBOX_H = 260f

private const val PATH_T_DATA = "M40 60H250V120H175V240H115V120H40Z"
private const val PATH_V_DATA = "M200 60H275L320 170L365 60H440L355 240H285Z"
private const val PATH_PLUS_DATA = "M415 15H475V60H520V120H475V165H415V120H370V60H415Z"

// Geometric centre of the plus inside the 560×260 wordmark
private const val PLUS_CX = 445f
private const val PLUS_CY = 90f

// Standalone loading plus viewBox="345 -10 200 200" rendered at 300×300 px
private const val LOADING_VIEWBOX_MIN_X = 345f
private const val LOADING_VIEWBOX_MIN_Y = -10f
private const val LOADING_VIEWBOX_SIZE = 200f
private const val LOADING_RENDER_PX = 300f

// Corner refresh indicator viewBox="370 15 150 150" rendered at 44×44 dp
private const val CORNER_VIEWBOX_MIN_X = 370f
private const val CORNER_VIEWBOX_MIN_Y = 15f
private const val CORNER_VIEWBOX_SIZE = 150f

private val SplashEasing: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1.0f)
private val EaseInOutEasing: Easing = CubicBezierEasing(0.42f, 0.0f, 0.58f, 1.0f)

private object TvMarkPaths {
    val tPath: Path by lazy { PathParser().parsePathString(PATH_T_DATA).toPath() }
    val vPath: Path by lazy { PathParser().parsePathString(PATH_V_DATA).toPath() }
    val plusPath: Path by lazy { PathParser().parsePathString(PATH_PLUS_DATA).toPath() }
}

/**
 * Checks Android's system reduced-motion setting (`ANIMATOR_DURATION_SCALE == 0f`).
 */
@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            scale <= 0f
        }.getOrDefault(false)
    }
}

fun inAppMarkLetterColor(isLightTheme: Boolean = TvIsLightTheme): Color =
    if (isLightTheme) TvMarkDarkInk else TvMarkWhite

/**
 * Crisp vector TV+ wordmark (560×260 viewBox).
 * When [fixedBrandAssets] is false (in-app marks on Opening Card and Settings Header),
 * the `+` follows the live theme accent (`TvCyan`) and `TV` letters stay white on dark
 * presets and switch to dark ink on light presets.
 * When [fixedBrandAssets] is true (Launcher Assets previews), it stays fixed #FFFFFF/#E11D2E on #0B0B0D.
 */
@Composable
fun TvPlusMarkBadge(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    showBorder: Boolean = true,
    fixedBrandAssets: Boolean = false,
    contentDescriptionText: String = "TV+",
) {
    val bgColor = if (fixedBrandAssets) TvMarkBackground else TvSurface
    val borderColor = if (fixedBrandAssets) Color(0x26FFFFFF) else TvBorderSubtle
    val letterColor = if (fixedBrandAssets) TvMarkWhite else inAppMarkLetterColor()
    val plusColor = if (fixedBrandAssets) TvMarkCrimson else TvCyan

    Box(
        modifier = modifier
            .aspectRatio(VIEWBOX_W / VIEWBOX_H, matchHeightConstraintsFirst = true)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .then(
                if (showBorder) {
                    Modifier.border(0.75.dp, borderColor, RoundedCornerShape(cornerRadius))
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = contentDescriptionText }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawTvPlusStaticMark(
                letterColor = letterColor,
                plusColor = plusColor,
            )
        }
    }
}

private fun DrawScope.drawTvPlusStaticMark(
    letterColor: Color = TvMarkWhite,
    plusColor: Color = TvMarkCrimson,
) {
    val scale = minOf(size.width / VIEWBOX_W, size.height / VIEWBOX_H)
    val dx = (size.width - VIEWBOX_W * scale) / 2f
    val dy = (size.height - VIEWBOX_H * scale) / 2f
    withTransform({
        translate(left = dx, top = dy)
        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
    }) {
        drawPath(path = TvMarkPaths.tPath, color = letterColor)
        drawPath(path = TvMarkPaths.vPath, color = letterColor)
        drawPath(path = TvMarkPaths.plusPath, color = plusColor)
    }
}

/**
 * 1. App opening splash (full 4s timing, cubic-bezier(.2,.8,.2,1)):
 * - Full TV+ wordmark ONLY on solid #0B0B0D (no text, no skip prompt, no standalone plus).
 * - Always plays its full 4 seconds while playlists, channels & guide load underneath.
 * - T: translateX(-160) & alpha 0 -> (0, alpha 1) by 20%, hold to 90%, fade out 90..100%.
 * - V: translateY(120) & alpha 0 -> (0, alpha 1) by 30%, hold to 90%, fade out 90..100%.
 * - Plus: scale(0) rotate(-180°) & alpha 0 -> scale(1.3) at 45% -> scale(1) rotate(0°) at 55%,
 *   hold to 90%, scale(1.6) & fade out 90..100%.
 * - Respects system reduced-motion setting by rendering the static wordmark.
 */
@Composable
fun TvPlusSplashScreen(
    modifier: Modifier = Modifier,
    onAnimationComplete: () -> Unit = {},
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val animProgress = remember { Animatable(0f) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            animProgress.snapTo(1f)
            delay(SPLASH_MS.toLong())
        } else {
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = SPLASH_MS, easing = LinearEasing),
            )
        }
        onAnimationComplete()
    }

    val splashBg = if (TvIsLightTheme) TvBackground else TvMarkBackground
    val letterColor = inAppMarkLetterColor()
    val plusColor = TvMarkCrimson
    // At the 100% keyframe every part has faded out, so a device with animations turned off
    // must not be handed p = 1 or the intro would be four seconds of black. It gets the
    // assembled mark held still instead.
    val p = if (reducedMotion) REDUCED_MOTION_HOLD else animProgress.value

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(splashBg)
            .testTag("tvplus_splash_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("tvplus_splash_wordmark")
                .semantics { contentDescription = "TV+" },
        ) {
            // The reference artboard is 960x540 with the mark at 640x297, so the mark is two
            // thirds of the width and 55% of the height. Drawn on a full-screen canvas so the
            // parts can travel past the finished mark without being clipped.
            val markW = size.width * (640f / 960f)
            val markH = size.height * (297f / 540f)
            val unit = minOf(markW / VIEWBOX_W, markH / VIEWBOX_H)
            val originX = (size.width - VIEWBOX_W * unit) / 2f
            val originY = (size.height - VIEWBOX_H * unit) / 2f

            // Keyframes from Opening.dc.html, 4s on cubic-bezier(.2,.8,.2,1):
            //   T    0% translateX(-160) opacity 0 -> 20%..90% none, 1 -> 100% opacity 0
            //   V    0%,8% translateY(120) opacity 0 -> 30%..90% none, 1 -> 100% opacity 0
            //   plus 0%,30% scale(0) rotate(-180) opacity 0 -> 45% scale(1.3) -> 55%..90% none
            //        -> 100% scale(1.6) opacity 0
            val tEnter = SplashEasing.transform((p / 0.20f).coerceIn(0f, 1f))
            val tAlpha = when {
                p <= 0.20f -> tEnter
                p <= 0.90f -> 1f
                else -> 1f - SplashEasing.transform(((p - 0.90f) / 0.10f).coerceIn(0f, 1f))
            }
            val tDxUnits = if (p <= 0.20f) -160f * (1f - tEnter) else 0f

            val vEnter = SplashEasing.transform(((p - 0.08f) / 0.22f).coerceIn(0f, 1f))
            val vAlpha = when {
                p <= 0.08f -> 0f
                p <= 0.30f -> vEnter
                p <= 0.90f -> 1f
                else -> 1f - SplashEasing.transform(((p - 0.90f) / 0.10f).coerceIn(0f, 1f))
            }
            val vDyUnits = if (p <= 0.30f) 120f * (1f - vEnter) else 0f

            val plusScale: Float
            val plusRotation: Float
            val plusAlpha: Float
            when {
                p <= 0.30f -> {
                    plusScale = 0f
                    plusRotation = -180f
                    plusAlpha = 0f
                }
                p <= 0.45f -> {
                    val e = SplashEasing.transform(((p - 0.30f) / 0.15f).coerceIn(0f, 1f))
                    plusScale = 1.3f * e
                    plusRotation = -180f * (1f - e)
                    plusAlpha = e
                }
                p <= 0.55f -> {
                    val e = SplashEasing.transform(((p - 0.45f) / 0.10f).coerceIn(0f, 1f))
                    plusScale = 1.3f - 0.3f * e
                    plusRotation = 0f
                    plusAlpha = 1f
                }
                p <= 0.90f -> {
                    plusScale = 1f
                    plusRotation = 0f
                    plusAlpha = 1f
                }
                else -> {
                    val e = SplashEasing.transform(((p - 0.90f) / 0.10f).coerceIn(0f, 1f))
                    plusScale = 1f + 0.6f * e
                    plusRotation = 0f
                    plusAlpha = 1f - e
                }
            }

            withTransform({
                translate(left = originX, top = originY)
                scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero)
            }) {
                withTransform({ translate(left = tDxUnits, top = 0f) }) {
                    drawPath(path = TvMarkPaths.tPath, color = letterColor.copy(alpha = tAlpha))
                }
                withTransform({ translate(left = 0f, top = vDyUnits) }) {
                    drawPath(path = TvMarkPaths.vPath, color = letterColor.copy(alpha = vAlpha))
                }
                withTransform({
                    rotate(degrees = plusRotation, pivot = Offset(PLUS_CX, PLUS_CY))
                    scale(scaleX = plusScale, scaleY = plusScale, pivot = Offset(PLUS_CX, PLUS_CY))
                }) {
                    drawPath(path = TvMarkPaths.plusPath, color = plusColor.copy(alpha = plusAlpha))
                }
            }
        }
    }
}

private const val SPLASH_MS = 4_000

/** 60% of the timeline: the mark assembled and held, before the closing fade. */
private const val REDUCED_MOTION_HOLD = 0.60f

/**
 * 2. Loading screen (3s ease-in-out loop):
 * - Crimson plus ONLY (`M415 15H475V60H520V120H475V165H415V120H370V60H415Z`, `#E11D2E`).
 * - Drawn in `viewBox="345 -10 200 200"`, rendered at 300×300 px, centred on solid `#0B0B0D`.
 * - No wordmark, no rounded-square frame, no text.
 * - Keyframes:
 *   0..50%: 0°, scale 1.0
 *   70%: 90°, scale 1.15
 *   90..100%: 180°, scale 1.0
 * Respects system reduced-motion setting by rendering the static crimson plus.
 */
@Composable
fun TvPlusLoadingOverlay(
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val progress: Float
    if (reducedMotion) {
        progress = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "tvplus_loading_loop")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "tvplus_loading_t",
        )
        progress = animated
    }

    // From Settings.dc.html: rotate 0 to 720 degrees over the first 66.67% of a 3s linear
    // loop, then hold still for the rest of it.
    val plusRotation = 720f * (progress / (2f / 3f)).coerceIn(0f, 1f)
    val plusScale = 1f

    val renderSizeDp = with(LocalDensity.current) { LOADING_RENDER_PX.toDp() }
    val overlayBg = if (TvIsLightTheme) TvBackground else TvMarkBackground
    val plusColor = TvMarkCrimson

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(overlayBg)
            .testTag("tvplus_loading_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(renderSizeDp)
                .testTag("tvplus_loading_plus")
                .semantics { contentDescription = "TV+" },
        ) {
            val scale = minOf(size.width / LOADING_VIEWBOX_SIZE, size.height / LOADING_VIEWBOX_SIZE)
            val dx = (size.width - LOADING_VIEWBOX_SIZE * scale) / 2f
            val dy = (size.height - LOADING_VIEWBOX_SIZE * scale) / 2f
            withTransform({
                translate(left = dx, top = dy)
                scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
                translate(left = -LOADING_VIEWBOX_MIN_X, top = -LOADING_VIEWBOX_MIN_Y)
                rotate(degrees = plusRotation, pivot = Offset(PLUS_CX, PLUS_CY))
                scale(scaleX = plusScale, scaleY = plusScale, pivot = Offset(PLUS_CX, PLUS_CY))
            }) {
                drawPath(path = TvMarkPaths.plusPath, color = plusColor)
            }
        }
    }
}

// Content-region refresh indicator viewBox="370 15 150 150" rendered at 48×48, 46px up from bottom and flush right
private const val LIST_LOADER_VIEWBOX_MIN_X = 370f
private const val LIST_LOADER_VIEWBOX_MIN_Y = 15f
private const val LIST_LOADER_VIEWBOX_SIZE = 150f

val TvSkeletonFillColor = Color(0xFF24242A)

/**
 * 3. List/grid refresh indicator (anchored 46dp up from content region's bottom and flush with its right edge):
 * - 48×48 crimson plus (#E11D2E), plus-only vector, viewBox="370 15 150 150".
 * - 3s linear infinite: rotates 0° -> 720° from 0% to 66.67%, holds at 720° from 66.67% to 100%.
 * - Reduced motion: static, no rotation.
 * - Accessibility semantics: indeterminate progress bar with "Loading" description.
 */
@Composable
fun TvPlusListLoader(
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val progress: Float
    if (reducedMotion) {
        progress = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "tvplus_list_refresh")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "tvplus_list_t",
        )
        progress = animated
    }

    val rotationDegrees = if (reducedMotion) {
        0f
    } else if (progress < (2f / 3f)) {
        (progress / (2f / 3f)) * 720f
    } else {
        720f
    }

    val loadingLabel = tr(R.string.cd_loading)
    val plusColor = TvCyan

    Canvas(
        modifier = modifier
            .size(48.dp)
            .testTag("tvplus_list_loader")
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                contentDescription = loadingLabel
            },
    ) {
        val scale = minOf(size.width / LIST_LOADER_VIEWBOX_SIZE, size.height / LIST_LOADER_VIEWBOX_SIZE)
        val dx = (size.width - LIST_LOADER_VIEWBOX_SIZE * scale) / 2f
        val dy = (size.height - LIST_LOADER_VIEWBOX_SIZE * scale) / 2f
        withTransform({
            translate(left = dx, top = dy)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            translate(left = -LIST_LOADER_VIEWBOX_MIN_X, top = -LIST_LOADER_VIEWBOX_MIN_Y)
            rotate(degrees = rotationDegrees, pivot = Offset(PLUS_CX, PLUS_CY))
        }) {
            drawPath(path = TvMarkPaths.plusPath, color = plusColor)
        }
    }
}

/**
 * Shared 1.6s ease-in-out pulse opacity (100% <-> 40%) for empty-state skeleton grids.
 * Static at 0.70f when system reduced motion is enabled.
 */
@Composable
fun rememberSkeletonPulseAlpha(): Float {
    val reducedMotion = rememberReducedMotionEnabled()
    if (reducedMotion) return 0.70f
    val transition = rememberInfiniteTransition(label = "tvplus_skeleton_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.40f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = EaseInOutEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "tvplus_skeleton_alpha",
    )
    return alpha
}

@Composable
fun TvSkeletonCard(
    modifier: Modifier = Modifier,
    pulseAlpha: Float = rememberSkeletonPulseAlpha(),
    cornerRadius: Dp = 12.dp,
) {
    val baseColor = if (TvIsLightTheme) Color(0xFFDCDFE6) else TvSkeletonFillColor
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(baseColor.copy(alpha = pulseAlpha)),
    )
}
