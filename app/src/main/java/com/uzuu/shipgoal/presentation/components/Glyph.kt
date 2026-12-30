package com.uzuu.shipgoal.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser

/** 24-unit line icons shared with the ShipGoal prototype. */
internal enum class Glyph(path: String, val line: Float) {
    Bolt("M13 2L4 14h7l-1 8 9-12h-7l1-8z", 2f),
    Wallet("M19 7V4H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3v2a1 1 0 0 1-1 1H5a2 2 0 0 1-2-2V6 M20 13v4", 1.9f),
    Plus("M12 5v14M5 12h14", 2.2f),
    Check("M20 6L9 17l-5-5", 2.2f),
    Edit("M12 20h9 M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z", 1.9f),
    Trash("M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6", 1.9f),
    Coffee("M17 8h1a4 4 0 0 1 0 8h-1M3 8h14v9a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V8zM6 2v3M10 2v3M14 2v3", 1.9f),
    Cpu("M8 6H16Q18 6 18 8V16Q18 18 16 18H8Q6 18 6 16V8Q6 6 8 6Z M9 1v3M15 1v3M9 20v3M15 20v3M20 9h3M20 15h3M1 9h3M1 15h3", 1.9f),
    Fuel("M3 22V5a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v17M3 22h10M7 7h2M13 10h2a2 2 0 0 1 2 2v6a2 2 0 0 0 4 0V9l-3-3", 1.9f),
    Home("M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1v-9.5z", 1.9f),
    Package("M12 2l9 4.5v11L12 22l-9-4.5v-11L12 2z M12 22V11M21 6.5l-9 4.5-9-4.5", 1.9f),
    Refresh("M3 12a9 9 0 1 0 3-6.7L3 8 M3 3v5h5", 2f),
    Ride("M3 14l2-7h14l2 7v5H3zM3 13h18M6 16h2m8 0h2M5 19v2m14-2v2", 1.7f),
    Book("M12 6Q7 3 2 5v14q5-2 10 1 5-3 10-1V5q-5-2-10 1v14", 1.7f),
    Gift("M3 9h18v4H3zM5 13v8h14v-8M12 9v12M12 9C1 9 6-4 12 9c11 0 6-13 0 0", 1.7f),
    Music("M9 17V5l11-2v12M9 9l11-2M9 17a3 3 0 1 0 0 .1M20 15a3 3 0 1 0 0 .1", 1.7f),
    Bag("M4 7h16l1 14H3zM9 9V6a3 3 0 0 1 6 0v3", 1.7f),
    Heart("M12 21L3 12C-2 4 7 0 12 7c5-7 14-3 9 5z", 1.7f),
    Star("M12 2l3 7 7 1-5 5 1 7-6-4-6 4 1-7-5-5 7-1z", 1.7f),
    Gear("M10 2h4l.7 2.6 2 .9 2.5-1.1 2 3.4-2 1.9v4.6l2 1.9-2 3.4-2.5-1.1-2 .9L14 22h-4l-.7-2.6-2-.9-2.5 1.1-2-3.4 2-1.9V9.7l-2-1.9 2-3.4 2.5 1.1 2-.9zM15.5 12a3.5 3.5 0 1 1-7 0 3.5 3.5 0 1 1 7 0", 1.8f),
    BackIcon("M14 5l-7 7 7 7", 1.8f),
    ImageIcon("M4 3h16v18H4zM4 17l5-5 4 4 3-3 4 4M16 8a2 2 0 1 1-4 0 2 2 0 1 1 4 0", 1.8f),
    Download("M12 3v12m-5-5 5 5 5-5M4 15v5h16v-5", 1.8f),
    Upload("M12 15V3m-5 5 5-5 5 5M4 15v5h16v-5", 1.8f),
    Bell("M5 10a7 7 0 1 1 14 0c0 4 2.5 5.5 2.5 7H2.5C2.5 15.5 5 14 5 10M10 20a2.3 2.3 0 0 0 4 0", 1.8f),
    Sun("M16.5 12a4.5 4.5 0 1 1-9 0 4.5 4.5 0 1 1 9 0M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.4 1.4M17.6 17.6L19 19M5 19l1.4-1.4M17.6 6.4L19 5", 1.8f),
    Moon("M20.8 14A9 9 0 0 1 10 3.2 9 9 0 1 0 20.8 14Z", 1.8f),
    Device("M7 2h10a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2M10 18h4", 1.8f),
    Crown("M3 6l5 4 4-7 4 7 5-4-2 11H5zM6 21h12", 1.8f),
    Chart("M4 20V10h3v10zM11 20V4h3v16zM18 20V8h3v12z", 2f),
    Calendar("M4 5h16v16H4zM4 10h16M8 3v4M16 3v4", 1.8f),
    ArrowIn("M5 19L19 5M5 7V19H17", 2f),
    ArrowOut("M5 19L19 5M7 5H19V17", 2f);

    val shape = requireNotNull(PathParser.createPathFromPathData(path)).asComposePath()
}

@Composable
internal fun Symbol(
    glyph: Glyph, size: Dp = 18.dp, color: Color = LocalContentColor.current,
    modifier: Modifier = Modifier, stroke: Float = glyph.line
) {
    Canvas(modifier.size(size)) {
        scale(this.size.minDimension / 24f, pivot = Offset.Zero) {
            drawPath(glyph.shape, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
