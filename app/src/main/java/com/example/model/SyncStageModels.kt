package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.net.URLEncoder

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SourceType(val wireValue: String, val label: String) {
    YOUTUBE("youtube", "YouTube"),
    WEB("web", "Web Co-Browse"),
    VIDEO("video", "Video URL"),
    SCREEN("screen", "Screen Share");

    companion object {
        fun fromRaw(raw: String?): SourceType =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: YOUTUBE
    }
}

enum class PlaybackState(val wireValue: String) {
    PLAYING("playing"),
    PAUSED("paused"),
    BUFFERING("buffering");

    companion object {
        fun fromRaw(raw: String?): PlaybackState =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PAUSED
    }
}

enum class ControlMode(val wireValue: String, val label: String) {
    HOST_ONLY("host_only", "Host Controls"),
    EVERYONE("everyone", "Everyone Controls");

    companion object {
        fun fromRaw(raw: String?): ControlMode =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: HOST_ONLY
    }
}

enum class RoomStatus(val wireValue: String) {
    ACTIVE("active"),
    ENDED("ended");

    companion object {
        fun fromRaw(raw: String?): RoomStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class MessageType(val wireValue: String) {
    TEXT("text"),
    SYSTEM("system"),
    REACTION("reaction");

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: TEXT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchRoom(
    @DocumentId val id: String = "",
    val title: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val sourceType: String = SourceType.YOUTUBE.wireValue,
    val sourceUrl: String = "",
    val sourceTitle: String = "",
    val playbackState: String = PlaybackState.PAUSED.wireValue,
    val positionMs: Long = 0L,
    val playbackRate: Double = 1.0,
    val webScrollY: Long = 0L,
    val controlMode: String = ControlMode.HOST_ONLY.wireValue,
    val status: String = RoomStatus.ACTIVE.wireValue,
    val screenSharingUid: String? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedSourceType: SourceType get() = SourceType.fromRaw(sourceType)
    val parsedPlaybackState: PlaybackState get() = PlaybackState.fromRaw(playbackState)
    val parsedControlMode: ControlMode get() = ControlMode.fromRaw(controlMode)
    val parsedStatus: RoomStatus get() = RoomStatus.fromRaw(status)

    fun canControl(uid: String): Boolean {
        if (parsedStatus == RoomStatus.ENDED) return false
        return uid == hostId || (parsedControlMode == ControlMode.EVERYONE && uid in memberUids)
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String? = null,
    val text: String = "",
    val messageType: String = MessageType.TEXT.wireValue,
    val reactionEmoji: String? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedType: MessageType get() = MessageType.fromRaw(messageType)
}

@Keep
@IgnoreExtraProperties
data class QueueItem(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val addedByUid: String = "",
    val addedByName: String = "",
    val title: String = "",
    val sourceType: String = SourceType.YOUTUBE.wireValue,
    val sourceUrl: String = "",
    val thumbnailUrl: String? = null,
    val orderIndex: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedSourceType: SourceType get() = SourceType.fromRaw(sourceType)
}

@Keep
@IgnoreExtraProperties
data class RoomParticipant(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val sharingScreen: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScreenFrame(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val sharerId: String = "",
    val sharerName: String = "",
    val frameBase64: String = "",
    val frameWidth: Long = 1L,
    val frameHeight: Long = 1L,
    val sequence: Long = 0L,
    val active: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedMediaItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val sourceType: String = SourceType.YOUTUBE.wireValue,
    val sourceUrl: String = "",
    val thumbnailUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedSourceType: SourceType get() = SourceType.fromRaw(sourceType)
}

data class MediaPreset(
    val title: String,
    val subtitle: String,
    val sourceType: SourceType,
    val sourceUrl: String,
    val thumbnailUrl: String? = null
)

object MediaUrlParser {
    private val youtubeRegex = Regex(
        """(?:youtube\.com/(?:watch\?v=|embed/|shorts/|live/)|youtu\.be/)([a-zA-Z0-9_-]{11})"""
    )
    private val bareYoutubeIdRegex = Regex("""^[a-zA-Z0-9_-]{11}$""")

    val curatedPresets: List<MediaPreset> = listOf(
        MediaPreset(
            title = "Big Buck Bunny (4K Blender Open Movie)",
            subtitle = "YouTube Cinema Classic",
            sourceType = SourceType.YOUTUBE,
            sourceUrl = "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
            thumbnailUrl = "https://img.youtube.com/vi/aqz-KE-bpKQ/hqdefault.jpg"
        ),
        MediaPreset(
            title = "Internet Archive — Free Feature Films",
            subtitle = "Watch Full Movies on Web Stage",
            sourceType = SourceType.WEB,
            sourceUrl = "https://archive.org/details/feature_films",
            thumbnailUrl = null
        ),
        MediaPreset(
            title = "Tubi — Free Movies & TV",
            subtitle = "Web Movie Theater",
            sourceType = SourceType.WEB,
            sourceUrl = "https://tubitv.com",
            thumbnailUrl = null
        ),
        MediaPreset(
            title = "Pluto TV — Free Live & Movies",
            subtitle = "Web Streaming Site",
            sourceType = SourceType.WEB,
            sourceUrl = "https://pluto.tv",
            thumbnailUrl = null
        ),
        MediaPreset(
            title = "Sintel - Open Fantasy Short Film",
            subtitle = "Direct MP4 Sync Stream",
            sourceType = SourceType.VIDEO,
            sourceUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            thumbnailUrl = null
        ),
        MediaPreset(
            title = "YouTube Mobile Site",
            subtitle = "Browse YouTube Together",
            sourceType = SourceType.WEB,
            sourceUrl = "https://m.youtube.com",
            thumbnailUrl = null
        )
    )

    fun extractYouTubeId(input: String): String? {
        val trimmed = input.trim()
        if (bareYoutubeIdRegex.matches(trimmed)) return trimmed
        return youtubeRegex.find(trimmed)?.groupValues?.getOrNull(1)
    }

    fun youtubeThumbnailFor(urlOrId: String): String? {
        val id = extractYouTubeId(urlOrId) ?: return null
        return "https://img.youtube.com/vi/$id/hqdefault.jpg"
    }

    fun normalizeWebUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "https://m.youtube.com"
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        val looksLikeHost = !trimmed.contains(" ") &&
            (trimmed.contains(".") || trimmed.startsWith("localhost", ignoreCase = true))
        return if (looksLikeHost) {
            "https://$trimmed"
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            "https://www.google.com/search?q=$encoded"
        }
    }

    fun inferSourceType(input: String): SourceType {
        val trimmed = input.trim().lowercase()
        if (extractYouTubeId(input) != null && !trimmed.startsWith("https://m.youtube.com") && !trimmed.endsWith("youtube.com")) {
            return SourceType.YOUTUBE
        }
        if (trimmed.endsWith(".mp4") || trimmed.endsWith(".webm") || trimmed.endsWith(".m3u8") ||
            trimmed.contains(".mp4?") || trimmed.contains(".m3u8?")
        ) {
            return SourceType.VIDEO
        }
        return SourceType.WEB
    }

    fun extractInviteCode(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val linkRegex = Regex("""(?:/join/|watchtogether://join/|[?&](?:code|room)=)([A-Za-z0-9]{4,32})""", RegexOption.IGNORE_CASE)
        linkRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.uppercase() }
        val bareRegex = Regex("""^[A-Za-z0-9]{4,32}$""")
        if (bareRegex.matches(trimmed)) return trimmed.uppercase()
        return null
    }

    fun buildInviteLink(roomId: String): String =
        "https://watchtogether.app/join/${roomId.trim().uppercase()}"

    fun buildDeepLink(roomId: String): String =
        "watchtogether://join/${roomId.trim().uppercase()}"

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }
}
