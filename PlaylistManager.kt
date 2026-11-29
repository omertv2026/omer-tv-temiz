package com.omertv.box

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class TvChannel(
    val id: String,
    val number: Int,
    val name: String,
    val group: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val isFavorite: Boolean = false
)

enum class SourceType(val label: String) {
    M3U("M3U / M3U8"),
    XTREAM("Xtream Codes"),
    MAG("MAG Portal")
}

data class PlaylistSource(
    val id: String,
    val title: String,
    val type: SourceType,
    val rawUrlOrHost: String,
    val username: String = "",
    val password: String = "",
    val macAddress: String = ""
)

class PlaylistManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("omer_tv_prefs", Context.MODE_PRIVATE)

    fun saveSources(sources: List<PlaylistSource>) {
        val arr = JSONArray()
        sources.forEach { src ->
            val obj = JSONObject().apply {
                put("id", src.id)
                put("title", src.title)
                put("type", src.type.name)
                put("rawUrlOrHost", src.rawUrlOrHost)
                put("username", src.username)
                put("password", src.password)
                put("macAddress", src.macAddress)
            }
            arr.put(obj)
        }
        prefs.edit().putString("saved_sources_v1", arr.toString()).apply()
    }

    fun loadSources(): List<PlaylistSource> {
        val raw = prefs.getString("saved_sources_v1", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val type = runCatching {
                    SourceType.valueOf(obj.optString("type", SourceType.M3U.name))
                }.getOrDefault(SourceType.M3U)
                PlaylistSource(
                    id = obj.optString("id", "src_$idx"),
                    title = obj.optString("title", "Kaynak ${idx + 1}"),
                    type = type,
                    rawUrlOrHost = obj.optString("rawUrlOrHost", ""),
                    username = obj.optString("username", ""),
                    password = obj.optString("password", ""),
                    macAddress = obj.optString("macAddress", "")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFavorites(favoriteIds: Set<String>) {
        prefs.edit().putStringSet("favorite_channels_v1", favoriteIds).apply()
    }

    fun loadFavorites(): Set<String> {
        return prefs.getStringSet("favorite_channels_v1", emptySet()) ?: emptySet()
    }

    fun saveLastChannelId(channelId: String?) {
        prefs.edit().putString("last_channel_id_v1", channelId).apply()
    }

    fun loadLastChannelId(): String? {
        return prefs.getString("last_channel_id_v1", null)
    }

    fun buildPlaylistUrl(source: PlaylistSource): String {
        val cleanHost = source.rawUrlOrHost.trim().removeSuffix("/")
        return when (source.type) {
            SourceType.M3U -> cleanHost
            SourceType.XTREAM -> {
                val user = URLEncoder.encode(source.username.trim(), "UTF-8")
                val pass = URLEncoder.encode(source.password.trim(), "UTF-8")
                "$cleanHost/get.php?username=$user&password=$pass&type=m3u_plus&output=ts"
            }
            SourceType.MAG -> {
                val mac = URLEncoder.encode(source.macAddress.trim().uppercase(), "UTF-8")
                if (cleanHost.contains("?")) {
                    "$cleanHost&mac=$mac&type=m3u"
                } else {
                    "$cleanHost/c/player_api.php?mac=$mac&type=m3u"
                }
            }
        }
    }

    fun parseM3uContent(
        content: String,
        favoriteIds: Set<String> = loadFavorites()
    ): List<TvChannel> {
        val channels = mutableListOf<TvChannel>()
        val lines = content.lines()

        var pendingName: String? = null
        var pendingGroup = "Genel"
        var pendingLogo: String? = null
        var channelNumber = 1

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val infoPart = line.substringAfter("#EXTINF:", "")
                val commaIndex = infoPart.lastIndexOf(',')
                pendingName = if (commaIndex >= 0) {
                    infoPart.substring(commaIndex + 1).trim().ifEmpty { "Kanal $channelNumber" }
                } else {
                    "Kanal $channelNumber"
                }

                val attrsPart = if (commaIndex >= 0) infoPart.substring(0, commaIndex) else infoPart
                pendingGroup = extractAttribute(attrsPart, "group-title")
                    ?.trim()
                    ?.ifEmpty { "Genel" }
                    ?: "Genel"

                pendingLogo = extractAttribute(attrsPart, "tvg-logo")
                    ?.trim()
                    ?.ifEmpty { null }
            } else if (!line.startsWith("#")) {
                val streamUrl = line
                if (streamUrl.startsWith("http://", ignoreCase = true) ||
                    streamUrl.startsWith("https://", ignoreCase = true) ||
                    streamUrl.startsWith("rtsp://", ignoreCase = true) ||
                    streamUrl.startsWith("rtp://", ignoreCase = true) ||
                    streamUrl.startsWith("udp://", ignoreCase = true)
                ) {
                    val name = pendingName ?: "Kanal $channelNumber"
                    val stableId = "${channelNumber}_${name}_${streamUrl.hashCode()}"
                    channels.add(
                        TvChannel(
                            id = stableId,
                            number = channelNumber,
                            name = name,
                            group = pendingGroup,
                            streamUrl = streamUrl,
                            logoUrl = pendingLogo,
                            isFavorite = favoriteIds.contains(stableId) || favoriteIds.contains(streamUrl)
                        )
                    )
                    channelNumber++
                    pendingName = null
                    pendingGroup = "Genel"
                    pendingLogo = null
                }
            }
        }

        return channels
    }

    private fun extractAttribute(source: String, key: String): String? {
        val regex = Regex("""$key\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
        val match = regex.find(source)
        if (match != null) return match.groupValues[1]

        val singleQuoteRegex = Regex("""$key\s*=\s*'([^']*)'""", RegexOption.IGNORE_CASE)
        return singleQuoteRegex.find(source)?.groupValues?.get(1)
    }
}
