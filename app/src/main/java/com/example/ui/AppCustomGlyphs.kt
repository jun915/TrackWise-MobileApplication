package com.example.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Handcrafted, Lucide / Phosphor-inspired modern rounded 24dp vector glyphs.
 * Every major app section gets its own distinct, unmistakable domain silhouette
 * with consistent 2dp rounded strokes so there are zero icon duplicates across the app.
 */
object AppCustomGlyphs {

    private fun roundedStrokeVector(
        name: String,
        strokeWidth: Float = 2f,
        block: ImageVector.Builder.(SolidColor) -> Unit
    ): ImageVector {
        val stroke = SolidColor(Color.Black)
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            block(stroke)
        }.build()
    }

    private fun ImageVector.Builder.strokePath(
        stroke: SolidColor,
        strokeWidth: Float = 2f,
        pathBuilder: PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = stroke,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathBuilder
        )
    }

    private fun ImageVector.Builder.fillPath(
        fill: SolidColor,
        pathBuilder: PathBuilder.() -> Unit
    ) {
        path(
            fill = fill,
            pathFillType = PathFillType.NonZero,
            pathBuilder = pathBuilder
        )
    }

    private fun PathBuilder.roundedRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
        moveTo(x + r, y)
        lineTo(x + w - r, y)
        quadTo(x + w, y, x + w, y + r)
        lineTo(x + w, y + h - r)
        quadTo(x + w, y + h, x + w - r, y + h)
        lineTo(x + r, y + h)
        quadTo(x, y + h, x, y + h - r)
        lineTo(x, y + r)
        quadTo(x, y, x + r, y)
        close()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, false, true, cx + r, cy)
        arcTo(r, r, 0f, false, true, cx - r, cy)
        close()
    }

    /** 1. Dashboard: Modern asymmetric bento layout grid */
    val DashboardBento: ImageVector by lazy {
        roundedStrokeVector("DashboardBento") { s ->
            strokePath(s) { roundedRect(3f, 3f, 8f, 10f, 2.2f) }
            strokePath(s) { roundedRect(13f, 3f, 8f, 6f, 2.2f) }
            strokePath(s) { roundedRect(13f, 11f, 8f, 10f, 2.2f) }
            strokePath(s) { roundedRect(3f, 15f, 8f, 6f, 2.2f) }
        }
    }

    /** 2. Tasks: Rounded checklist box with protruding crisp checkmark */
    val TasksCheckBox: ImageVector by lazy {
        roundedStrokeVector("TasksCheckBox") { s ->
            strokePath(s) {
                moveTo(20f, 11.5f)
                verticalLineTo(18f)
                quadTo(20f, 20.5f, 17.5f, 20.5f)
                horizontalLineTo(6.5f)
                quadTo(4f, 20.5f, 4f, 18f)
                verticalLineTo(6.5f)
                quadTo(4f, 4f, 6.5f, 4f)
                horizontalLineTo(15f)
            }
            strokePath(s) {
                moveTo(8.5f, 11.8f)
                lineTo(11.3f, 14.6f)
                lineTo(20.2f, 5.5f)
            }
        }
    }

    /** 3. Habits: Streak flame inside circular momentum loop */
    val HabitsStreak: ImageVector by lazy {
        roundedStrokeVector("HabitsStreak") { s ->
            strokePath(s) {
                moveTo(12.2f, 3.2f)
                curveTo(14.8f, 6.2f, 18f, 8.8f, 18f, 13.3f)
                curveTo(18f, 17.2f, 15.2f, 20.4f, 12f, 20.4f)
                curveTo(8.5f, 20.4f, 6f, 17.4f, 6f, 13.7f)
                curveTo(6f, 11.4f, 7.2f, 9.4f, 8.8f, 8f)
                curveTo(8.7f, 9.8f, 9.6f, 10.9f, 10.6f, 11.2f)
                curveTo(10.1f, 8.6f, 11.1f, 5.4f, 12.2f, 3.2f)
                close()
            }
            strokePath(s, 1.8f) {
                moveTo(12f, 17.5f)
                curveTo(13.3f, 17.5f, 14.2f, 16.5f, 14.2f, 15.1f)
                curveTo(14.2f, 13.9f, 13.2f, 13f, 12.1f, 12.1f)
                curveTo(11.1f, 13.1f, 10.2f, 14.2f, 10.2f, 15.3f)
                curveTo(10.2f, 16.6f, 11f, 17.5f, 12f, 17.5f)
                close()
            }
        }
    }

    /** 4. Habit Breaker: Broken chain links with freedom sparks */
    val HabitBreakerChain: ImageVector by lazy {
        roundedStrokeVector("HabitBreakerChain") { s ->
            strokePath(s) {
                moveTo(9.5f, 14.5f)
                lineTo(7.2f, 16.8f)
                arcTo(3.2f, 3.2f, 0f, true, true, 2.7f, 12.3f)
                lineTo(5.6f, 9.4f)
                arcTo(3.2f, 3.2f, 0f, false, true, 9.6f, 9f)
            }
            strokePath(s) {
                moveTo(14.5f, 9.5f)
                lineTo(16.8f, 7.2f)
                arcTo(3.2f, 3.2f, 0f, true, true, 21.3f, 11.7f)
                lineTo(18.4f, 14.6f)
                arcTo(3.2f, 3.2f, 0f, false, true, 14.4f, 15f)
            }
            // Snap sparks at center break
            strokePath(s, 1.9f) {
                moveTo(8f, 4.5f)
                lineTo(9.2f, 6.2f)
                moveTo(16f, 19.5f)
                lineTo(14.8f, 17.8f)
                moveTo(19.5f, 16.5f)
                lineTo(17.7f, 15.5f)
                moveTo(4.5f, 7.5f)
                lineTo(6.3f, 8.5f)
            }
        }
    }

    /** 5. Notes & Notebooks: Notebook page with pen nib accent */
    val NotesFountain: ImageVector by lazy {
        roundedStrokeVector("NotesFountain") { s ->
            strokePath(s) {
                moveTo(13.5f, 3.5f)
                horizontalLineTo(6.5f)
                quadTo(4.5f, 3.5f, 4.5f, 5.5f)
                verticalLineTo(18.5f)
                quadTo(4.5f, 20.5f, 6.5f, 20.5f)
                horizontalLineTo(17.5f)
                quadTo(19.5f, 20.5f, 19.5f, 18.5f)
                verticalLineTo(12.5f)
            }
            strokePath(s) {
                moveTo(8f, 9f)
                horizontalLineTo(11.5f)
                moveTo(8f, 13f)
                horizontalLineTo(10.5f)
                moveTo(8f, 17f)
                horizontalLineTo(14.5f)
            }
            strokePath(s) {
                moveTo(18.5f, 3.2f)
                arcTo(1.7f, 1.7f, 0f, false, true, 20.9f, 5.6f)
                lineTo(14.6f, 11.9f)
                lineTo(11.5f, 12.6f)
                lineTo(12.2f, 9.5f)
                close()
            }
        }
    }

    /** 6. Countdown / Occasions: Precision hourglass with flowing sand */
    val CountdownHourglass: ImageVector by lazy {
        roundedStrokeVector("CountdownHourglass") { s ->
            strokePath(s) {
                moveTo(6f, 3.2f)
                horizontalLineTo(18f)
                moveTo(6f, 20.8f)
                horizontalLineTo(18f)
            }
            strokePath(s) {
                moveTo(7.5f, 3.2f)
                verticalLineTo(6.5f)
                curveTo(7.5f, 9.2f, 10.6f, 11.1f, 12f, 12f)
                curveTo(13.4f, 11.1f, 16.5f, 9.2f, 16.5f, 6.5f)
                verticalLineTo(3.2f)
            }
            strokePath(s) {
                moveTo(7.5f, 20.8f)
                verticalLineTo(17.5f)
                curveTo(7.5f, 14.8f, 10.6f, 12.9f, 12f, 12f)
                curveTo(13.4f, 12.9f, 16.5f, 14.8f, 16.5f, 17.5f)
                verticalLineTo(20.8f)
            }
            strokePath(s, 1.8f) {
                moveTo(10f, 18.2f)
                horizontalLineTo(14f)
            }
        }
    }

    /** 7. Wishlist: Wrapped gift box with bow ribbon */
    val WishlistGift: ImageVector by lazy {
        roundedStrokeVector("WishlistGift") { s ->
            strokePath(s) { roundedRect(3.5f, 8.5f, 17f, 4f, 1.4f) }
            strokePath(s) {
                moveTo(5f, 12.5f)
                verticalLineTo(18.5f)
                quadTo(5f, 20.5f, 7f, 20.5f)
                horizontalLineTo(17f)
                quadTo(19f, 20.5f, 19f, 18.5f)
                verticalLineTo(12.5f)
            }
            strokePath(s) {
                moveTo(12f, 8.5f)
                verticalLineTo(20.5f)
            }
            strokePath(s) {
                moveTo(12f, 8.5f)
                horizontalLineTo(8.5f)
                arcTo(2.1f, 2.1f, 0f, true, true, 8.5f, 4.3f)
                curveTo(10.8f, 4.3f, 12f, 8.5f, 12f, 8.5f)
                horizontalLineTo(15.5f)
                arcTo(2.1f, 2.1f, 0f, true, false, 15.5f, 4.3f)
                curveTo(13.2f, 4.3f, 12f, 8.5f, 12f, 8.5f)
            }
        }
    }

    /** 8. Focus Timer: Crosshair target dial */
    val FocusTarget: ImageVector by lazy {
        roundedStrokeVector("FocusTarget") { s ->
            strokePath(s) { circle(12f, 12f, 8.2f) }
            strokePath(s) { circle(12f, 12f, 4.2f) }
            strokePath(s) {
                moveTo(12f, 2.5f); lineTo(12f, 5.2f)
                moveTo(12f, 18.8f); lineTo(12f, 21.5f)
                moveTo(2.5f, 12f); lineTo(5.2f, 12f)
                moveTo(18.8f, 12f); lineTo(21.5f, 12f)
            }
            fillPath(s) { circle(12f, 12f, 1.4f) }
        }
    }

    /** 9. Grocery List: Woven shopping basket with twin handles */
    val GroceryBasket: ImageVector by lazy {
        roundedStrokeVector("GroceryBasket") { s ->
            strokePath(s) {
                moveTo(3.5f, 10f)
                horizontalLineTo(20.5f)
                lineTo(18.8f, 18.2f)
                quadTo(18.4f, 20f, 16.6f, 20f)
                horizontalLineTo(7.4f)
                quadTo(5.6f, 20f, 5.2f, 18.2f)
                close()
            }
            strokePath(s) {
                moveTo(7.5f, 10f)
                lineTo(10.2f, 4.5f)
                moveTo(16.5f, 10f)
                lineTo(13.8f, 4.5f)
            }
            strokePath(s, 1.8f) {
                moveTo(9.2f, 13.5f); verticalLineTo(16.8f)
                moveTo(12f, 13.5f); verticalLineTo(16.8f)
                moveTo(14.8f, 13.5f); verticalLineTo(16.8f)
            }
        }
    }

    /** 10. Finance: Banknote with coin emblem & cashflow corner ticks */
    val FinanceBanknote: ImageVector by lazy {
        roundedStrokeVector("FinanceBanknote") { s ->
            strokePath(s) { roundedRect(2.8f, 5.5f, 18.4f, 13f, 2.5f) }
            strokePath(s) { circle(12f, 12f, 2.8f) }
            strokePath(s) {
                moveTo(6.2f, 9f); verticalLineTo(15f)
                moveTo(17.8f, 9f); verticalLineTo(15f)
            }
        }
    }

    /** 11. Net Worth: Secure vault box with rotary combination dial */
    val NetWorthVault: ImageVector by lazy {
        roundedStrokeVector("NetWorthVault") { s ->
            strokePath(s) { roundedRect(3.2f, 3.8f, 17.6f, 15.4f, 2.6f) }
            strokePath(s) { circle(12.5f, 11.5f, 3.6f) }
            strokePath(s, 1.8f) {
                moveTo(12.5f, 11.5f); lineTo(15f, 9.2f)
                moveTo(6.5f, 8.5f); verticalLineTo(10.5f)
                moveTo(6.5f, 13f); verticalLineTo(15f)
                moveTo(6.5f, 19.2f); verticalLineTo(21f)
                moveTo(17.5f, 19.2f); verticalLineTo(21f)
            }
        }
    }

    /** 12. Stock Market: Three candlestick trading bars with bullish wick */
    val StockCandlesticks: ImageVector by lazy {
        roundedStrokeVector("StockCandlesticks") { s ->
            // Left candle
            strokePath(s, 1.8f) {
                moveTo(6f, 7f); verticalLineTo(10f)
                moveTo(6f, 17f); verticalLineTo(20f)
            }
            strokePath(s, 1.9f) { roundedRect(4.3f, 10f, 3.4f, 7f, 1f) }
            // Middle candle
            strokePath(s, 1.8f) {
                moveTo(12f, 4f); verticalLineTo(7f)
                moveTo(12f, 14f); verticalLineTo(18f)
            }
            strokePath(s, 1.9f) { roundedRect(10.3f, 7f, 3.4f, 7f, 1f) }
            // Right bullish candle
            strokePath(s, 1.8f) {
                moveTo(18f, 3f); verticalLineTo(5.5f)
                moveTo(18f, 12.5f); verticalLineTo(16f)
            }
            strokePath(s, 1.9f) { roundedRect(16.3f, 5.5f, 3.4f, 7f, 1f) }
        }
    }

    /** 13. Health Overview: Heart silhouette with ECG pulse line */
    val HealthPulseHeart: ImageVector by lazy {
        roundedStrokeVector("HealthPulseHeart") { s ->
            strokePath(s) {
                moveTo(12f, 20.2f)
                curveTo(12f, 20.2f, 3.5f, 15.2f, 3.5f, 9.2f)
                arcTo(4.5f, 4.5f, 0f, false, true, 12f, 6.6f)
                arcTo(4.5f, 4.5f, 0f, false, true, 20.5f, 9.2f)
                curveTo(20.5f, 15.2f, 12f, 20.2f, 12f, 20.2f)
                close()
            }
            strokePath(s, 1.8f) {
                moveTo(6.8f, 11.6f)
                horizontalLineTo(9.2f)
                lineTo(10.6f, 9.2f)
                lineTo(13.1f, 14.1f)
                lineTo(14.5f, 11.6f)
                horizontalLineTo(17.2f)
            }
        }
    }

    /** 14. Medicine: Diagonal split capsule pill */
    val MedicineCapsule: ImageVector by lazy {
        roundedStrokeVector("MedicineCapsule") { s ->
            strokePath(s) {
                moveTo(10.5f, 20.2f)
                lineTo(20.2f, 10.5f)
                arcTo(4.8f, 4.8f, 0f, false, false, 13.4f, 3.7f)
                lineTo(3.7f, 13.4f)
                arcTo(4.8f, 4.8f, 0f, false, false, 10.5f, 20.2f)
                close()
            }
            strokePath(s) {
                moveTo(8.6f, 8.6f)
                lineTo(15.4f, 15.4f)
            }
        }
    }

    /** 15. Hydration: Crisp water droplet with inner light glint */
    val HydrationDroplet: ImageVector by lazy {
        roundedStrokeVector("HydrationDroplet") { s ->
            strokePath(s) {
                moveTo(12f, 3f)
                curveTo(12f, 3f, 5.5f, 10.2f, 5.5f, 14.4f)
                arcTo(6.5f, 6.5f, 0f, false, false, 18.5f, 14.4f)
                curveTo(18.5f, 10.2f, 12f, 3f, 12f, 3f)
                close()
            }
            strokePath(s, 1.8f) {
                moveTo(9.4f, 15.2f)
                arcTo(3f, 3f, 0f, false, false, 12f, 17.5f)
            }
        }
    }

    /** 16. Tasbih / Zikar: Circular prayer beads loop with Imam bead & tassel */
    val TasbihBeads: ImageVector by lazy {
        roundedStrokeVector("TasbihBeads") { s ->
            // 8 balanced prayer beads around a ring
            val beadCenters = listOf(
                12f to 4.2f,
                16.6f to 5.9f,
                18.8f to 10.1f,
                17.5f to 14.8f,
                6.5f to 14.8f,
                5.2f to 10.1f,
                7.4f to 5.9f
            )
            beadCenters.forEach { (cx, cy) ->
                strokePath(s, 1.8f) { circle(cx, cy, 1.45f) }
            }
            // Bottom Imam bead + tassel tail
            strokePath(s, 1.9f) { roundedRect(10.5f, 15.6f, 3f, 3.2f, 1.3f) }
            strokePath(s, 1.8f) {
                moveTo(12f, 18.8f); lineTo(12f, 21.4f)
                moveTo(10.2f, 20.8f); lineTo(12f, 19.2f); lineTo(13.8f, 20.8f)
            }
        }
    }

    /** 17. Seerah: Illuminated open book with crescent emblem above */
    val SeerahManuscript: ImageVector by lazy {
        roundedStrokeVector("SeerahManuscript") { s ->
            strokePath(s) {
                moveTo(12f, 9.2f)
                curveTo(10.2f, 7.8f, 6.8f, 7.5f, 3.5f, 8.2f)
                verticalLineTo(19.2f)
                curveTo(6.8f, 18.5f, 10.2f, 18.8f, 12f, 20.2f)
                curveTo(13.8f, 18.8f, 17.2f, 18.5f, 20.5f, 19.2f)
                verticalLineTo(8.2f)
                curveTo(17.2f, 7.5f, 13.8f, 7.8f, 12f, 9.2f)
                close()
                moveTo(12f, 9.2f)
                verticalLineTo(20.2f)
            }
            // Crescent moon perched above the book
            strokePath(s, 1.8f) {
                moveTo(13.7f, 3.1f)
                arcTo(2.7f, 2.7f, 0f, true, false, 14.5f, 6.3f)
                arcTo(2.1f, 2.1f, 0f, true, true, 13.7f, 3.1f)
            }
        }
    }

    /** 18. Calendar: Clean rounded day-grid calendar */
    val CalendarGrid: ImageVector by lazy {
        roundedStrokeVector("CalendarGrid") { s ->
            strokePath(s) { roundedRect(3.5f, 5f, 17f, 15.5f, 2.6f) }
            strokePath(s) {
                moveTo(8f, 3f); verticalLineTo(6.5f)
                moveTo(16f, 3f); verticalLineTo(6.5f)
                moveTo(3.5f, 9.8f); horizontalLineTo(20.5f)
            }
            fillPath(s) {
                circle(8.2f, 13.4f, 1.1f)
                circle(12f, 13.4f, 1.1f)
                circle(15.8f, 13.4f, 1.1f)
                circle(8.2f, 17f, 1.1f)
                circle(12f, 17f, 1.1f)
            }
        }
    }

    /** 19. Alarms & Timers: Twin-bell alarm clock */
    val AlarmTwinBell: ImageVector by lazy {
        roundedStrokeVector("AlarmTwinBell") { s ->
            strokePath(s) { circle(12f, 13f, 7.2f) }
            strokePath(s) {
                moveTo(12f, 9.2f); verticalLineTo(13f); lineTo(14.8f, 14.5f)
                moveTo(5.2f, 4.2f); lineTo(3.2f, 6.2f)
                moveTo(18.8f, 4.2f); lineTo(20.8f, 6.2f)
                moveTo(6.5f, 19.2f); lineTo(5.2f, 20.8f)
                moveTo(17.5f, 19.2f); lineTo(18.8f, 20.8f)
            }
        }
    }

    /** 20. Social & Achievements: Trophy cup with handles */
    val SocialTrophy: ImageVector by lazy {
        roundedStrokeVector("SocialTrophy") { s ->
            strokePath(s) {
                moveTo(7.5f, 4.5f)
                horizontalLineTo(16.5f)
                verticalLineTo(10.5f)
                arcTo(4.5f, 4.5f, 0f, false, true, 7.5f, 10.5f)
                close()
            }
            strokePath(s) {
                moveTo(7.5f, 6.2f); horizontalLineTo(5f)
                arcTo(2.2f, 2.2f, 0f, false, false, 5f, 10.6f)
                horizontalLineTo(7.5f)
                moveTo(16.5f, 6.2f); horizontalLineTo(19f)
                arcTo(2.2f, 2.2f, 0f, false, true, 19f, 10.6f)
                horizontalLineTo(16.5f)
                moveTo(12f, 15f); verticalLineTo(19.5f)
                moveTo(8.5f, 19.5f); horizontalLineTo(15.5f)
            }
        }
    }

    /** 21. Analytics Center: Rising trend arc over 3 metric bars */
    val AnalyticsPulseBars: ImageVector by lazy {
        roundedStrokeVector("AnalyticsPulseBars") { s ->
            strokePath(s) {
                moveTo(3.5f, 19.8f); horizontalLineTo(20.5f)
                moveTo(6.5f, 19.8f); verticalLineTo(13.5f)
                moveTo(12f, 19.8f); verticalLineTo(9.8f)
                moveTo(17.5f, 19.8f); verticalLineTo(11.8f)
            }
            strokePath(s) {
                moveTo(5.5f, 9.5f)
                lineTo(10.8f, 5.5f)
                lineTo(14.5f, 8.2f)
                lineTo(19.2f, 4.2f)
            }
            strokePath(s) {
                moveTo(16.2f, 4.2f); horizontalLineTo(19.2f); verticalLineTo(7.2f)
            }
        }
    }

    /** 22. Folders & Tags: Layered rounded folder with label tab */
    val FoldersStack: ImageVector by lazy {
        roundedStrokeVector("FoldersStack") { s ->
            strokePath(s) {
                moveTo(3.5f, 7f)
                quadTo(3.5f, 5f, 5.5f, 5f)
                horizontalLineTo(9.5f)
                lineTo(11.5f, 7.4f)
                horizontalLineTo(18.5f)
                quadTo(20.5f, 7.4f, 20.5f, 9.4f)
                verticalLineTo(17.5f)
                quadTo(20.5f, 19.5f, 18.5f, 19.5f)
                horizontalLineTo(5.5f)
                quadTo(3.5f, 19.5f, 3.5f, 17.5f)
                close()
            }
            strokePath(s, 1.8f) {
                moveTo(8.5f, 13.5f); horizontalLineTo(15.5f)
            }
        }
    }

    /** 23. Missed & Undone Items: Alert clock badge */
    val MissedClockAlert: ImageVector by lazy {
        roundedStrokeVector("MissedClockAlert") { s ->
            strokePath(s) {
                moveTo(12f, 3.8f)
                arcTo(8.2f, 8.2f, 0f, true, false, 20.2f, 12f)
            }
            strokePath(s) {
                moveTo(12f, 8f); verticalLineTo(12.2f); lineTo(14.8f, 13.8f)
            }
            strokePath(s, 2.1f) {
                moveTo(18.5f, 3.8f); verticalLineTo(7.4f)
            }
            fillPath(s) { circle(18.5f, 9.7f, 1.15f) }
        }
    }

    /** 24. Completed Archive: Sealed box with checkmark */
    val ArchiveSealed: ImageVector by lazy {
        roundedStrokeVector("ArchiveSealed") { s ->
            strokePath(s) { roundedRect(3f, 4f, 18f, 4.2f, 1.4f) }
            strokePath(s) {
                moveTo(4.8f, 8.2f)
                verticalLineTo(18f)
                quadTo(4.8f, 20f, 6.8f, 20f)
                horizontalLineTo(17.2f)
                quadTo(19.2f, 20f, 19.2f, 18f)
                verticalLineTo(8.2f)
            }
            strokePath(s, 1.9f) {
                moveTo(9.2f, 14f); lineTo(11.1f, 15.9f); lineTo(15f, 12f)
            }
        }
    }

    /** 25. Settings: Precision 3-slider equalizer controls */
    val SettingsSliders: ImageVector by lazy {
        roundedStrokeVector("SettingsSliders") { s ->
            strokePath(s) {
                moveTo(4f, 6.5f); horizontalLineTo(9.5f)
                moveTo(14.5f, 6.5f); horizontalLineTo(20f)
                moveTo(4f, 12f); horizontalLineTo(14.5f)
                moveTo(19.5f, 12f); horizontalLineTo(20f)
                moveTo(4f, 17.5f); horizontalLineTo(7f)
                moveTo(12f, 17.5f); horizontalLineTo(20f)
            }
            strokePath(s) { circle(12f, 6.5f, 2.2f) }
            strokePath(s) { circle(17f, 12f, 2.2f) }
            strokePath(s) { circle(9.5f, 17.5f, 2.2f) }
        }
    }

    /** 26. Cycle Tracking: Circular rhythm petal ring */
    val CycleBlossom: ImageVector by lazy {
        roundedStrokeVector("CycleBlossom") { s ->
            strokePath(s) { circle(12f, 12f, 7.6f) }
            strokePath(s, 1.8f) {
                circle(12f, 12f, 2.5f)
                moveTo(12f, 4.4f); verticalLineTo(7.4f)
                moveTo(12f, 16.6f); verticalLineTo(19.6f)
                moveTo(4.4f, 12f); horizontalLineTo(7.4f)
                moveTo(16.6f, 12f); horizontalLineTo(19.6f)
            }
        }
    }
}
