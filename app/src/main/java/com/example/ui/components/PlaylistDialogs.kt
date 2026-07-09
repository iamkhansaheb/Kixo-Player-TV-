package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.IptvViewModel
import com.example.ui.UiNotification

@Composable
fun AddPlaylistDialog(
    viewModel: IptvViewModel,
    onDismiss: () -> Unit
) {
    var isXtream by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    
    // M3U URL Fields
    var url by remember { mutableStateOf("") }
    
    // Xtream Codes Fields
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    val isBn = viewModel.currentLanguage == "bn"

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isBn) "প্লেলিস্ট যুক্ত করুন" else "Add Playlist / Stream",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Spacer(modifier = Modifier.height(16.dp))

                // Tab Switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    FilterChip(
                        selected = !isXtream,
                        onClick = { isXtream = false },
                        label = { Text(if (isBn) "M3U লিঙ্ক" else "M3U Link") }
                    )
                    FilterChip(
                        selected = isXtream,
                        onClick = { isXtream = true },
                        label = { Text(if (isBn) "এক্সট্রিম কোড API" else "Xtream Codes API") }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Common Name Field
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isBn) "প্লেলিস্টের নাম" else "Playlist Name") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (!isXtream) {
                    // M3U url
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text(if (isBn) "M3U প্লেলিস্ট URL" else "M3U Playlist URL") },
                        placeholder = { Text("https://example.com/playlist.m3u") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                } else {
                    // Xtream fields
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text(if (isBn) "সার্ভার URL" else "Server URL") },
                        placeholder = { Text("http://provider.tv:8080") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(if (isBn) "ইউজারনেম" else "Username") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (isBn) "পাসওয়ার্ড" else "Password") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(if (isBn) "বাতিল" else "Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            if (name.trim().isEmpty()) {
                                viewModel.showNotification(
                                    UiNotification.Error(
                                        "Please enter a playlist name",
                                        "দয়া করে একটি প্লেলিস্টের নাম লিখুন"
                                    )
                                )
                                return@Button
                            }
                            if (!isXtream) {
                                if (url.trim().isEmpty()) {
                                    viewModel.showNotification(
                                        UiNotification.Error(
                                            "Please enter the M3U URL",
                                            "দয়া করে M3U URL টি লিখুন"
                                        )
                                    )
                                    return@Button
                                }
                                viewModel.addPlaylistFromUrl(name, url)
                            } else {
                                if (serverUrl.trim().isEmpty() || username.trim().isEmpty() || password.trim().isEmpty()) {
                                    viewModel.showNotification(
                                        UiNotification.Error(
                                            "Please fill all Xtream fields",
                                            "দয়া করে এক্সট্রিম সার্ভারের সব তথ্য পূরণ করুন"
                                        )
                                    )
                                    return@Button
                                }
                                viewModel.addXtreamPlaylist(name, serverUrl, username, password)
                            }
                            onDismiss()
                        }
                    ) {
                        Text(if (isBn) "যুক্ত করুন" else "Import")
                    }
                }
            }
        }
    }
}
