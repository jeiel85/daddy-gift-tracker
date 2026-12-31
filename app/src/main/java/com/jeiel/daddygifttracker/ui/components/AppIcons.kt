package com.jeiel.daddygifttracker.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** 굵기가 같은 선으로만 그린 아이콘. */
object AppIcons {
    private fun icon(name: String, data: String, filled: Boolean = false, mirror: Boolean = false, width: Float = 1.8f) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).addPath(
            pathData = addPathNodes(data),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()

    private const val STAR = "M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.9-5.2-2.8-5.2 2.8 1-5.9L3.5 9.7l5.9-.8z"

    val Ledger by lazy { icon("ledger", "M6 3.5h12.5v17H6zM9.5 3.5v17M12.5 8h3.5M12.5 12h3.5") }
    val People by lazy { icon("people", "M12 11.5a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.5 20.5c0-4 3.4-6 7.5-6s7.5 2 7.5 6") }
    val Envelope by lazy { icon("envelope", "M7 2.5h10v19H7zM7 6.5l5 2.5 5-2.5M12 12v5") }
    val More by lazy { icon("more", "M4.5 7h15M4.5 12h15M4.5 17h15") }
    val Dots by lazy { icon("dots", "M12 5.500v.1M12 12v.1M12 18.500v.1", width = 2.6f) }
    val Plus by lazy { icon("plus", "M12 5v14M5 12h14") }
    val Back by lazy { icon("back", "M15 5l-7 7 7 7", mirror = true) }
    val Forward by lazy { icon("forward", "M9 5l7 7-7 7", mirror = true) }
    val Close by lazy { icon("close", "M6 6l12 12M18 6L6 18") }
    val Search by lazy { icon("search", "M10.5 17a6.5 6.5 0 1 0 0-13 6.5 6.5 0 0 0 0 13zM15.5 15.5L20.5 20.5") }
    val Calendar by lazy { icon("calendar", "M4 5.5h16v15H4zM4 10h16M8 3v4M16 3v4") }
    val Phone by lazy { icon("phone", "M5 4h4l1.7 4.3-2.4 1.9a12 12 0 0 0 5.5 5.5l1.9-2.4L20 15v4a1.5 1.5 0 0 1-1.6 1.5C10.600 20 4 13.400 3.500 5.600A1.500 1.500 0 0 1 5 4z") }
    val Star by lazy { icon("star", STAR) }
    val StarFilled by lazy { icon("star-filled", STAR, filled = true) }
    val Check by lazy { icon("check", "M5 12.500l4.500 4.500L19 7") }
    val Edit by lazy { icon("edit", "M4.500 19.500l1-4L16 5l3 3L8.500 18.500zM13.500 7.500l3 3") }
    val Trash by lazy { icon("trash", "M4.500 7h15M9.500 7V4h5v3M6.500 7l.8 13h9.400l.8-13M10.300 11v5.500M13.700 11v5.500") }
    val Chart by lazy { icon("chart", "M4 20.500h16M7 17v-5M12 17V5M17 17V9") }
    val Paste by lazy { icon("paste", "M9 4.500H6v16h12v-16h-3M9 3h6v3.500H9zM9 11h6M9 15h4") }
}
