package com.uzuu.shipgoal.presentation.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import com.uzuu.shipgoal.presentation.theme.Appearance
import com.uzuu.shipgoal.presentation.theme.ShipColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class Mark(
    val name: String,
    val body: Path,
    val detail: Path? = null,
    val opacity: Float = 1f,
    val turn: Float = 0f
)

private fun markPath(data: String, evenOdd: Boolean = false): Path =
    requireNotNull(PathParser.createPathFromPathData(data)).asComposePath().apply {
        if (evenOdd) fillType = PathFillType.EvenOdd
    }

// Original 48 × 48 paths from the ShipGoal prototype. Decode only once.
internal val logoMarks = linkedMapOf(
    "bolt" to Mark("Tia chớp",
        markPath("M28 4L9 27H21L18 44L39 19H26Z")
    ),
    "star" to Mark("Sao mai",
        markPath("M24 1Q26 21 45 24Q26 27 24 47Q22 27 3 24Q22 21 24 1Z"),
        markPath("M39 4L41 10L47 12L41 14L39 20L37 14L31 12L37 10Z")
    ),
    "sail" to Mark("Cánh buồm",
        markPath("M23 4L6 32H23ZM26 9L40 32H26ZM4 35H44L35 42H13Z")
    ),
    "leaf" to Mark("Mầm xanh",
        markPath("M21 31Q1 32 4 11Q26 12 21 31M25 31Q21 6 44 4Q47 29 25 31M21 28H26V44H21Z")
    ),
    "plane" to Mark("Máy bay giấy",
        markPath("M3 20Q1 19 4 18L43 4Q46 3 45 6L34 42Q33 45 31 43L20 29L38 10L15 25Z"),
        markPath("M16 29L22 36L16 41Z"), 0.7f
    ),
    "cat" to Mark("Mèo con",
        markPath("M6 19Q4 9 7 5Q12 5 18 12Q24 10 30 12Q36 5 41 5Q44 9 42 19C51 35 38 42 24 42S-3 35 6 19ZM12 26a3 4 0 1 0 6 0a3 4 0 1 0-6 0ZM30 26a3 4 0 1 0 6 0a3 4 0 1 0-6 0ZM20 31Q24 29 28 31L24 35Z", evenOdd = true)
    ),
    "lotus" to Mark("Hoa sen",
        markPath("M24 3Q39 21 24 35Q9 21 24 3ZM6 12L14 16Q13 27 21 36Q5 32 6 12ZM42 12L34 16Q35 27 27 36Q43 32 42 12Z"),
        markPath("M2 27Q11 38 24 39Q37 38 46 27Q44 43 24 43Q4 43 2 27Z"), 0.65f
    ),
    "butterfly" to Mark("Cánh bướm",
        markPath("M24 20C16 8 2 2 2 11Q2 22 11 25C-3 35 14 51 23 32L24 37L25 32C34 51 51 35 37 25Q46 22 46 11C46 2 32 8 24 20ZM8 13Q15 15 19 23Q10 21 8 13ZM40 13Q33 15 29 23Q38 21 40 13Z", evenOdd = true),
        markPath("M17 8L24 21L31 8L29 7L24 16L19 7Z")
    ),
    "moon" to Mark("Trăng khuyết",
        markPath("M25 3A21 21 0 1 0 45 29A17 17 0 0 1 25 3Z"),
        markPath("M36 5Q37 14 45 15Q37 16 36 25Q35 16 27 15Q35 14 36 5Z")
    ),
    "rocket" to Mark("Tên lửa",
        markPath("M24 0Q38 12 32 33H16Q10 12 24 0ZM19 17a5 5 0 1 0 10 0a5 5 0 1 0-10 0ZM11 21L13 32L5 37Q3 26 11 21ZM37 21L35 32L43 37Q45 26 37 21Z", evenOdd = true),
        markPath("M19 36H29Q28 43 24 48Q20 43 19 36Z"), 0.72f, turn = 45f
    ),
    "peaks" to Mark("Đỉnh núi",
        markPath("M1 41L18 7L35 41ZM12 26L18 15L24 26L18 23ZM29 11a6 6 0 1 0 12 0a6 6 0 1 0-12 0Z", evenOdd = true),
        markPath("M28 20L32 14L47 41H38Z"), 0.67f
    ),
    "clover" to Mark("Cỏ bốn lá",
        markPath("M23 20C6 8 18-3 23 5C28-3 40 8 23 20ZM20 23C8 40-3 28 5 23C-3 18 8 6 20 23ZM26 23C38 6 49 18 41 23C49 28 38 40 26 23ZM23 26C40 38 28 49 23 41C18 49 6 38 23 26Z"),
        markPath("M29 29Q36 36 44 37L42 41Q34 39 29 29Z")
    ),
    "crown" to Mark("Vương miện",
        markPath("M3 11L15 20L24 5L33 20L45 11L40 34H8ZM24 17L20 23L24 29L28 23ZM10.5 37H37.5a2.5 2.5 0 0 1 0 5H10.5a2.5 2.5 0 0 1 0-5Z", evenOdd = true)
    )
)

@Composable
internal fun LogoMark(id: String, tint: Color, modifier: Modifier = Modifier) {
    val mark = logoMarks[id] ?: logoMarks.getValue("bolt")
    Canvas(modifier.size(32.dp)) {
        val side = size.minDimension
        withTransform({
            translate((size.width - side) / 2, (size.height - side) / 2)
            scale(side / 48f, side / 48f, Offset.Zero)
            rotate(mark.turn, Offset(24f, 24f))
        }) {
            drawPath(mark.body, tint)
            mark.detail?.let { drawPath(it, tint, alpha = mark.opacity) }
        }
    }
}

@Composable
fun AppLogo(look: Appearance, modifier: Modifier = Modifier) {
    if (look.logo == "photo" && look.photo.isNotEmpty()) {
        val photo by produceState<ImageBitmap?>(null, look.photo) {
            value = withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = Base64.decode(look.photo, Base64.NO_WRAP)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
        photo?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                modifier = modifier.size(32.dp),
                contentScale = if (look.crop) ContentScale.Crop else ContentScale.Fit
            )
            return
        }
    }
    LogoMark(look.logo, ShipColors.Primary, modifier)
}
