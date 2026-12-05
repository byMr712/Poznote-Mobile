package com.poznote.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.poznote.mobile.ui.theme.LocalPoznotePalette

/**
 * A dropdown panel in the app's card style: rounded corners, a thin border and
 * the rows inset from the edges, so a selected row reads as a raised pill like
 * the theme and language pickers.
 */
@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    centerOnAnchor: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val palette = LocalPoznotePalette.current
    val density = LocalDensity.current
    val margin = with(density) { 8.dp.roundToPx() }
    val gap = with(density) { 4.dp.roundToPx() }
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val maxHeight = with(density) {
        if (windowHeight > 0) {
            (windowHeight - 2 * margin).toDp().coerceAtLeast(120.dp)
        } else {
            480.dp
        }
    }
    val provider = remember(centerOnAnchor, margin, gap) {
        AppDropdownPositionProvider(centerOnAnchor, margin, gap)
    }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.surface,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, palette.borderLight),
        ) {
            Column(
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(4.dp),
                content = content,
            )
        }
    }
}

private class AppDropdownPositionProvider(
    private val centerOnAnchor: Boolean,
    private val margin: Int,
    private val gap: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val preferredX = if (centerOnAnchor) {
            anchorBounds.center.x - popupContentSize.width / 2
        } else {
            anchorBounds.left
        }
        val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        val x = preferredX.coerceIn(margin, maxX)

        val below = anchorBounds.bottom + gap
        val above = anchorBounds.top - popupContentSize.height - gap
        val fitsBelow = below + popupContentSize.height + margin <= windowSize.height
        val maxY = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
        val y = (if (fitsBelow) below else above).coerceIn(margin, maxY)

        return IntOffset(x, y)
    }
}
