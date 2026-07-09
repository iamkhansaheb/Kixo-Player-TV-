package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.Playlist
import com.example.ui.IptvViewModel

@Composable
fun SidebarView(
    viewModel: IptvViewModel,
    onAddPlaylistClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = viewModel.currentLanguage == "bn"
    
    val playlists by viewModel.playlists.collectAsState()
    val allChannelsList by viewModel.allChannels.collectAsState()
    val categories = remember(allChannelsList, viewModel.selectedPlaylistId) {
        viewModel.getAvailableCategories()
    }
    
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        // App Identity & Brand Banner
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Tv,
                contentDescription = "Kixo Logo",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Kixo Player TV",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isBn) "ডেভেলপার: সাকিব আল হাসান সেলিম" else "Developer: Sakib Al Selim",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }

        Divider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), modifier = Modifier.padding(bottom = 16.dp))

        // Search Box
        OutlinedTextField(
            value = viewModel.searchQuery,
            onValueChange = { viewModel.searchQuery = it },
            placeholder = { Text(if (isBn) "চ্যানেল খুঁজুন..." else "Search channels...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
            trailingIcon = {
                if (viewModel.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            shape = RoundedCornerShape(12.dp)
        )

        // Sidebar Content Scroll
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            
            // PLAYLISTS SECTION
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBn) "প্লেলিস্টসমূহ" else "Playlists",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onAddPlaylistClick, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Add Playlist", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))

                // Default "All Playlists" Item
                PlaylistSidebarItem(
                    name = if (isBn) "সব চ্যানেল" else "All Playlists",
                    isSelected = viewModel.selectedPlaylistId == null,
                    onSelect = {
                        viewModel.selectedPlaylistId = null
                        viewModel.selectedCategory = "All"
                    },
                    onDelete = null,
                    onRefresh = null
                )
            }

            // Playlist list items
            items(playlists) { playlist ->
                PlaylistSidebarItem(
                    name = playlist.name,
                    isSelected = viewModel.selectedPlaylistId == playlist.id,
                    onSelect = {
                        viewModel.selectedPlaylistId = playlist.id
                        viewModel.selectedCategory = "All"
                    },
                    onDelete = { viewModel.deletePlaylist(playlist.id) },
                    onRefresh = { viewModel.refreshPlaylist(playlist.id) }
                )
            }

            // CATEGORIES SECTION
            item {
                Text(
                    text = if (isBn) "ক্যাটাগরি" else "Categories",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                )
            }

            // Dynamic categories from playlist channels
            items(categories) { category ->
                val displayLabel = translateCategory(category, isBn)
                CategorySidebarItem(
                    name = displayLabel,
                    isSelected = viewModel.selectedCategory == category,
                    onClick = { viewModel.selectedCategory = category }
                )
            }
        }

        // FOOTER SETTINGS PANEL
        Divider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 12.dp))
        SettingsFooterView(viewModel, isBn)
    }
}

