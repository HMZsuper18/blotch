package com.hamzah.blotch.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hamzah.blotch.core.DrawTool
import com.hamzah.blotch.core.PointDto
import com.hamzah.blotch.core.StrokeDto

@Composable
fun DrawingBoard(
    strokes: List<StrokeDto>,
    canDraw: Boolean,
    tool: DrawTool,
    color: Color,
    width: Float,
    modifier: Modifier = Modifier,
    onBegin: (DrawTool, Long, Float, PointDto) -> String,
    onAppend: (String, List<PointDto>) -> Unit,
    onComplete: (String, StrokeDto) -> Unit
) {
    var activeStroke by remember { mutableStateOf<StrokeDto?>(null) }

    LaunchedEffect(canDraw) {
        if (!canDraw) activeStroke = null
    }

    Canvas(
        modifier
            .testTag("drawing_board")
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White)
            .pointerInput(canDraw, tool, color, width) {
                if (!canDraw) return@pointerInput
                val canvasSize = size
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!canDraw) return@awaitEachGesture
                    down.consume()
                    val start = normalize(down.position, canvasSize.width, canvasSize.height)
                    val colorLong = color.toArgb().toLong() and 0xFFFF_FFFFL
                    val strokeId = onBegin(tool, colorLong, width, start)
                    val points = mutableListOf(start)
                    activeStroke = StrokeDto(
                        id = strokeId,
                        tool = tool,
                        color = colorLong,
                        width = width,
                        points = points.toList(),
                        complete = false
                    )
                    val pending = mutableListOf<PointDto>()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed || !change.positionChanged()) {
                            if (!change.pressed) change.consume()
                            if (!change.pressed) break
                            continue
                        }
                        change.consume()
                        val point = normalize(
                            change.position,
                            canvasSize.width,
                            canvasSize.height
                        )
                        val previous = points.lastOrNull()
                        if (previous != null && distance(previous, point) < 0.0018f) continue
                        points += point
                        activeStroke = activeStroke?.copy(points = points.toList())
                        pending += point
                        if (pending.size >= 4) {
                            onAppend(strokeId, pending.toList())
                            pending.clear()
                        }
                    }

                    if (pending.isNotEmpty()) {
                        onAppend(strokeId, pending.toList())
                    }
                    val completed = activeStroke
                    if (completed != null) {
                        onComplete(strokeId, completed.copy(complete = true))
                    }
                    activeStroke = null
                }
            }
    ) {
        val step = 30.dp.toPx()
        var y = step
        while (y < size.height) {
            var x = step
            while (x < size.width) {
                drawCircle(
                    color = Color(0xFFFFF8E8),
                    radius = 1.1.dp.toPx(),
                    center = Offset(x, y)
                )
                x += step
            }
            y += step
        }
        strokes.forEach { drawStroke(it) }
        activeStroke?.let { drawStroke(it) }
    }
}

private fun DrawScope.drawStroke(stroke: StrokeDto) {
    if (stroke.points.isEmpty()) return
    val color = if (stroke.tool == DrawTool.ERASER) {
        Color.White
    } else {
        Color(stroke.color.toInt())
    }
    val strokeWidth = (stroke.width * size.width).coerceAtLeast(1.2f)
    if (stroke.points.size == 1) {
        val point = stroke.points.first()
        drawCircle(
            color = color,
            radius = strokeWidth / 2f,
            center = Offset(point.x * size.width, point.y * size.height)
        )
        return
    }
    val path = Path()
    val first = stroke.points.first()
    path.moveTo(first.x * size.width, first.y * size.height)
    for (index in 1 until stroke.points.size) {
        val previous = stroke.points[index - 1]
        val current = stroke.points[index]
        val midX = ((previous.x + current.x) / 2f) * size.width
        val midY = ((previous.y + current.y) / 2f) * size.height
        path.quadraticBezierTo(
            previous.x * size.width,
            previous.y * size.height,
            midX,
            midY
        )
    }
    val last = stroke.points.last()
    path.lineTo(last.x * size.width, last.y * size.height)
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

private fun normalize(position: Offset, width: Int, height: Int): PointDto =
    PointDto(
        x = (position.x / width.coerceAtLeast(1)).coerceIn(0f, 1f),
        y = (position.y / height.coerceAtLeast(1)).coerceIn(0f, 1f)
    )

private fun distance(a: PointDto, b: PointDto): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    return kotlin.math.sqrt(dx * dx + dy * dy)
}
