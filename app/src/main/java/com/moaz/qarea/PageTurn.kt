package com.moaz.qarea

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Tajawal = FontFamily(Font(R.font.tajawal_regular))

/**
 * The page turn, as its own component.
 *
 * [progress] is 1f when the page has settled in the middle of the screen and
 * moves to 0f as it is pushed off in [direction] (+1 = the page leaves to the
 * right, -1 = to the left). The reader owns the value: it follows the finger
 * while dragging and animates to 1f when the turn completes, so the motion pass
 * can change how it looks without touching the reader's state machine.
 */
@Composable
fun PageTurnView(
    bitmap: Bitmap?,
    progress: Float,
    direction: Int,
    widthPx: Int,
    placeholder: String? = null,
    modifier: Modifier = Modifier
) {
    val p = progress.coerceIn(0f, 1f)
    if (bitmap == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (placeholder != null) {
                Text(text = placeholder, color = Muted, fontFamily = Tajawal, fontSize = 13.sp)
            }
        }
        return
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = (1f - p) * widthPx * direction
                alpha = 0.35f + 0.65f * p
                shadowElevation = 8f
                shape = RoundedCornerShape(3.dp)
                clip = false
            }
    )
}
