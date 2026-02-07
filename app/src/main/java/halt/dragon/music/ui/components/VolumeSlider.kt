package halt.dragon.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeMute
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp

@Composable
fun VolumeSlider(
    volume: Float,
    maxSteps: Int,
    isMuted: Boolean,
    onVolumeChange: (Float) -> Unit,
    onMuteToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    var trackWidth by remember { mutableFloatStateOf(1f) }

    fun snapToStep(raw: Float): Float {
        if (maxSteps <= 1) return raw.coerceIn(0f, 1f)
        val step = (raw * maxSteps).toInt().coerceIn(0, maxSteps)
        return step.toFloat() / maxSteps
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isMuted || volume == 0f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeDown,
            contentDescription = if (isMuted) "Unmute" else "Mute",
            modifier = Modifier
                .size(22.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onMuteToggle() },
            tint = Color.White.copy(alpha = 0.6f)
        )

        // Custom thick volume bar
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .onSizeChanged { trackWidth = it.width.toFloat() }
                .pointerInput(maxSteps) {
                    detectTapGestures { offset ->
                        val raw = (offset.x / trackWidth).coerceIn(0f, 1f)
                        onVolumeChange(snapToStep(raw))
                    }
                }
                .pointerInput(maxSteps) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val raw = (change.position.x / trackWidth).coerceIn(0f, 1f)
                        onVolumeChange(snapToStep(raw))
                    }
                }
        ) {
            // Active fill
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = volume.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.65f))
            )
        }

        Icon(
            imageVector = Icons.Rounded.VolumeUp,
            contentDescription = "Volume Up",
            modifier = Modifier.size(22.dp),
            tint = Color.White.copy(alpha = 0.6f)
        )
    }
}