@Composable
fun PlaylistSidebarItem(
    name: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
    onRefresh: (() -> Unit)?
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable { onSelect() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.PlaylistPlay,
            contentDescription = "Playlist",
            tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )
        
        Spacer(modifier = Modifier.width(12.dp))
        
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (onDelete != null && onRefresh != null) {
            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Menu",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    DropdownMenuItem(
                        text = { Text("Refresh") },
                        leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = "Refresh") },
                        onClick = {
                            onRefresh()
                            showMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = Color.Red) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color.Red) },
                        onClick = {
                            onDelete()
                            showMenu = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun CategorySidebarItem(
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = getCategoryIcon(name),
            contentDescription = name,
            tint = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SettingsFooterView(viewModel: IptvViewModel, isBn: Boolean) {
    var showThemeMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (isBn) "সেটিংস" else "Settings",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Language toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isBn) "ভাষা (Language)" else "Language (ভাষা)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row {
                FilterChip(
                    selected = viewModel.currentLanguage == "bn",
                    onClick = { viewModel.currentLanguage = "bn" },
                    label = { Text("বাংলা", fontSize = 11.sp) },
                    modifier = Modifier.height(28.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                FilterChip(
                    selected = viewModel.currentLanguage == "en",
                    onClick = { viewModel.currentLanguage = "en" },
                    label = { Text("EN", fontSize = 11.sp) },
                    modifier = Modifier.height(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Theme selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isBn) "থিম পরিবর্তন" else "Theme Style",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Box {
                Button(
                    onClick = { showThemeMenu = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = when {
                            viewModel.isAmoledBlack -> if (isBn) "AMOLED ব্ল্যাক" else "AMOLED Black"
                            viewModel.isBlueTheme -> if (isBn) "নীল থিম" else "Blue Theme"
                            viewModel.isDarkTheme -> if (isBn) "ডার্ক থিম" else "Dark Theme"
                            else -> if (isBn) "লাইট থিম" else "Light Theme"
                        },
                        fontSize = 11.sp
                    )
                }
                
                DropdownMenu(
                    expanded = showThemeMenu,
                    onDismissRequest = { showThemeMenu = false },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    val themes = listOf(
                        "dark" to (if (isBn) "ডার্ক থিম" else "Dark Theme"),
                        "amoled" to (if (isBn) "AMOLED ব্ল্যাক" else "AMOLED Black"),
                        "blue" to (if (isBn) "নীল থিম" else "Blue Theme"),
                        "light" to (if (isBn) "লাইট থিম" else "Light Theme")
                    )
                    themes.forEach { (id, name) ->
                        DropdownMenuItem(
                            text = { Text(name, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                            onClick = {
                                viewModel.setTheme(id)
                                showThemeMenu = false
                            }
                        )
                    }
                }
            }
        }
    }
}

fun translateCategory(category: String, isBn: Boolean): String {
    if (!isBn) return category
    return when (category.lowercase()) {
        "all" -> "সব চ্যানেল"
        "sports", "খেলাধুলা" -> "খেলাধুলা"
        "news", "সংবাদ" -> "সংবাদ"
        "movies", "চলচ্চিত্র" -> "চলচ্চিত্র"
        "entertainment", "বিনোদন" -> "বিনোদন"
        "music", "গান" -> "গান"
        "kids", "কার্টুন" -> "শিশুতোষ"
        "documentary", "তথ্যচিত্র" -> "তথ্যচিত্র"
        "religion", "ইসলামিক" -> "ধর্মীয়"
        "lifestyle", "লাইফস্টাইল" -> "লাইফস্টাইল"
        "international", "আন্তর্জাতিক" -> "আন্তর্জাতিক"
        "local tv", "স্থানীয়" -> "স্থানীয় টিভি"
        "radio", "রেডিও" -> "রেডিও"
        else -> category
    }
}

fun getCategoryIcon(categoryName: String): androidx.compose.ui.graphics.vector.ImageVector {
    val norm = categoryName.lowercase()
    return when {
        norm.contains("all") || norm.contains("সব") -> Icons.Default.Tv
        norm.contains("sport") || norm.contains("খেলা") -> Icons.Default.SportsCricket
        norm.contains("news") || norm.contains("সংবাদ") -> Icons.Default.Announcement
        norm.contains("movie") || norm.contains("চলচ্চিত্র") -> Icons.Default.Movie
        norm.contains("music") || norm.contains("গান") -> Icons.Default.MusicNote
        norm.contains("kids") || norm.contains("কার্টুন") || norm.contains("শিশু") -> Icons.Default.ChildCare
        norm.contains("document") || norm.contains("তথ্য") -> Icons.Default.Public
        norm.contains("religion") || norm.contains("ধর্ম") || norm.contains("islam") -> Icons.Default.MenuBook
        norm.contains("radio") || norm.contains("রেডিও") -> Icons.Default.Radio
        norm.contains("local") || norm.contains("স্থানীয়") -> Icons.Default.Map
        else -> Icons.Default.Category
    }
}
