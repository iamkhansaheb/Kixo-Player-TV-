package com.example.data.parser

import android.util.Log
import com.example.data.database.Channel
import java.io.BufferedReader
import java.io.StringReader

object M3uParser {
    private const val TAG = "M3uParser"

    fun parse(m3uContent: String, playlistId: Int): List<Channel> {
        val channels = mutableListOf<Channel>()
        try {
            val reader = BufferedReader(StringReader(m3uContent))
            var line: String? = reader.readLine()
            
            // Validate header (standard M3U files start with #EXTM3U)
            // Some lists might have extra comments or leading spaces, we can be flexible but expect #EXTM3U
            var currentExtInfLine: String? = null
            
            while (line != null) {
                val trimmed = line.trim()
                if (trimmed.isEmpty()) {
                    line = reader.readLine()
                    continue
                }
                
                if (trimmed.startsWith("#EXTINF:")) {
                    currentExtInfLine = trimmed
                } else if (trimmed.startsWith("#")) {
                    // Other comments/directives, ignore or handle if needed
                } else {
                    // This is a stream URL!
                    if (currentExtInfLine != null) {
                        val channel = parseExtInfAndUrl(currentExtInfLine, trimmed, playlistId)
                        channels.add(channel)
                        currentExtInfLine = null
                    } else {
                        // Raw URL without metadata, create basic entry
                        val name = trimmed.substringAfterLast("/").substringBefore(".").ifEmpty { "Stream ${channels.size + 1}" }
                        channels.add(
                            Channel(
                                playlistId = playlistId,
                                name = name,
                                url = trimmed,
                                category = "Uncategorized"
                            )
                        )
                    }
                }
                line = reader.readLine()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing M3U", e)
        }
        return channels
    }

    private fun parseExtInfAndUrl(extInf: String, url: String, playlistId: Int): Channel {
        // Formats:
        // #EXTINF:-1 tvg-id="" tvg-name="Channel" tvg-logo="url" group-title="Category",Channel Name
        
        // Find category (group-title)
        var category = getAttributeValue(extInf, "group-title") ?: "Other"
        if (category.isEmpty()) category = "Other"
        
        // Find logo (tvg-logo)
        val logo = getAttributeValue(extInf, "tvg-logo")
        
        // Find channel name
        // Usually, the channel name is after the last comma of the #EXTINF line
        val commaIndex = extInf.lastIndexOf(',')
        var name = if (commaIndex != -1 && commaIndex < extInf.length - 1) {
            extInf.substring(commaIndex + 1).trim()
        } else {
            getAttributeValue(extInf, "tvg-name") ?: "Unknown Channel"
        }
        
        if (name.isEmpty()) {
            name = getAttributeValue(extInf, "tvg-name") ?: "Channel"
        }
        
        return Channel(
            playlistId = playlistId,
            name = name,
            url = url,
            logo = logo,
            category = category
        )
    }

    private fun getAttributeValue(extInf: String, attributeName: String): String? {
        val key = "$attributeName="
        val index = extInf.indexOf(key)
        if (index == -1) return null
        
        val valueStart = index + key.length
        if (valueStart >= extInf.length) return null
        
        val quoteChar = extInf[valueStart]
        return if (quoteChar == '"' || quoteChar == '\'') {
            val endQuoteIndex = extInf.indexOf(quoteChar, valueStart + 1)
            if (endQuoteIndex != -1) {
                extInf.substring(valueStart + 1, endQuoteIndex)
            } else {
                null
            }
        } else {
            // Unquoted value, find next space or comma
            val nextSpace = extInf.indexOf(' ', valueStart)
            val nextComma = extInf.indexOf(',', valueStart)
            val end = listOf(nextSpace, nextComma, extInf.length).filter { it != -1 }.minOrNull() ?: extInf.length
            extInf.substring(valueStart, end)
        }
    }
}
