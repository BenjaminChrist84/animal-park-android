package io.github.benjaminchrist84.animalpark.feature.rabbit

import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.PixelSprite

/** The colours of the rabbit's screens: chunky borders and hard shadows, an old console look. */
internal object RabbitColors {
    val Ink = Color(0xFF3A2430)
    val Paper = Color(0xFFFFF8E8)
    val Orange = Color(0xFFFF8C42)
    val OrangeDark = Color(0xFFC85418)
    val Gold = Color(0xFFF7C531)
    val GoldDark = Color(0xFFC98D12)
    val StarOff = Color(0xFFC9C2B4)
    val Focus = Color(0xFF4AA3DF)
    val TimerLow = Color(0xFFFFD9D0)
    val Night = Color(0xFF1D1A2E)
}

/** A hard shadow [depth] below the element, in [colour], with the element's rounded [corner]. */
internal fun Modifier.hardShadow(depth: Dp, corner: Dp, colour: Color = RabbitColors.Ink): Modifier = drawBehind {
    drawRoundRect(colour, topLeft = Offset(0f, depth.toPx()), size = size, cornerRadius = CornerRadius(corner.toPx()))
}

/** A panel with an ink border and a hard shadow. */
internal fun Modifier.chunky(
    background: Color = RabbitColors.Paper,
    border: Dp = 3.dp,
    corner: Dp = 8.dp,
    shadow: Dp = 3.dp,
    borderColour: Color = RabbitColors.Ink,
    shadowColour: Color = RabbitColors.Ink,
): Modifier {
    val shape = RoundedCornerShape(corner)
    return this
        .hardShadow(shadow, corner, shadowColour)
        .clip(shape)
        .background(background, shape)
        .border(border, borderColour, shape)
}

/** A paper button with an ink border, as on the web ("Quit", "Hear again"). The label sits in its middle. */
@Composable
internal fun ChunkyButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, label: String? = null) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = Dimens.MinTouchTarget, minWidth = Dimens.MinTouchTarget)
            .chunky(shadow = 4.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .then(
                if (label != null) {
                    Modifier.clearAndSetSemantics {
                        contentDescription = label
                        role = Role.Button
                    }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = RabbitColors.Ink, maxLines = 1)
    }
}

/** A pixel sprite as an image, scaled without smoothing. */
@Composable
internal fun PixelIcon(sprite: PixelSprite, modifier: Modifier = Modifier, grey: Boolean = false) {
    val image = remember(sprite) { PixelBitmaps.of(sprite).asImageBitmap() }
    PixelImage(image, modifier, grey)
}

/** A pixel picture, scaled without smoothing; [grey] takes its colours away (a locked course). */
@Composable
internal fun PixelImage(image: ImageBitmap, modifier: Modifier = Modifier, grey: Boolean = false, scale: ContentScale = ContentScale.Fit) {
    Image(
        bitmap = image,
        contentDescription = null,
        filterQuality = FilterQuality.None,
        contentScale = scale,
        colorFilter = if (grey) GREY else null,
        modifier = modifier,
    )
}

private val GREY = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** Whether the system asks for less motion ("Remove animations"). */
@Composable
internal fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
