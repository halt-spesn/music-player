package halt.dragon.music.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists remembered music folders and per-folder playlist order.
 */
class FolderRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("music_folders", Context.MODE_PRIVATE)

    private val orderPrefs: SharedPreferences =
        context.getSharedPreferences("playlist_order", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_FOLDERS = "saved_folders"
        private const val KEY_AUTO_LOAD_URI = "auto_load_uri"
    }

    data class SavedFolder(
        val uri: Uri,
        val displayName: String,
        val songCount: Int = 0
    )

    fun getSavedFolders(): List<SavedFolder> {
        val json = prefs.getString(KEY_FOLDERS, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                SavedFolder(
                    uri = Uri.parse(obj.getString("uri")),
                    displayName = obj.getString("name"),
                    songCount = obj.optInt("count", 0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFolder(folder: SavedFolder) {
        val existing = getSavedFolders().toMutableList()
        val index = existing.indexOfFirst { it.uri == folder.uri }
        if (index >= 0) {
            existing[index] = folder
        } else {
            existing.add(folder)
        }
        writeFolders(existing)
    }

    fun removeFolder(uri: Uri) {
        val existing = getSavedFolders().toMutableList()
        existing.removeAll { it.uri == uri }
        writeFolders(existing)
        if (getAutoLoadUri() == uri) {
            setAutoLoadUri(null)
        }
        // Also remove saved order
        clearPlaylistOrder(uri)
    }

    fun getAutoLoadUri(): Uri? {
        val s = prefs.getString(KEY_AUTO_LOAD_URI, null) ?: return null
        return Uri.parse(s)
    }

    fun setAutoLoadUri(uri: Uri?) {
        prefs.edit().putString(KEY_AUTO_LOAD_URI, uri?.toString()).apply()
    }

    // --- Playlist order persistence ---

    /**
     * Save the ordered list of song URIs for a given folder.
     */
    fun savePlaylistOrder(folderUri: Uri, songUris: List<Uri>) {
        val key = folderUri.toString()
        val array = JSONArray()
        songUris.forEach { array.put(it.toString()) }
        orderPrefs.edit().putString(key, array.toString()).apply()
    }

    /**
     * Get the saved song URI order for a folder. Returns null if no order is saved.
     */
    fun getPlaylistOrder(folderUri: Uri): List<Uri>? {
        val key = folderUri.toString()
        val json = orderPrefs.getString(key, null) ?: return null
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { Uri.parse(array.getString(it)) }
        } catch (_: Exception) {
            null
        }
    }

    fun clearPlaylistOrder(folderUri: Uri) {
        orderPrefs.edit().remove(folderUri.toString()).apply()
    }

    private fun writeFolders(folders: List<SavedFolder>) {
        val array = JSONArray()
        for (f in folders) {
            array.put(
                JSONObject().apply {
                    put("uri", f.uri.toString())
                    put("name", f.displayName)
                    put("count", f.songCount)
                }
            )
        }
        prefs.edit().putString(KEY_FOLDERS, array.toString()).apply()
    }
}
