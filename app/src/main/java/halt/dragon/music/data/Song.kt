package halt.dragon.music.data

import android.net.Uri

data class Song(
    val id: Long = 0,
    val uri: Uri = Uri.EMPTY,
    val title: String = "Unknown",
    val artist: String = "Unknown Artist",
    val album: String = "Unknown Album",
    val duration: Long = 0L
)
