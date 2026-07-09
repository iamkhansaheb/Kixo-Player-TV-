package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.database.Channel
import com.example.ui.IptvViewModel
import com.example.ui.UiNotification
import com.example.ui.components.AddPlaylistDialog
import com.example.ui.components.SidebarView
import com.example.ui.components.VideoPlayerView
import com.example.ui.components.translateCategory
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var viewModel: IptvViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: IptvViewModel = viewModel()
            viewModel = vm
            
            MyApplicationTheme(
                isDark = vm.isDarkTheme,
                isAmoled = vm.isAmoledBlack,
                isBlue = vm.isBlueTheme
            ) {
                MainContentScreen(vm)
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel?.isInPipMode = isInPictureInPictureMode
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContentScreen(viewModel: IptvViewModel) {
    val coroutineScope = rememberCoroutineScope()
    val isBn = viewModel.currentLanguage == "bn"

    // Responsive configuration check
    val configuration = LocalConfiguration.current
    val isExpandedScreen = configuration.screenWidthDp >= 750

    // Mobile Drawer state
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    // Dialog state
    var showAddPlaylistDialog by remember { mutableStateOf(false) }

    // Collect flows
    val playlists by viewModel.playlists.collectAsState()
    val favorites by viewModel.favoriteChannels.collectAsState()
    val history by viewModel.watchHistory.collectAsState()
    val allChannelsList by viewModel.allChannels.collectAsState()
    
    // Computed States (automatically updates when source flows change)
    val filteredChannels = remember(allChannelsList, viewModel.selectedPlaylistId, viewModel.selectedCategory, viewModel.searchQuery) {
        viewModel.getFilteredChannels()
    }
    val categories = remember(allChannelsList, viewModel.selectedPlaylistId) {
        viewModel.getAvailableCategories()
    }

    // --- MAIN RENDER ROOT ---
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (viewModel.isInPipMode && viewModel.currentChannel != null) {
            // Render video player only, filling the screen in PiP mode
            VideoPlayerView(
                channel = viewModel.currentChannel!!,
                viewModel = viewModel,
                onClose = { viewModel.stopPlayback() }
            )
        } else {
            // --- STANDARD SCREEN FLOW ---
            if (isExpandedScreen) {
                // TABLET / DESKTOP permanent split layout
                Row(modifier = Modifier.fillMaxSize()) {
                    SidebarView(
                        viewModel = viewModel,
                        onAddPlaylistClick = { showAddPlaylistDialog = true },
                        modifier = Modifier
                            .width(300.dp)
                            .fillMaxHeight()
                    )
                    
                    VerticalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                    Box(modifier = Modifier.weight(1f)) {
                        DashboardMainContent(
                            viewModel = viewModel,
                            filteredChannels = filteredChannels,
                            categories = categories,
                            favorites = favorites,
                            history = history,
                            isBn = isBn,
                            onMenuClick = null // No drawer menu button needed on tablet
                        )
                    }
                }
            } else {
                // MOBILE sliding drawer layout
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.width(300.dp),
                            drawerContainerColor = MaterialTheme.colorScheme.surface
                        ) {
                            SidebarView(
                                viewModel = viewModel,
                                onAddPlaylistClick = {
                                    showAddPlaylistDialog = true
                                    coroutineScope.launch { drawerState.close() }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                ) {
                    DashboardMainContent(
                        viewModel = viewModel,
                        filteredChannels = filteredChannels,
                        categories = categories,
                        favorites = favorites,
                        history = history,
                        isBn = isBn,
                        onMenuClick = {
                            coroutineScope.launch {
                                if (drawerState.isClosed) drawerState.open() else drawerState.close()
                            }
                        }
                    )
                }
            }

            // --- FULLSCREEN NATIVE VIDEO PLAYER LAYER ---
            viewModel.currentChannel?.let { channel ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    VideoPlayerView(
                        channel = channel,
                        viewModel = viewModel,
                        onClose = { viewModel.stopPlayback() }
                    )
                }
            }

            // --- DIALOGS ---
            if (showAddPlaylistDialog) {
                AddPlaylistDialog(
                    viewModel = viewModel,
                    onDismiss = { showAddPlaylistDialog = false }
                )
            }

            // --- TRANSIENT STATUS NOTIFICATIONS ---
            NotificationBanner(
                activeNotification = viewModel.activeNotification,
                isBn = isBn,
                onDismiss = { viewModel.dismissNotification() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            )

            // --- PLAYLIST BACKGROUND LOADER SPINNER ---
            if (viewModel.isPlaylistLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (isBn) "প্লেলিস্ট প্রসেস হচ্ছে..." else "Processing Playlist...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardMainContent(
    viewModel: IptvViewModel,
    filteredChannels: List<Channel>,
    categories: List<String>,
    favorites: List<Channel>,
    history: List<com.example.data.database.WatchHistory>,
    isBn: Boolean,
    onMenuClick: (() -> Unit)?
) {
    val allChannelsList by viewModel.allChannels.collectAsState()
    val configuration = LocalConfiguration.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Status Bar Mock matching Design HTML
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF10B981))
                )
                Text(
                    text = if (isBn) "নেটওয়ার্ক স্থিতিশীল" else "NETWORK STABLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF10B981),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
            Text(
                text = "10:45 AM",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                fontFamily = FontFamily.Monospace
            )
        }

        // TOP DASHBOARD BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onMenuClick != null) {
                    IconButton(onClick = onMenuClick, modifier = Modifier.testTag("menu_button")) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Menu",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isBn) "ড্যাশবোর্ড" else "Dashboard",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Sync Refresh Button
            IconButton(
                onClick = {
                    val pId = viewModel.selectedPlaylistId
                    if (pId != null) {
                        viewModel.refreshPlaylist(pId)
                    } else {
                        viewModel.showNotification(
                            UiNotification.Info(
                                "Select a playlist in the sidebar to refresh it",
                                "রিফ্রেশ করতে সাইডবার থেকে একটি নির্দিষ্ট প্লেলিস্ট নির্বাচন করুন"
                            )
                        )
                    }
                },
                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Horizontal Category Chips List
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 16.dp)
        ) {
            items(categories) { category ->
                val label = translateCategory(category, isBn)
                val isSelected = viewModel.selectedCategory == category
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.selectedCategory = category },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.Black
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // GRID OF CHANNELS OR SUB-SECTIONS (History / Favorites)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (allChannelsList.isEmpty()) {
                // Empty State Placeholder
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TvOff,
                            contentDescription = "No channels",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                            modifier = Modifier.size(80.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (isBn) "কোনো প্লেলিস্ট পাওয়া যায়নি" else "No Channels / Playlists Loaded",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isBn) "নতুন একটি M3U লিঙ্ক যোগ করতে সাইডবারের + আইকন ক্লিক করুন" else "Import M3U links or Xtream Codes in the sidebar to begin watching.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Primary channels grid
                Column(modifier = Modifier.fillMaxSize()) {
                    
                    // Conditionally render Watch History and Favorites headers at the top if searching "All"
                    if (viewModel.selectedCategory == "All" && viewModel.searchQuery.trim().isEmpty()) {
                        
                        // FEATURED LIVE STREAM HERO BANNER matching Design HTML
                        val featuredChannel = filteredChannels.firstOrNull()
                        if (featuredChannel != null) {
                            Card(
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, Color(0xFF1E293B).copy(alpha = 0.5f)),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .aspectRatio(1.77f)
                                    .clickable { viewModel.playChannel(featuredChannel) }
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    // Ambient dark gradient overlay
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(
                                                        Color.Black.copy(alpha = 0.2f),
                                                        Color.Black.copy(alpha = 0.9f)
                                                    )
                                                )
                                            )
                                    )
                                    
                                    // 60 FPS | 8.2 MBPS Tag
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(12.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.5f))
                                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "60 FPS | 8.2 MBPS",
                                            color = Color.White.copy(alpha = 0.8f),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                    
                                    // Center Cyan Play Button
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF06B6D4))
                                            .clickable { viewModel.playChannel(featuredChannel) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play",
                                            tint = Color.Black,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    
                                    // Bottom Left Overlay Info
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(16.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xFFEF4444))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "LIVE",
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            
                                            Text(
                                                text = featuredChannel.name,
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = translateCategory(featuredChannel.category, isBn) + " • 4K HDR",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        // Watch History section
                        if (history.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isBn) "সম্প্রতি দেখা চ্যানেল" else "Recently Watched",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(onClick = { viewModel.clearHistory() }) {
                                    Text(if (isBn) "ইতিহাস মুছুন" else "Clear History", fontSize = 12.sp)
                                }
                            }
                            
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(end = 16.dp)
                            ) {
                                items(history) { recentItem ->
                                    RecentChannelCard(recentItem, isBn) {
                                        // Trigger playback of this channel
                                        val match = allChannelsList.firstOrNull { it.url == recentItem.channelUrl }
                                        if (match != null) {
                                            viewModel.playChannel(match)
                                        } else {
                                            // Handle raw playback
                                            viewModel.playChannel(
                                                Channel(
                                                    playlistId = 0,
                                                    name = recentItem.channelName,
                                                    url = recentItem.channelUrl,
                                                    logo = recentItem.channelLogo,
                                                    category = recentItem.category
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        // Favorites Row section
                        if (favorites.isNotEmpty()) {
                            Text(
                                text = if (isBn) "প্রিয় চ্যানেল তালিকা" else "Favorites",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                            
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(end = 16.dp)
                            ) {
                                items(favorites) { favChannel ->
                                    ChannelGridCard(
                                        channel = favChannel,
                                        isBn = isBn,
                                        onClick = { viewModel.playChannel(favChannel) },
                                        onFavoriteClick = { viewModel.toggleFavorite(favChannel) },
                                        onDeleteClick = { viewModel.deleteChannel(favChannel) },
                                        modifier = Modifier.width(160.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }

                    // MAIN GRID HEADER
                    Text(
                        text = if (isBn) "চ্যানেলসমূহ (${filteredChannels.size})" else "Channels (${filteredChannels.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )

                    if (filteredChannels.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBn) "কোনো চ্যানেল পাওয়া যায়নি" else "No channels match your search",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                            )
                        }
                    } else {
                        // Responsive grid spacing
                        val gridCells = when {
                            configuration.screenWidthDp >= 1000 -> GridCells.Fixed(5)
                            configuration.screenWidthDp >= 750 -> GridCells.Fixed(4)
                            configuration.screenWidthDp >= 480 -> GridCells.Fixed(3)
                            else -> GridCells.Fixed(2)
                        }

                        LazyVerticalGrid(
                            columns = gridCells,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filteredChannels) { channel ->
                                ChannelGridCard(
                                    channel = channel,
                                    isBn = isBn,
                                    onClick = { viewModel.playChannel(channel) },
                                    onFavoriteClick = { viewModel.toggleFavorite(channel) },
                                    onDeleteClick = { viewModel.deleteChannel(channel) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChannelGridCard(
    channel: Channel,
    isBn: Boolean,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    val nameHash = channel.name.hashCode()
    val gradients = listOf(
        listOf(Color(0xFF6366F1), Color(0xFFA855F7)), // Indigo to Purple
        listOf(Color(0xFFF97316), Color(0xFFEF4444)), // Orange to Red
        listOf(Color(0xFF3B82F6), Color(0xFF06B6D4)), // Blue to Cyan
        listOf(Color(0xFF10B981), Color(0xFF14B8A6))  // Emerald to Teal
    )
    val selectedGrad = gradients[kotlin.math.abs(nameHash) % gradients.size]
    val brush = Brush.linearGradient(selectedGrad)

    Card(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color(0xFF1E293B).copy(alpha = 0.4f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { showMenu = true }
            )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // TV Channel Logo Container
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .then(
                            if (channel.logo.isNullOrEmpty()) {
                                Modifier.background(brush)
                            } else {
                                Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!channel.logo.isNullOrEmpty()) {
                        AsyncImage(
                            model = channel.logo,
                            contentDescription = channel.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        // Initials Fallback
                        val initials = channel.name.take(2).uppercase()
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Channel Name
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                // Channel Category
                Text(
                    text = translateCategory(channel.category, isBn),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Small Floating Favorite Button on the top right
            IconButton(
                onClick = onFavoriteClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(28.dp)
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (channel.isFavorite) Color.Red else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }

            // Quick Actions Context Menu
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                DropdownMenuItem(
                    text = { Text(if (channel.isFavorite) "Remove Favorite" else "Add Favorite") },
                    leadingIcon = { Icon(Icons.Default.Favorite, contentDescription = "Favorite") },
                    onClick = {
                        onFavoriteClick()
                        showMenu = false
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete / Hide Channel", color = Color.Red) },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red) },
                    onClick = {
                        onDeleteClick()
                        showMenu = false
                    }
                )
            }
        }
    }
}

@Composable
fun RecentChannelCard(
    historyItem: com.example.data.database.WatchHistory,
    isBn: Boolean,
    onClick: () -> Unit
) {
    val nameHash = historyItem.channelName.hashCode()
    val gradients = listOf(
        listOf(Color(0xFF6366F1), Color(0xFFA855F7)), // Indigo to Purple
        listOf(Color(0xFFF97316), Color(0xFFEF4444)), // Orange to Red
        listOf(Color(0xFF3B82F6), Color(0xFF06B6D4)), // Blue to Cyan
        listOf(Color(0xFF10B981), Color(0xFF14B8A6))  // Emerald to Teal
    )
    val selectedGrad = gradients[kotlin.math.abs(nameHash) % gradients.size]
    val brush = Brush.linearGradient(selectedGrad)

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF1E293B).copy(alpha = 0.3f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .width(130.dp)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .padding(10.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (historyItem.channelLogo.isNullOrEmpty()) {
                            Modifier.background(brush)
                        } else {
                            Modifier.background(MaterialTheme.colorScheme.secondaryContainer)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!historyItem.channelLogo.isNullOrEmpty()) {
                    AsyncImage(
                        model = historyItem.channelLogo,
                        contentDescription = historyItem.channelName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    val initials = historyItem.channelName.take(2).uppercase()
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = historyItem.channelName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun NotificationBanner(
    activeNotification: UiNotification?,
    isBn: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = activeNotification != null,
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it },
        modifier = modifier
    ) {
        activeNotification?.let { notif ->
            val message = if (isBn) notif.messageBn else notif.messageEn
            val (containerColor, contentColor) = when (notif) {
                is UiNotification.Success -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                is UiNotification.Error -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                is UiNotification.Info -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
            }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = containerColor),
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 450.dp)
                    .testTag("notification_banner")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (notif) {
                            is UiNotification.Success -> Icons.Default.CheckCircle
                            is UiNotification.Error -> Icons.Default.Error
                            is UiNotification.Info -> Icons.Default.Info
                        },
                        contentDescription = "Notification",
                        tint = contentColor
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = contentColor)
                    }
                }
            }
        }
    }
}
