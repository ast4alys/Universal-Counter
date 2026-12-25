package com.ast4alys.universalcounter.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Lightweight vector glyphs matching the v2 reference designs. */
object AppIcons {
    val Today: ImageVector by lazy {
        vector("Today") {
            // M3 3h8v8H3z M13 3h8v5h-8z M13 10h8v11h-8z M3 13h8v8H3z
            moveTo(3f, 3f); horizontalLineToRelative(8f); verticalLineToRelative(8f); horizontalLineTo(3f); close()
            moveTo(13f, 3f); horizontalLineToRelative(8f); verticalLineToRelative(5f); horizontalLineToRelative(-8f); close()
            moveTo(13f, 10f); horizontalLineToRelative(8f); verticalLineToRelative(11f); horizontalLineToRelative(-8f); close()
            moveTo(3f, 13f); horizontalLineToRelative(8f); verticalLineToRelative(8f); horizontalLineTo(3f); close()
        }
    }

    val History: ImageVector by lazy {
        vector("History") {
            // M3 20h18v2H3z M5 11h3v7H5z M10.5 4h3v14h-3z M16 8h3v10h-3z
            moveTo(3f, 20f); horizontalLineToRelative(18f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(5f, 11f); horizontalLineToRelative(3f); verticalLineToRelative(7f); horizontalLineTo(5f); close()
            moveTo(10.5f, 4f); horizontalLineToRelative(3f); verticalLineToRelative(14f); horizontalLineToRelative(-3f); close()
            moveTo(16f, 8f); horizontalLineToRelative(3f); verticalLineToRelative(10f); horizontalLineToRelative(-3f); close()
        }
    }

    val Settings: ImageVector by lazy {
        vector("Settings") {
            // M3 6h8v2H3z M15 6h6v2h-6z M11 3h4v8h-4z M3 16h3v2H3z M10 16h11v2H10z M6 13h4v8H6z
            moveTo(3f, 6f); horizontalLineToRelative(8f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(15f, 6f); horizontalLineToRelative(6f); verticalLineToRelative(2f); horizontalLineToRelative(-6f); close()
            moveTo(11f, 3f); horizontalLineToRelative(4f); verticalLineToRelative(8f); horizontalLineToRelative(-4f); close()
            moveTo(3f, 16f); horizontalLineToRelative(3f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(10f, 16f); horizontalLineToRelative(11f); verticalLineToRelative(2f); horizontalLineTo(10f); close()
            moveTo(6f, 13f); horizontalLineToRelative(4f); verticalLineToRelative(8f); horizontalLineTo(6f); close()
        }
    }

    val Plus: ImageVector by lazy {
        vector("Plus") {
            moveTo(11f, 5f); horizontalLineToRelative(2f); verticalLineToRelative(6f); horizontalLineToRelative(6f)
            verticalLineToRelative(2f); horizontalLineToRelative(-6f); verticalLineToRelative(6f)
            horizontalLineToRelative(-2f); verticalLineToRelative(-6f); horizontalLineTo(5f)
            verticalLineToRelative(-2f); horizontalLineToRelative(6f); close()
        }
    }

    val Minus: ImageVector by lazy {
        vector("Minus") {
            moveTo(5f, 11f); horizontalLineToRelative(14f); verticalLineToRelative(2f); horizontalLineTo(5f); close()
        }
    }

    val MoreVert: ImageVector by lazy {
        vector("MoreVert") {
            // Three crisp dots stacked vertically
            moveTo(10.5f, 5.5f); horizontalLineToRelative(3f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); close()
            moveTo(10.5f, 10.5f); horizontalLineToRelative(3f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); close()
            moveTo(10.5f, 15.5f); horizontalLineToRelative(3f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); close()
        }
    }

    val ChevronLeft: ImageVector by lazy {
        vector("ChevronLeft") {
            moveTo(15.4f, 7.4f); lineTo(14f, 6f); lineTo(8f, 12f); lineTo(14f, 18f); lineTo(15.4f, 16.6f)
            lineTo(10.8f, 12f); close()
        }
    }

    val ChevronRight: ImageVector by lazy {
        vector("ChevronRight") {
            moveTo(10f, 6f); lineTo(8.6f, 7.4f); lineTo(13.2f, 12f); lineTo(8.6f, 16.6f); lineTo(10f, 18f)
            lineTo(16f, 12f); close()
        }
    }

    private fun vector(
        name: String,
        builder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(fill = SolidColor(Color.Black), pathBuilder = builder).build()
}
