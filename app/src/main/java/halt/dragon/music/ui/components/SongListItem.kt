package halt.dragon.music.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import halt.dragon.music.data.Song

@Composable
fun SongListItem(
    song: Song,
    isCurrentlyPlaying: Boolean,
    albumArt: Bitmap?,
    onClick: () -> Unit,
    onRequestArt: () -> Unit,
    modifier: Modifier = Modifier,
    isEditMode: Boolean = false,
    isSelected: Boolean = false,
    dragHandleModifier: Modifier = Modifier
) {
    // Request album art loading when this item becomes visible
    LaunchedEffect(song.id) {
        onRequestArt()
    }

    // Cache the ImageBitmap conversion — this is expensive and must not run every frame
    val imageBitmap: ImageBitmap? = remember(albumArt) {
        albumArt?.asImageBitmap()
    }

    val highlightColor = Color.White.copy(alpha = 0.08f)
    val selectedColor = Color.White.copy(alpha = 0.12f)
    val bgModifier = when {
        isEditMode && isSelected -> Modifier.drawBehind { drawRect(selectedColor) }
        isCurrentlyPlaying -> Modifier.drawBehind { drawRect(highlightColor) }
        else -> Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(bgModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isEditMode) {
            // Checkbox circle
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) Color.White.copy(alpha = 0.9f)
                        else Color.White.copy(alpha = 0.12f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        modifier = Modifier.size(20.dp),
                        tint = Color(0xFF1A1A1A)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        if (!isEditMode) {
            // Album art thumbnail (hide in edit mode to save space)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                if (imageBitmap != null) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = Color.White.copy(alpha = 0.4f)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
        }

        // Song info
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isCurrentlyPlaying) FontWeight.Bold else FontWeight.Normal
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isEditMode) {
            // Drag handle with enlarged touch target
            Box(
                modifier = dragHandleModifier
                    .size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "Drag to reorder",
                    modifier = Modifier.size(24.dp),
                    tint = Color.White.copy(alpha = 0.5f)
                )
            }
        } else if (isCurrentlyPlaying) {
            // Currently playing indicator
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "Now Playing",
                modifier = Modifier
                    .size(22.dp)
                    .padding(start = 4.dp),
                tint = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}
