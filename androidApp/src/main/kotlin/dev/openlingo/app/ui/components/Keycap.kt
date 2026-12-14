package dev.openlingo.app.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Keycap is the app's pressable surface: a face with a hard darker edge below it, like a keyboard key.
 * Pressing slides the face down over the edge. It is used for buttons, answer choices and icon buttons.
 *
 * Pass [selected] to make it a selectable item, such as a radio choice. Leave [onClick] null for a
 * plain card that has the same look but does nothing.
 */
@Composable
fun Keycap(
    face: Color,
    border: Color,
    lip: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    lipHeight: Dp = 4.dp,
    minHeight: Dp = 0.dp,
    enabled: Boolean = true,
    selected: Boolean? = null,
    role: Role = Role.Button,
    onClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled && onClick != null) lipHeight else 0.dp,
        animationSpec = tween(durationMillis = 60),
        label = "keycap press",
    )

    val action = when {
        onClick == null -> Modifier
        selected != null -> Modifier.selectable(
            selected = selected,
            enabled = enabled,
            role = role,
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        )
        else -> Modifier.clickable(
            enabled = enabled,
            role = role,
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        )
    }

    // The edge is drawn under the whole box. The face has the edge's height as bottom padding, so it sits above it.
    Box(
        modifier = modifier.drawBehind {
            val lipPx = lipHeight.toPx()
            translate(top = lipPx) {
                fillOutline(
                    shape.createOutline(Size(size.width, size.height - lipPx), layoutDirection, this@drawBehind),
                    lip,
                )
            }
        },
        propagateMinConstraints = true,
    ) {
        Box(
            modifier = Modifier
                .padding(bottom = lipHeight)
                .offset(y = pressOffset)
                .background(face, shape)
                .border(BorderStroke(2.dp, border), shape)
                .then(action)
                .defaultMinSize(minHeight = minHeight)
                .padding(contentPadding),
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

// the edge is only ever a rounded rectangle or a circle, but a custom shape would still draw
private fun DrawScope.fillOutline(outline: Outline, color: Color) {
    when (outline) {
        is Outline.Rectangle -> drawRect(color, topLeft = outline.rect.topLeft, size = outline.rect.size)
        is Outline.Rounded -> {
            val r = outline.roundRect
            drawRoundRect(
                color = color,
                topLeft = androidx.compose.ui.geometry.Offset(r.left, r.top),
                size = Size(r.width, r.height),
                cornerRadius = r.topLeftCornerRadius,
            )
        }
        is Outline.Generic -> drawPath(outline.path, color)
    }
}
