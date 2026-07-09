package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val url: String? = null,
    val type: String, // "M3U", "M3U8", "XTREAM"
    val username: String? = null,
    val password: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "channels")
data class Channel(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val playlistId: Int,
    val name: String,
    val url: String,
    val logo: String? = null,
    val category: String = "Other",
    val channelNum: Int = 0,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false
)

@Entity(tableName = "history")
data class WatchHistory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val channelName: String,
    val channelUrl: String,
    val channelLogo: String? = null,
    val category: String = "Other",
    val watchedAt: Long = System.currentTimeMillis()
)
