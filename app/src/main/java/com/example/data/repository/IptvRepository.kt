package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.database.*
import com.example.data.parser.M3uParser
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URL
import java.util.concurrent.TimeUnit

class IptvRepository(private val context: Context) {
    private val TAG = "IptvRepository"
    private val database = AppDatabase.getDatabase(context)
    private val playlistDao = database.playlistDao()
    private val channelDao = database.channelDao()
    private val historyDao = database.historyDao()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    // Flow API
    fun getAllPlaylists(): Flow<List<Playlist>> = playlistDao.getAllPlaylists()
    fun getAllChannels(): Flow<List<Channel>> = channelDao.getAllChannels()
    fun getChannelsByPlaylist(playlistId: Int): Flow<List<Channel>> = channelDao.getChannelsByPlaylist(playlistId)
    fun getFavoriteChannels(): Flow<List<Channel>> = channelDao.getFavoriteChannels()
    fun getWatchHistory(): Flow<List<WatchHistory>> = historyDao.getWatchHistory()

    suspend fun getPlaylistById(playlistId: Int): Playlist? = playlistDao.getPlaylistById(playlistId)

    suspend fun setFavorite(channelId: Int, isFavorite: Boolean) {
        channelDao.setFavorite(channelId, isFavorite)
    }

    suspend fun setHidden(channelId: Int, isHidden: Boolean) {
        channelDao.setHidden(channelId, isHidden)
    }

    suspend fun addWatchHistory(channelName: String, channelUrl: String, logo: String?, category: String) {
        historyDao.deleteHistoryByUrl(channelUrl) // avoid duplicates, push to top
        historyDao.insertHistory(
            WatchHistory(
                channelName = channelName,
                channelUrl = channelUrl,
                channelLogo = logo,
                category = category,
                watchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearWatchHistory() {
        historyDao.clearHistory()
    }

    suspend fun deletePlaylist(playlistId: Int) {
        withContext(Dispatchers.IO) {
            channelDao.deleteChannelsByPlaylist(playlistId)
            playlistDao.deletePlaylistById(playlistId)
        }
    }

    suspend fun addPlaylistFromUrl(name: String, url: String, type: String): Result<Playlist> = withContext(Dispatchers.IO) {
        try {
            if (url.trim().isEmpty()) {
                return@withContext Result.failure(Exception("URL cannot be empty"))
            }

            // Fetch content
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("Failed to download playlist: HTTP ${response.code}"))
                }
                val content = response.body?.string() ?: return@withContext Result.failure(Exception("Empty response body"))

                val playlist = Playlist(name = name, url = url, type = type)
                val playlistId = playlistDao.insertPlaylist(playlist).toInt()
                val parsedChannels = M3uParser.parse(content, playlistId)

                if (parsedChannels.isEmpty()) {
                    playlistDao.deletePlaylistById(playlistId)
                    return@withContext Result.failure(Exception("No channels found in playlist"))
                }

                channelDao.insertChannels(parsedChannels)
                return@withContext Result.success(playlist.copy(id = playlistId))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add playlist from URL", e)
            return@withContext Result.failure(e)
        }
    }

    suspend fun addPlaylistFromContent(name: String, content: String, type: String): Result<Playlist> = withContext(Dispatchers.IO) {
        try {
            val playlist = Playlist(name = name, type = type)
            val playlistId = playlistDao.insertPlaylist(playlist).toInt()
            val parsedChannels = M3uParser.parse(content, playlistId)

            if (parsedChannels.isEmpty()) {
                playlistDao.deletePlaylistById(playlistId)
                return@withContext Result.failure(Exception("No channels found in playlist"))
            }

            channelDao.insertChannels(parsedChannels)
            return@withContext Result.success(playlist.copy(id = playlistId))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add playlist from content", e)
            return@withContext Result.failure(e)
        }
    }

    suspend fun addXtreamPlaylist(name: String, serverUrl: String, user: String, pass: String): Result<Playlist> = withContext(Dispatchers.IO) {
        try {
            // Normalize server URL
            var cleanUrl = serverUrl.trim()
            if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                cleanUrl = "http://$cleanUrl"
            }
            if (cleanUrl.endsWith("/")) {
                cleanUrl = cleanUrl.substring(0, cleanUrl.length - 1)
            }

            val loginUrl = "$cleanUrl/player_api.php?username=$user&password=$pass"
            val request = Request.Builder().url(loginUrl).build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("Server connection failed: HTTP ${response.code}"))
                }
                
