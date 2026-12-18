package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.NexusBackground
import com.example.ui.theme.NexusFollow
import com.example.ui.theme.NexusLive
import com.example.ui.theme.NexusSurface
import com.example.ui.theme.NexusTextPrimary
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.isArabicScript

// ---------------------------------------------------------------------------
// TRANNO identity (ترانو).
//
// One mark, two wordmarks. The mark is a T: the bar is the scoreline, the stem is the
// tick, and both ends are cut at 45 degrees. The point list below is the whole
// definition - no ring, no container, no gradient, no background shape, and no bitmap,
// because the diagonal cuts are the whole point and a PNG would stair-edge them.
//
// The colours here read the app's own tokens rather than repeating hex: the palette has
// one owner (Color.kt) and a brand file that copies values becomes a second one.
// ---------------------------------------------------------------------------

object TrannoBrand {

    val Ground = NexusBackground
    val Surface = NexusSurface
    val Primary = NexusTextPrimary
    val Secondary = NexusTextSecondary
    val Live = NexusLive
    val Following = NexusFollow

    /** The T, on a 24-unit grid, filled. */
    private val BAR = listOf(
        Offset(1.5f, 4f), Offset(22.5f, 4f), Offset(18.5f, 8f), Offset(1.5f, 8f)
    )
    private val STEM = listOf(
        Offset(10f, 8f), Offset(14f, 8f), Offset(14f, 20f), Offset(10f, 16f)
    )

    private const val GRID = 24f

    /** The floor. Below this the mark is not drawn at all - there is no small variant. */
    val MARK_FLOOR = 24.dp

    val MARK_HEADER = 24.dp
    val MARK_LAUNCHER = 52.dp
    val MARK_STACKED = 56.dp
    val GAP_MARK_WORD = 8.dp

    /** The Latin wordmark's cap height at header size, and its floor. */
    val WORD_CAP_HEADER = 18.dp
    val WORD_CAP_FLOOR = 12.dp

    /**
     * The mark. Nothing is drawn under 24dp: a mark that has to be squinted at is not a
     * mark, and the spec has no 16dp variant.
     */
    @Composable
    fun Mark(size: Dp = MARK_HEADER, tint: Color = Primary, modifier: Modifier = Modifier) {
        if (size < MARK_FLOOR) return
        Canvas(modifier.size(size)) {
            val u = this.size.minDimension / GRID
            val path = Path().apply {
                BAR.forEachIndexed { i, p ->
                    if (i == 0) moveTo(p.x * u, p.y * u) else lineTo(p.x * u, p.y * u)
                }
                close()
                STEM.forEachIndexed { i, p ->
                    if (i == 0) moveTo(p.x * u, p.y * u) else lineTo(p.x * u, p.y * u)
                }
                close()
            }
            drawPath(path, color = tint, style = Fill)
        }
    }
}

/**
 * The bundled faces. Noto Sans Black keeps its A and R open at the 12dp floor, and Noto
 * Sans Arabic Bold keeps the Arabic wordmark from falling back to the system Naskh.
 * Both are subset to the letters of the two wordmarks, which is 16 KB together rather
 * than 840 KB, so the pair costs the APK almost nothing.
 */
val TrannoLatinFamily: FontFamily = FontFamily(
    Font(R.font.noto_sans_black, FontWeight.Black)
)

val TrannoArabicFamily: FontFamily = FontFamily(
    Font(R.font.noto_sans_arabic_bold, FontWeight.Bold)
)

/**
 * The Latin wordmark: uppercase TRANNO, tracking -0.02em, cap height from the caller.
 * Below a 12dp cap the wordmark is not used; the mark carries the brand alone.
 */
fun trannoLatin(cap: Dp): TextStyle = TextStyle(
    fontFamily = TrannoLatinFamily,
    fontWeight = FontWeight.Black,
    // Noto Sans' cap height is 0.714em, so a 18dp cap is a 25.2sp size.
    fontSize = (cap.value * 1.4f).sp,
    letterSpacing = (-0.02f).em,
    textDirection = TextDirection.Ltr
)

/**
 * The Arabic wordmark: ترانو, tracking 0. That zero is not a preference - any tracking
 * pulls a connected script apart - so it is set here and nowhere else can change it.
 */
fun trannoArabic(size: TextUnit): TextStyle = TextStyle(
    fontFamily = TrannoArabicFamily,
    fontWeight = FontWeight.Bold,
    fontSize = size,
    letterSpacing = 0.sp,
    textDirection = TextDirection.Rtl
)

/**
 * The lockup: mark, 8dp, wordmark - the Arabic one in an Arabic screen and the Latin one
 * otherwise. They are never set on one line and never matched on width; the two are
 * matched on weight and height only.
 */
@Composable
fun TrannoLockup(
    modifier: Modifier = Modifier,
    markSize: Dp = TrannoBrand.MARK_HEADER,
    cap: Dp = TrannoBrand.WORD_CAP_HEADER,
    tint: Color = NexusTextPrimary,
    markTint: Color = NexusTextPrimary
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        TrannoBrand.Mark(size = markSize, tint = markTint)
        Spacer(Modifier.width(TrannoBrand.GAP_MARK_WORD))
        if (isArabicScript()) {
            Text(text = "ترانو", style = trannoArabic(size = (cap.value * 1.06f).sp).copy(color = tint))
        } else {
            Text(text = "TRANNO", style = trannoLatin(cap = cap).copy(color = tint))
        }
    }
}
