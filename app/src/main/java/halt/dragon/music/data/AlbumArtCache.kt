package halt.dragon.music.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Disk-based cache for album art thumbnails.
 * Stores downscaled bitmaps as JPEG files keyed by song URI hash.
 */
class AlbumArtCache(context: Context) {

    private val cacheDir = File(context.cacheDir, "album_art").also { it.mkdirs() }

    fun get(key: String): Bitmap? {
        val file = File(cacheDir, hash(key))
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun put(key: String, bitmap: Bitmap) {
        try {
            val file = File(cacheDir, hash(key))
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
            }
        } catch (_: Exception) {}
    }

    fun has(key: String): Boolean {
        return File(cacheDir, hash(key)).exists()
    }

    fun clear() {
        cacheDir.listFiles()?.forEach { it.delete() }
    }

    private fun hash(input: String): String {
        val md = MessageDigest.getInstance("MD5")
        val digest = md.digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
