package com.moamen.thabat.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Outline icons for the bottom bar, matching the prototype. */
object NavIcons {
    private fun outline(name: String, vararg paths: String): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        paths.forEach { d ->
            builder.addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return builder.build()
    }

    private const val CIRCLE = "M12,3a9,9 0 1,0 0.01,0z"

    val today: ImageVector by lazy { outline("today", CIRCLE, "M8,12.5l2.5,2.5L16,9.5") }
    val prayer: ImageVector by lazy { outline("prayer", CIRCLE, "M12,7v5l3,2") }
    val quran: ImageVector by lazy {
        outline("quran", "M12,6.5c-2,-1.5 -5,-2 -8,-1.5v13c3,-0.5 6,0 8,1.5c2,-1.5 5,-2 8,-1.5V5c-3,-0.5 -6,0 -8,1.5z", "M12,6.5V19.5")
    }
    val goals: ImageVector by lazy {
        outline("goals", CIRCLE, "M12,7a5,5 0 1,0 0.01,0z", "M12,11.5a0.5,0.5 0 1,0 0.01,0z")
    }
    val dashboard: ImageVector by lazy { outline("dashboard", "M5,20V11", "M12,20V4", "M19,20v-6", "M3,20h18") }
}
