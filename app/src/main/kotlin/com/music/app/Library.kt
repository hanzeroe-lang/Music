package com.music.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedSong(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnail: String? = null,
)

data class Playlist(val name: String, val songIds: List<String>)

/** Tiny local library stored in SharedPreferences — no database needed for this app. */
class Library(context: Context) {
    private val prefs = context.getSharedPreferences("music_library", Context.MODE_PRIVATE)

    fun songs(): List<SavedSong> {
        val arr = JSONArray(prefs.getString("songs", "[]") ?: "[]")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SavedSong(
                o.getString("id"),
                o.getString("title"),
                o.optString("artist", ""),
                o.optString("thumbnail", "").ifBlank { null },
            )
        }
    }

    private fun saveSongs(list: List<SavedSong>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("artist", it.artist)
                put("thumbnail", it.thumbnail ?: "")
            })
        }
        prefs.edit().putString("songs", arr.toString()).apply()
    }

    fun isSaved(id: String) = songs().any { it.id == id }

    fun toggle(song: SavedSong): Boolean {
        val current = songs().toMutableList()
        val existed = current.any { it.id == song.id }
        if (existed) current.removeAll { it.id == song.id } else current.add(0, song)
        saveSongs(current)
        return !existed
    }

    fun playlists(): List<Playlist> {
        val obj = JSONObject(prefs.getString("playlists", "{}") ?: "{}")
        val names = obj.names() ?: return emptyList()
        return (0 until names.length()).map { i ->
            val name = names.getString(i)
            val ids = obj.getJSONArray(name)
            Playlist(name, (0 until ids.length()).map { ids.getString(it) })
        }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        val obj = JSONObject(prefs.getString("playlists", "{}") ?: "{}")
        if (!obj.has(name)) obj.put(name, JSONArray())
        prefs.edit().putString("playlists", obj.toString()).apply()
    }

    fun addToPlaylist(name: String, song: SavedSong) {
        toggleIfMissing(song)
        val obj = JSONObject(prefs.getString("playlists", "{}") ?: "{}")
        val ids = obj.optJSONArray(name) ?: JSONArray()
        if ((0 until ids.length()).none { ids.getString(it) == song.id }) ids.put(song.id)
        obj.put(name, ids)
        prefs.edit().putString("playlists", obj.toString()).apply()
    }

    private fun toggleIfMissing(song: SavedSong) {
        if (!isSaved(song.id)) saveSongs(listOf(song) + songs())
    }

    fun playlistSongs(name: String): List<SavedSong> {
        val ids = playlists().firstOrNull { it.name == name }?.songIds.orEmpty()
        return ids.mapNotNull { id -> songs().firstOrNull { it.id == id } }
    }
}
