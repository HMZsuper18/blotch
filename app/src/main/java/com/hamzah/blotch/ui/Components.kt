package com.hamzah.blotch.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BlotBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().background(Paper)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = Coral.copy(alpha = 0.11f),
                radius = size.minDimension * 0.48f,
                center = Offset(size.width * 0.98f, size.height * 0.05f)
            )
            drawCircle(
                color = Teal.copy(alpha = 0.1f),
                radius = size.minDimension * 0.34f,
                center = Offset(size.width * 0.02f, size.height * 0.72f)
            )
            drawCircle(
                color = Yellow.copy(alpha = 0.16f),
                radius = size.minDimension * 0.24f,
                center = Offset(size.width * 0.82f, size.height * 0.92f)
            )
        }
        content()
    }
}

@Composable
fun BlotchLogo(
    avatarIndex: Int,
    size: Dp = 150.dp,
    modifier: Modifier = Modifier
) {
    val index = avatarIndex.coerceIn(AvatarColors.indices)
    val color = AvatarColors[index]
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val minSide = this.size.minDimension
            drawCircle(
                color = color.copy(alpha = 0.16f),
                radius = minSide * 0.49f,
                center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            )
            drawCircle(
                color = color.copy(alpha = 0.13f),
                radius = minSide * 0.38f,
                center = Offset(this.size.width * 0.62f, this.size.height * 0.36f)
            )
            val splats = listOf(
                Offset(0.16f, 0.24f) to 0.035f,
                Offset(0.84f, 0.7f) to 0.045f,
                Offset(0.22f, 0.84f) to 0.028f,
                Offset(0.76f, 0.16f) to 0.022f
            )
            splats.forEachIndexed { i, (point, radius) ->
                drawCircle(
                    color = color.copy(alpha = 0.38f - i * 0.05f),
                    radius = minSide * radius,
                    center = Offset(this.size.width * point.x, this.size.height * point.y)
                )
            }
        }
        BlobAvatar(
            index = index,
            size = size * 0.76f
        )
    }
}

@Composable
fun BlobAvatar(
    index: Int,
    size: Dp = 48.dp,
    selected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val safeIndex = index.coerceIn(AvatarColors.indices)
    val color = AvatarColors[safeIndex]
    Canvas(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (selected) Ink else Color.Transparent)
            .padding(if (selected) 3.dp else 0.dp)
    ) {
        val blob = organicBlob(this.size.width, this.size.height, safeIndex)
        drawPath(blob, color)
        drawAvatarFace(safeIndex, this.size.width, this.size.height)
    }
}

private fun organicBlob(w: Float, h: Float, index: Int): Path {
    val points = (0 until 8).map { i ->
        val angle = (-PI / 2.0 + i * PI / 4.0 + index * 0.15).toFloat()
        val wobble = 1f + 0.072f * sin(index * 1.9f + i * 1.55f)
        Offset(
            x = w * 0.5f + cos(angle) * w * 0.4f * wobble,
            y = h * 0.5f + sin(angle) * h * 0.4f * wobble
        )
    }
    fun mid(a: Offset, b: Offset) = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
    return Path().apply {
        val first = mid(points[7], points[0])
        moveTo(first.x, first.y)
        points.forEachIndexed { i, point ->
            val end = mid(point, points[(i + 1) % points.size])
            quadraticTo(point.x, point.y, end.x, end.y)
        }
        close()
    }
}

