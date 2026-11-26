package com.hamzah.blotch

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamzah.blotch.core.DrawTool
import com.hamzah.blotch.core.PointDto
import com.hamzah.blotch.core.StrokeDto
import com.hamzah.blotch.ui.game.DrawingBoard
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class DrawingBoardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun drawingSendsStartAppendAndEnd() {
        var started = false
        var completed: StrokeDto? = null
        val appended = mutableListOf<PointDto>()
        compose.setContent {
            DrawingBoard(
                strokes = emptyList(),
                canDraw = true,
                tool = DrawTool.PEN,
                color = Color.Red,
                width = 0.01f,
                modifier = Modifier.size(360.dp),
                onBegin = { _, _, _, _ ->
                    started = true
                    "stroke-1"
                },
                onAppend = { _, points -> appended += points },
                onComplete = { _, stroke -> completed = stroke }
            )
        }
        compose.onNodeWithTag("drawing_board").performTouchInput {
            swipe(
                start = Offset(10f, 10f),
                end = Offset(300f, 280f),
                durationMillis = 180
            )
        }
        compose.waitForIdle()
        assertTrue(started)
        assertTrue(appended.isNotEmpty())
        assertNotNull(completed)
        assertTrue(completed!!.points.size > 1)
        assertTrue(completed!!.complete)
        assertTrue(completed!!.points.all { it.x in 0f..1f && it.y in 0f..1f })
    }
}
