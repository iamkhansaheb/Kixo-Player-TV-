package com.example.ui

import android.app.Application
import android.os.CountDownTimer
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.Channel
import com.example.data.database.Playlist
import com.example.data.database.WatchHistory
import com.example.data.repository.IptvRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface UiNotification {
    val messageEn: String
    val messageBn: String

    data class Success(override val messageEn: String, override val messageBn: String) : UiNotification
    data class Error(override val messageEn: String, override val messageBn: String) : UiNotification
    data class Info(override val messageEn: String, override val messageBn: String) : UiNotification
}

class IptvViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "IptvViewModel"
    private val repository = IptvRepository(application)

    // UI state flows from Room
    val playlists: StateFlow<List<Playlist>> = repository.getAllPlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allChannels: StateFlow<List<Channel>> = repository.getAllChannels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteChannels: StateFlow<List<Channel>> = repository.getFavoriteChannels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchHistory: StateFlow<List<WatchHistory>> = repository.getWatchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Selected states
    var selectedPlaylistId by mutableStateOf<Int?>(null) // null = All
    var selectedCategory by mutableStateOf<String>("All") // "All" or a specific category
    var searchQuery by mutableStateOf("")
    
    // Active playback channel
    var currentChannel by mutableStateOf<Channel?>(null)
        private set

    // Settings
    var isDarkTheme by mutableStateOf(true)
    var isAmoledBlack by mutableStateOf(false)
    var isBlueTheme by mutableStateOf(false)
    var currentLanguage by mutableStateOf("bn") // "bn" or "en"
    
    // Notifications / alerts
    var activeNotification by mutableStateOf<UiNotification?>(null)
        private set

    // Speed Control
    var playbackSpeed by mutableStateOf(1.0f)

    // Sleep Timer
    var sleepTimerRemaining by mutableStateOf(0) // in seconds
    private var sleepTimer: CountDownTimer? = null

    // Player Lock
    var isPlayerLocked by mutableStateOf(false)

    // PiP Mode State
    var isInPipMode by mutableStateOf(false)

    // Loading State
    var isPlaylistLoading by mutableStateOf(false)

    // Gesture status overlays (shows transiently on screen during swipe)
    var gestureVolumeOverlay by mutableStateOf<Float?>(null) // 0..1
    var gestureBrightnessOverlay by mutableStateOf<Float?>(null) // 0..1
    var gestureSeekOverlay by mutableStateOf<String?>(null)

    init {
        viewModelScope.launch {
            // Load sample public channels if no playlist exists
            val loaded = repository.loadSamplePlaylist()
            if (loaded) {
                showNotification(
                    UiNotification.Success(
                        "Sample TV channels loaded successfully!",
                        "ডেমো টিভি চ্যানেল সফলভাবে লোড হয়েছে!"
                    )
                )
            }
        }
    }

    // Filtered channels (computed dynamically)
    fun getFilteredChannels(): List<Channel> {
        return allChannels.value.filter { channel ->
            val matchPlaylist = selectedPlaylistId == null || channel.playlistId == selectedPlaylistId
            val matchCategory = selectedCategory == "All" || channel.category.lowercase() == selectedCategory.lowercase()
            val matchQuery = searchQuery.trim().isEmpty() || channel.name.lowercase().contains(searchQuery.lowercase()) ||
                    channel.category.lowercase().contains(searchQuery.lowercase())
            matchPlaylist && matchCategory && matchQuery
        }
    }

    // Get unique categories for filtered playlist or overall
    fun getAvailableCategories(): List<String> {
        val channels = allChannels.value
        val filtered = if (selectedPlaylistId == null) channels else channels.filter { it.playlistId == selectedPlaylistId }
        val categories = filtered.map { it.category }.distinct().sorted()
        return listOf("All") + categories
    }

    // Channel Actions
    fun playChannel(channel: Channel) {
        currentChannel = channel
        viewModelScope.launch {
            repository.addWatchHistory(
                channelName = channel.name,
                channelUrl = channel.url,
                logo = channel.logo,
                category = channel.category
            )
        }
        showNotification(
            UiNotification.Info(
                "Now playing: ${channel.name}",
                "এখন চলছে: ${channel.name}"
            )
        )
    }

    fun stopPlayback() {
        currentChannel = null
    }

    fun playNextChannel() {
        val list = getFilteredChannels()
        if (list.isEmpty()) return
        val currentIndex = list.indexOfFirst { it.url == currentChannel?.url }
        if (currentIndex != -1 && currentIndex < list.size - 1) {
            playChannel(list[currentIndex + 1])
        } else if (list.isNotEmpty()) {
            playChannel(list.first()) // wrap around
        }
    }

    fun playPrevChannel() {
        val list = getFilteredChannels()
        if (list.isEmpty()) return
        val currentIndex = list.indexOfFirst { it.url == currentChannel?.url }
        if (currentIndex > 0) {
            playChannel(list[currentIndex - 1])
        } else if (list.isNotEmpty()) {
            playChannel(list.last()) // wrap around
        }
    }

    fun toggleFavorite(channel: Channel) {
        viewModelScope.launch {
            repository.setFavorite(channel.id, !channel.isFavorite)
            // Update current channel reference if it is the one playing
            if (currentChannel?.id == channel.id) {
                currentChannel = currentChannel?.copy(isFavorite = !channel.isFavorite)
            }
        }
    }

    fun deleteChannel(channel: Channel) {
        viewModelScope.launch {
            repository.setHidden(channel.id, true)
            if (currentChannel?.id == channel.id) {
                currentChannel = null
            }
            showNotification(
                UiNotification.Success(
                    "Channel removed",
                    "চ্যানেল মুছে ফেলা হয়েছে"
                )
            )
        }
    }

    // Playlist Actions
    fun addPlaylistFromUrl(name: String, url: String) {
        viewModelScope.launch {
            isPlaylistLoading = true
            val result = repository.addPlaylistFromUrl(name, url, "M3U")
            isPlaylistLoading = false
            if (result.isSuccess) {
                showNotification(
                    UiNotification.Success(
                        "Playlist loaded successfully!",
                        "প্লেলিস্ট সফলভাবে যোগ হয়েছে!"
                    )
                )
            } else {
                showNotification(
                    UiNotification.Error(
                        "Failed: ${result.exceptionOrNull()?.message}",
                        "ব্যর্থ হয়েছে: ${result.exceptionOrNull()?.message}"
                    )
                )
            }
        }
    }

    fun addXtreamPlaylist(name: String, serverUrl: String, user: String, pass: String) {
        viewModelScope.launch {
            isPlaylistLoading = true
            val result = repository.addXtreamPlaylist(name, serverUrl, user, pass)
            isPlaylistLoading = false
            if (result.isSuccess) {
                showNotification(
                    UiNotification.Success(
                        "Xtream Codes loaded successfully!",
                        "এক্সট্রিম কোড সফলভাবে যোগ হয়েছে!"
                    )
                )
            } else {
                showNotification(
                    UiNotification.Error(
                        "Failed: ${result.exceptionOrNull()?.message}",
                        "ব্যর্থ হয়েছে: ${result.exceptionOrNull()?.message}"
                    )
                )
            }
        }
    }

    fun deletePlaylist(playlistId: Int) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            if (selectedPlaylistId == playlistId) {
                selectedPlaylistId = null
                selectedCategory = "All"
            }
            // Check if current channel belongs to deleted playlist
            if (currentChannel?.playlistId == playlistId) {
                currentChannel = null
            }
            showNotification(
                UiNotification.Success(
                    "Playlist deleted",
                    "প্লেলিস্ট মুছে ফেলা হয়েছে"
                )
            )
        }
    }

    fun refreshPlaylist(playlistId: Int) {
        viewModelScope.launch {
            isPlaylistLoading = true
            val result = repository.refreshPlaylist(playlistId)
            isPlaylistLoading = false
            if (result.isSuccess) {
                showNotification(
                    UiNotification.Success(
                        "Playlist refreshed!",
                        "প্লেলিস্ট রিফ্রেশ করা হয়েছে!"
                    )
                )
            } else {
                showNotification(
                    UiNotification.Error(
                        "Refresh failed: ${result.exceptionOrNull()?.message}",
                        "রিফ্রেশ ব্যর্থ হয়েছে: ${result.exceptionOrNull()?.message}"
                    )
                )
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearWatchHistory()
            showNotification(
                UiNotification.Success(
                    "History cleared",
                    "ইতিহাস পরিষ্কার করা হয়েছে"
                )
            )
        }
    }

    // Sleep Timer
    fun setSleepTimer(minutes: Int) {
        sleepTimer?.cancel()
        if (minutes == 0) {
            sleepTimerRemaining = 0
            showNotification(
                UiNotification.Info(
                    "Sleep timer cancelled",
                    "স্লিপ টাইমার বাতিল করা হয়েছে"
                )
            )
            return
        }

        sleepTimerRemaining = minutes * 60
        sleepTimer = object : CountDownTimer((minutes * 60 * 1000).toLong(), 1000) {
            override fun onTick(millisUntilFinished: Long) {
                sleepTimerRemaining = (millisUntilFinished / 1000).toInt()
            }

            override fun onFinish() {
                sleepTimerRemaining = 0
                stopPlayback()
                showNotification(
                    UiNotification.Info(
                        "Playback stopped by sleep timer",
                        "স্লিপ টাইমারের কারণে প্লেব্যাক বন্ধ করা হয়েছে"
                    )
                )
            }
        }.start()

        showNotification(
            UiNotification.Info(
                "Sleep timer set for $minutes minutes",
                "স্লিপ টাইমার $minutes মিনিটের জন্য সেট করা হয়েছে"
            )
        )
    }

    // Notification Handler
    fun showNotification(notification: UiNotification) {
        activeNotification = notification
        // Auto dismiss after 4 seconds
        viewModelScope.launch {
            kotlinx.coroutines.delay(4000)
            if (activeNotification == notification) {
                activeNotification = null
            }
        }
    }

    fun dismissNotification() {
        activeNotification = null
    }

    // Toggle Themes
    fun setTheme(theme: String) {
        when (theme) {
            "light" -> {
                isDarkTheme = false
                isAmoledBlack = false
                isBlueTheme = false
            }
            "dark" -> {
                isDarkTheme = true
                isAmoledBlack = false
                isBlueTheme = false
            }
            "amoled" -> {
                isDarkTheme = true
                isAmoledBlack = true
                isBlueTheme = false
            }
            "blue" -> {
                isDarkTheme = true
                isAmoledBlack = false
                isBlueTheme = true
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sleepTimer?.cancel()
    }
}
