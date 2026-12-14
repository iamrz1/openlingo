package dev.openlingo.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.openlingo.app.ui.theme.OL

enum class ButtonKind { Primary, Secondary, Success, Danger, Gold }

/** ChunkyButton is the main button of the app. Its label is shown in capitals. */
@Composable
fun ChunkyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
    height: Dp = 54.dp,
    leading: (@Composable () -> Unit)? = null,
) {
    val c = OL.colors
    val (face, border, lip, label) = when {
        !enabled -> Look(c.line, c.line, c.line, c.muted)
        kind == ButtonKind.Primary -> Look(c.blue, c.blue, c.blueLip, Color.White)
        kind == ButtonKind.Secondary -> Look(c.card, c.line, c.line, c.blueDeep)
        kind == ButtonKind.Success -> Look(c.green, c.green, c.greenLip, Color.White)
        kind == ButtonKind.Gold -> Look(c.gold, c.gold, c.goldLip, Color(0xFF14202E))
        else -> Look(c.coral, c.coral, c.coralLip, Color.White)
    }
    Keycap(
        face = face,
        border = border,
        lip = lip,
        modifier = modifier,
        minHeight = height - 4.dp,
        enabled = enabled,
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            leading?.invoke()
            Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, color = label)
        }
    }
}

private data class Look(val face: Color, val border: Color, val lip: Color, val label: Color)

/** IconKeycap is a small square button with an icon or a short label, such as Listen or 0.7x. */
@Composable
fun IconKeycap(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    size: Dp = 44.dp,
    content: @Composable () -> Unit,
) {
    val c = OL.colors
    Keycap(
        face = if (primary) c.blue else c.card,
        border = if (primary) c.blue else c.line,
        lip = if (primary) c.blueLip else c.line,
        modifier = modifier.size(size),
        shape = RoundedCornerShape(12.dp),
        lipHeight = 3.dp,
        minHeight = size - 3.dp,
        enabled = enabled,
        onClick = onClick,
        contentPadding = PaddingValues(0.dp),
    ) {
        content()
    }
}

@Composable
fun AppIcon(painter: Painter, contentDescription: String?, tint: Color, modifier: Modifier = Modifier) {
    Icon(painter = painter, contentDescription = contentDescription, tint = tint, modifier = modifier.size(22.dp))
}

/** SectionLabel is a small capitalized label above a block, such as GRAMMAR. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = OL.colors.blue) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = color, modifier = modifier)
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, container: Color = OL.colors.blueSoft, content: Color = OL.colors.blueDeep) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = content,
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** CardSurface is a flat card with a border, for content that is read and not pressed. */
@Composable
fun CardSurface(
    modifier: Modifier = Modifier,
    container: Color = OL.colors.card,
    border: Color = OL.colors.line,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(container)
            .border(2.dp, border, RoundedCornerShape(18.dp)),
    ) { content() }
}

@Composable
fun AppProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val c = OL.colors
    val shown by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), label = "progress")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(CircleShape)
            .background(c.line),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(shown)
                .clip(CircleShape)
                .background(c.blue),
        )
    }
}

/** CzechFlag draws the flag, so no image file is needed. */
@Composable
fun CzechFlag(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 22.dp, height = 16.dp).clip(RoundedCornerShape(3.dp))) {
        drawRect(Color.White)
        drawRect(Color(0xFFD7141A), topLeft = Offset(0f, size.height / 2), size = androidx.compose.ui.geometry.Size(size.width, size.height / 2))
        val triangle = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width / 2, size.height / 2)
            lineTo(0f, size.height)
            close()
        }
        drawPath(triangle, Color(0xFF11457E))
    }
}

/** AppTextField is the app's text box: a white box with a line border that turns blue when focused. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    onDone: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = imeAction),
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    val c = OL.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        singleLine = singleLine,
        shape = RoundedCornerShape(14.dp),
        textStyle = textStyle,
        keyboardOptions = keyboardOptions,
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        visualTransformation = visualTransformation,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.blue,
            unfocusedBorderColor = c.line,
            disabledBorderColor = c.line,
            focusedContainerColor = c.card,
            unfocusedContainerColor = c.card,
            disabledContainerColor = c.card,
            focusedLabelColor = c.blue,
            unfocusedLabelColor = c.muted,
            cursorColor = c.blue,
            focusedTextColor = c.ink,
            unfocusedTextColor = c.ink,
            disabledTextColor = c.muted,
        ),
        modifier = modifier,
    )
}