private fun DrawScope.drawAvatarFace(index: Int, w: Float, h: Float) {
    val face = index.mod(8)
    val eyeY = h * 0.47f
    val leftX = w * 0.37f
    val rightX = w * 0.63f
    val eyeRadius = w * 0.073f
    val pupilRadius = w * 0.034f
    val line = w * 0.028f

    fun openEye(x: Float, pupilShift: Float = 0f) {
        drawCircle(Paper, eyeRadius, Offset(x, eyeY))
        drawCircle(Ink, pupilRadius, Offset(x + pupilShift, eyeY + h * 0.006f))
    }

    fun happyEye(x: Float) {
        val path = Path().apply {
            moveTo(x - eyeRadius, eyeY + eyeRadius * 0.2f)
            quadraticTo(x, eyeY - eyeRadius * 1.3f, x + eyeRadius, eyeY + eyeRadius * 0.2f)
        }
        drawPath(path, Ink, style = Stroke(width = line, cap = StrokeCap.Round))
    }

    fun sleepyEye(x: Float) {
        drawLine(
            color = Ink,
            start = Offset(x - eyeRadius, eyeY),
            end = Offset(x + eyeRadius, eyeY),
            strokeWidth = line,
            cap = StrokeCap.Round
        )
    }

    fun wink(x: Float) {
        val path = Path().apply {
            moveTo(x - eyeRadius, eyeY)
            quadraticTo(x, eyeY - eyeRadius * 0.9f, x + eyeRadius, eyeY)
        }
        drawPath(path, Ink, style = Stroke(width = line, cap = StrokeCap.Round))
    }

    fun smile(strength: Float = 1f) {
        val path = Path().apply {
            moveTo(w * 0.4f, h * 0.64f)
            quadraticTo(w * 0.5f, h * (0.64f + 0.1f * strength), w * 0.6f, h * 0.64f)
        }
        drawPath(path, Ink, style = Stroke(width = line, cap = StrokeCap.Round))
    }

    when (face) {
        0 -> {
            openEye(leftX, -w * 0.004f)
            openEye(rightX, w * 0.004f)
            smile()
        }
        1 -> {
            openEye(leftX)
            openEye(rightX)
            drawOval(
                color = Ink,
                topLeft = Offset(w * 0.45f, h * 0.64f),
                size = Size(w * 0.1f, h * 0.11f)
            )
        }
        2 -> {
            happyEye(leftX)
            happyEye(rightX)
            smile(0.8f)
            drawCircle(Rose.copy(alpha = 0.65f), w * 0.05f, Offset(w * 0.26f, h * 0.59f))
            drawCircle(Rose.copy(alpha = 0.65f), w * 0.05f, Offset(w * 0.74f, h * 0.59f))
        }
        3 -> {
            openEye(leftX)
            wink(rightX)
            smile(0.9f)
        }
        4 -> {
            openEye(leftX, -w * 0.006f)
            openEye(rightX, w * 0.006f)
            drawOval(
                color = Ink,
                topLeft = Offset(w * 0.465f, h * 0.64f),
                size = Size(w * 0.07f, h * 0.085f)
            )
        }
        5 -> {
            sleepyEye(leftX)
            sleepyEye(rightX)
            smile(0.5f)
        }
        6 -> {
            openEye(leftX)
            openEye(rightX)
            smile()
            drawOval(
                color = Rose,
                topLeft = Offset(w * 0.465f, h * 0.71f),
                size = Size(w * 0.07f, h * 0.05f)
            )
        }
        else -> {
            openEye(leftX)
            openEye(rightX)
            drawLine(
                color = Ink,
                start = Offset(w * 0.42f, h * 0.68f),
                end = Offset(w * 0.58f, h * 0.68f),
                strokeWidth = line,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun InkCard(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    padding: Dp = 20.dp,
    borderColor: Color = Ink.copy(alpha = 0.12f),
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Surface(
        modifier = modifier.shadow(4.dp, shape),
        shape = shape,
        color = color,
        border = BorderStroke(1.5.dp, borderColor)
    ) {
        Box(Modifier.padding(padding)) {
            content()
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CoralDark,
            contentColor = Color.White,
            disabledContainerColor = Coral.copy(alpha = 0.3f),
            disabledContentColor = Color.White.copy(alpha = 0.75f)
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = TealDark,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, if (enabled) accent.copy(alpha = 0.7f) else Ink.copy(alpha = 0.18f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = accent,
            disabledContainerColor = Color.White.copy(alpha = 0.55f),
            disabledContentColor = Ink.copy(alpha = 0.3f)
        )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun SegmentedChoice(
    options: List<Pair<String, Boolean>>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.5.dp, Ink.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, (label, selected) ->
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) CoralDark else Color.Transparent)
                    .clickable(enabled = enabled) { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = when {
                        !enabled -> (if (selected) Color.White else InkSoft).copy(alpha = 0.55f)
                        selected -> Color.White
                        else -> InkSoft
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun TimerRing(
    remainingMs: Long,
    totalMs: Long,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val fraction = if (totalMs <= 0L) 0f else (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f)
    val color by animateFloatAsState(fraction, label = "timer")
    Canvas(modifier.size(size)) {
        val stroke = size.toPx() * 0.11f
        drawArc(
            color = Ink.copy(alpha = 0.12f),
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = if (fraction < 0.25f) Coral else Teal,
            startAngle = -90f,
            sweepAngle = 360f * color,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun ConnectionPill(text: String, good: Boolean) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (good) Mint else Yellow.copy(alpha = 0.65f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (good) BlotchIcons.Wifi else BlotchIcons.WifiOff,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = if (good) TealDark else CoralDark
        )
        Spacer(Modifier.width(5.dp))
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Ink)
    }
}

@Composable
fun MessageBanner(
    message: String?,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(message != null) {
        if (message == null) return@AnimatedVisibility
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = if (isError) CoralDark else TealDark,
            contentColor = Paper,
            shadowElevation = 6.dp
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    message,
                    modifier = Modifier.weight(1f),
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = Paper
                )
                Icon(
                    BlotchIcons.Close,
                    contentDescription = null,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(5.dp)
                        .size(20.dp),
                    tint = Paper
                )
            }
        }
    }
}

@Composable
fun BusyOverlay(text: String) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Ink.copy(alpha = 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Paper,
            border = BorderStroke(2.dp, Ink)
        ) {
            Column(
                Modifier.padding(horizontal = 30.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = TealDark, strokeWidth = 4.dp)
                Spacer(Modifier.height(14.dp))
                Text(text, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun BackPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.White,
        border = BorderStroke(1.5.dp, Ink.copy(alpha = 0.18f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                BlotchIcons.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = Ink
            )
            Spacer(Modifier.width(6.dp))
            Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
        }
    }
}

@Composable
fun InkDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Ink.copy(alpha = 0.12f))
    )
}
