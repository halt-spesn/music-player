package halt.dragon.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.random.Random

@Composable
fun WaveformVisualizer(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White.copy(alpha = 0.85f),
    inactiveColor: Color = Color.White.copy(alpha = 0.25f),
    barCount: Int = 70,
    seed: Long = 0L
) {
    // Local drag state for smooth visual feedback during finger drag
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }

    // Show drag position while dragging, otherwise show actual playback progress
    val displayProgress = if (isDragging) dragProgress else progress

    // Generate realistic-looking waveform bars using seeded random
    val bars = remember(seed, barCount) {
        val random = Random(seed)
        val rawBars = List(barCount) { random.nextFloat() }

        // Smooth the bars for a more natural waveform look
        rawBars.mapIndexed { index, value ->
            val windowSize = 3
            val start = (index - windowSize).coerceAtLeast(0)
            val end = (index + windowSize).coerceAtMost(rawBars.size - 1)
            val avg = rawBars.subList(start, end + 1).average().toFloat()
            // Mix raw and smoothed for natural variation
            val smoothed = avg * 0.6f + value * 0.4f
            (smoothed * 0.75f + 0.15f).coerceIn(0.08f, 1f)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val seekProgress = (offset.x / size.width).coerceIn(0f, 1f)
                    onSeek(seekProgress)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragProgress = (offset.x / size.width).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        // Commit the seek only when finger lifts
                        onSeek(dragProgress)
                        isDragging = false
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragProgress = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                )
            }
    ) {
        val totalWidth = size.width
        val barWidth = totalWidth / barCount
        val gap = barWidth * 0.25f
        val effectiveBarWidth = barWidth - gap
        val maxBarHeight = size.height * 0.9f

        bars.forEachIndexed { index, height ->
            val barProgress = (index + 0.5f) / barCount
            val color = if (barProgress <= displayProgress) activeColor else inactiveColor
            val barHeight = height * maxBarHeight
            val top = (size.height - barHeight) / 2f
            val left = index * barWidth + gap / 2f

            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(effectiveBarWidth, barHeight),
                cornerRadius = CornerRadius(effectiveBarWidth / 2f, effectiveBarWidth / 2f)
            )
        }
    }
}