                val bodyStr = response.body?.string() ?: ""
                if (bodyStr.contains("auth\":0") || bodyStr.contains("status\":\"None\"")) {
                    return@withContext Result.failure(Exception("Authentication failed: Invalid username or password"))
                }
            }

            // Insert Playlist
            val playlist = Playlist(
                name = name,
                url = cleanUrl,
                type = "XTREAM",
                username = user,
                password = pass
            )
            val playlistId = playlistDao.insertPlaylist(playlist).toInt()

            // Fetch categories
            val categoriesUrl = "$cleanUrl/player_api.php?username=$user&password=$pass&action=get_live_categories"
            val categoriesRequest = Request.Builder().url(categoriesUrl).build()
            val categoryMap = mutableMapOf<String, String>()

            try {
                okHttpClient.newCall(categoriesRequest).execute().use { catResponse ->
                    if (catResponse.isSuccessful) {
                        val catStr = catResponse.body?.string() ?: "[]"
                        val listType = Types.newParameterizedType(List::class.java, Map::class.java)
                        val adapter = moshi.adapter<List<Map<String, Any>>>(listType)
                        val catList = adapter.fromJson(catStr)
                        catList?.forEach { item ->
                            val catId = item["category_id"]?.toString() ?: ""
                            val catName = item["category_name"]?.toString() ?: ""
                            if (catId.isNotEmpty() && catName.isNotEmpty()) {
                                categoryMap[catId] = catName
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load categories for Xtream API, using default", e)
            }

            // Fetch streams
            val streamsUrl = "$cleanUrl/player_api.php?username=$user&password=$pass&action=get_live_streams"
            val streamsRequest = Request.Builder().url(streamsUrl).build()
            val channels = mutableListOf<Channel>()

            okHttpClient.newCall(streamsRequest).execute().use { streamsResponse ->
                if (!streamsResponse.isSuccessful) {
                    playlistDao.deletePlaylistById(playlistId)
                    return@withContext Result.failure(Exception("Failed to retrieve live streams from Xtream Server"))
                }

                val streamsStr = streamsResponse.body?.string() ?: "[]"
                val listType = Types.newParameterizedType(List::class.java, Map::class.java)
                val adapter = moshi.adapter<List<Map<String, Any>>>(listType)
                val streamsList = adapter.fromJson(streamsStr)

                streamsList?.forEach { item ->
                    val streamId = item["stream_id"]?.toString() ?: ""
                    val chName = item["name"]?.toString() ?: "Live Stream"
                    val logoUrl = item["stream_icon"]?.toString()
                    val catId = item["category_id"]?.toString() ?: ""
                    val category = categoryMap[catId] ?: "Other"

                    // Xtream stream URL structure: http://<server>:<port>/live/<user>/<pass>/<stream_id>.ts
                    val streamUrl = "$cleanUrl/live/$user/$pass/$streamId.ts"

                    channels.add(
                        Channel(
                            playlistId = playlistId,
                            name = chName,
                            url = streamUrl,
                            logo = if (logoUrl.isNullOrEmpty()) null else logoUrl,
                            category = category
                        )
                    )
                }
            }

            if (channels.isEmpty()) {
                playlistDao.deletePlaylistById(playlistId)
                return@withContext Result.failure(Exception("No live channels found on Xtream Server"))
            }

            channelDao.insertChannels(channels)
            return@withContext Result.success(playlist.copy(id = playlistId))

        } catch (e: Exception) {
            Log.e(TAG, "Failed to authenticate with Xtream API", e)
            return@withContext Result.failure(e)
        }
    }

    suspend fun refreshPlaylist(playlistId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val playlist = playlistDao.getPlaylistById(playlistId) ?: return@withContext Result.failure(Exception("Playlist not found"))
            
            // Delete channels
            channelDao.deleteChannelsByPlaylist(playlistId)

            val result = when (playlist.type) {
                "M3U", "M3U8" -> {
                    val url = playlist.url
                    if (url != null) {
                        val request = Request.Builder().url(url).build()
                        okHttpClient.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) {
                                return@withContext Result.failure(Exception("HTTP ${response.code}"))
                            }
                            val content = response.body?.string() ?: ""
                            val parsedChannels = M3uParser.parse(content, playlistId)
                            if (parsedChannels.isNotEmpty()) {
                                channelDao.insertChannels(parsedChannels)
                                Result.success(Unit)
                            } else {
                                Result.failure(Exception("No channels found"))
                            }
                        }
                    } else {
                        Result.failure(Exception("Playlist URL is empty"))
                    }
                }
                "XTREAM" -> {
                    val user = playlist.username ?: ""
                    val pass = playlist.password ?: ""
                    val cleanUrl = playlist.url ?: ""
                    
                    // Fetch categories
                    val categoriesUrl = "$cleanUrl/player_api.php?username=$user&password=$pass&action=get_live_categories"
                    val categoriesRequest = Request.Builder().url(categoriesUrl).build()
                    val categoryMap = mutableMapOf<String, String>()

                    try {
                        okHttpClient.newCall(categoriesRequest).execute().use { catResponse ->
                            if (catResponse.isSuccessful) {
                                val catStr = catResponse.body?.string() ?: "[]"
                                val listType = Types.newParameterizedType(List::class.java, Map::class.java)
                                val adapter = moshi.adapter<List<Map<String, Any>>>(listType)
                                val catList = adapter.fromJson(catStr)
                                catList?.forEach { item ->
                                    val catId = item["category_id"]?.toString() ?: ""
                                    val catName = item["category_name"]?.toString() ?: ""
                                    categoryMap[catId] = catName
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to refresh categories", e)
                    }

                    // Streams
                    val streamsUrl = "$cleanUrl/player_api.php?username=$user&password=$pass&action=get_live_streams"
                    val streamsRequest = Request.Builder().url(streamsUrl).build()
                    val channels = mutableListOf<Channel>()

                    okHttpClient.newCall(streamsRequest).execute().use { streamsResponse ->
                        if (streamsResponse.isSuccessful) {
                            val streamsStr = streamsResponse.body?.string() ?: "[]"
                            val listType = Types.newParameterizedType(List::class.java, Map::class.java)
                            val adapter = moshi.adapter<List<Map<String, Any>>>(listType)
                            val streamsList = adapter.fromJson(streamsStr)

                            streamsList?.forEach { item ->
                                val streamId = item["stream_id"]?.toString() ?: ""
                                val chName = item["name"]?.toString() ?: "Live Stream"
                                val logoUrl = item["stream_icon"]?.toString()
                                val catId = item["category_id"]?.toString() ?: ""
                                val category = categoryMap[catId] ?: "Other"
                                val streamUrl = "$cleanUrl/live/$user/$pass/$streamId.ts"

                                channels.add(
                                    Channel(
                                        playlistId = playlistId,
                                        name = chName,
                                        url = streamUrl,
                                        logo = if (logoUrl.isNullOrEmpty()) null else logoUrl,
                                        category = category
                                    )
                                )
                            }
                        }
                    }

                    if (channels.isNotEmpty()) {
                        channelDao.insertChannels(channels)
                        Result.success(Unit)
                    } else {
                        Result.failure(Exception("No streams returned"))
                    }
                }
                else -> Result.failure(Exception("Unknown playlist type"))
            }
            result
        } catch (e: Exception) {
            Log.e(TAG, "Failed to refresh playlist", e)
            Result.failure(e)
        }
    }

    suspend fun loadSamplePlaylist(): Boolean {
        // Pre-loaded Free IPTV lists (from a reliable source such as iptv-org or a small curated selection so the app compiles and is immediately functional!)
        // Let's create a curated list of popular free and legal channels so that it's highly usable even if the user has no playlist ready!
        val samplePlaylistContent = """
            #EXTM3U
            #EXTINF:-1 tvg-id="AlJazeera" tvg-name="Al Jazeera English" tvg-logo="https://www.aljazeera.com/assets/images/aje-logo-card.png" group-title="News",Al Jazeera English
            https://live-news-manifest.elemental.aljazeera.net/aje/aje.m3u8
            #EXTINF:-1 tvg-id="France24" tvg-name="France 24 English" tvg-logo="https://static.france24.com/meta_default_f24.png" group-title="News",France 24 English
            https://static.france24.com/live/F24_EN_LO_HLS/live_tv.m3u8
            #EXTINF:-1 tvg-id="DW" tvg-name="DW English" tvg-logo="https://www.dw.com/favicon.ico" group-title="News",DW English
            https://dwamdstream102.akamaized.net/hls/live/2014190/dwstream102/index.m3u8
            #EXTINF:-1 tvg-id="RedBullTV" tvg-name="Red Bull TV" tvg-logo="https://www.redbull.com/v3/resources/images/favicon.ico" group-title="Sports",Red Bull TV
            https://rbmn-live.akamaized.net/hls/live/590964/RedBullTV-US-Primary/master.m3u8
            #EXTINF:-1 tvg-id="NASA" tvg-name="NASA TV" tvg-logo="https://www.nasa.gl/favicon.ico" group-title="Documentary",NASA TV
            https://ntv1.nasatv.live/nasa1/index.m3u8
            #EXTINF:-1 tvg-id="Somi" tvg-name="Big Buck Bunny Video" tvg-logo="https://peach.blender.org/wp-content/uploads/title_anidb.jpg" group-title="Movies",Big Buck Bunny (MP4 Test)
            https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4
            #EXTINF:-1 tvg-id="Suez" tvg-name="Tears of Steel Video" tvg-logo="https://mango.blender.org/wp-content/uploads/2013/05/01_making_of_teaser.jpg" group-title="Movies",Tears of Steel (MPEG-DASH/HLS Test)
            https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4
        """.trimIndent()
        
        return withContext(Dispatchers.IO) {
            val count = playlistDao.getAllPlaylists().first().size
            if (count == 0) {
                val res = addPlaylistFromContent("Demo TV Channel List", samplePlaylistContent, "M3U")
                res.isSuccess
            } else {
                false
            }
        }
    }
}
