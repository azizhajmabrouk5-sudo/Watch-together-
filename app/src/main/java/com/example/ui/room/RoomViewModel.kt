package com.example.ui.room

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SyncStageRepository
import com.example.model.ChatMessage
import com.example.model.ControlMode
import com.example.model.MediaUrlParser
import com.example.model.MessageType
import com.example.model.PlaybackState
import com.example.model.QueueItem
import com.example.model.RoomParticipant
import com.example.model.ScreenFrame
import com.example.model.SourceType
import com.example.model.UiState
import com.example.model.WatchRoom
import com.example.player.FloatingReaction
import com.example.screen.ScreenShareBus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

class RoomViewModel(
    private val repository: SyncStageRepository,
    val roomId: String,
    val currentUserId: String,
    val displayName: String,
    val photoUrl: String?
) : ViewModel() {

    val roomState: StateFlow<UiState<WatchRoom?>> = repository.observeRoom(roomId)
        .map<WatchRoom?, UiState<WatchRoom?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing room", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load room"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(roomId, currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing messages", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load chat"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val queueState: StateFlow<UiState<List<QueueItem>>> =
        repository.observeQueue(roomId, currentUserId)
            .map<List<QueueItem>, UiState<List<QueueItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing queue", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load queue"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val participantsState: StateFlow<UiState<List<RoomParticipant>>> =
        repository.observeParticipants(roomId, currentUserId)
            .map<List<RoomParticipant>, UiState<List<RoomParticipant>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing participants", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load participants"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val screenFrameState: StateFlow<ScreenFrame?> =
        repository.observeScreenFrame(roomId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing screen feed", firestoreError ?: error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    private val _expectedPositionMs = MutableStateFlow(0L)
    val expectedPositionMs: StateFlow<Long> = _expectedPositionMs.asStateFlow()

    private val _localPlayerPosMs = MutableStateFlow(0L)
    val localPlayerPosMs: StateFlow<Long> = _localPlayerPosMs.asStateFlow()

    private val _floatingReactions = MutableStateFlow<List<FloatingReaction>>(emptyList())
    val floatingReactions: StateFlow<List<FloatingReaction>> = _floatingReactions.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var lastSyncedMemberSet: Set<String> = emptySet()
    private var lastSeenReactionIds: Set<String> = emptySet()
    private var initializedReactions = false
    private var lastScrollWriteMs = 0L

    init {
        // 1. Live playback clock ticker + presence sync when members change
        viewModelScope.launch {
            roomState.collectLatest { state ->
                val room = (state as? UiState.Success)?.data ?: return@collectLatest
                val memberSet = room.memberUids.toSet()
                val sharing = ScreenShareBus.isSharing.value && ScreenShareBus.activeRoomId.value == roomId
                if (memberSet != lastSyncedMemberSet) {
                    lastSyncedMemberSet = memberSet
                    repository.syncParticipantPresence(
                        roomId = roomId,
                        displayName = displayName,
                        photoUrl = photoUrl,
                        sharingScreen = sharing,
                        memberUids = room.memberUids
                    )
                }

                val baseAnchorMs = System.currentTimeMillis()
                _expectedPositionMs.value = room.positionMs
                if (room.parsedPlaybackState == PlaybackState.PLAYING) {
                    while (isActive) {
                        val elapsed = System.currentTimeMillis() - baseAnchorMs
                        _expectedPositionMs.value =
                            (room.positionMs + (elapsed * room.playbackRate).toLong()).coerceAtLeast(0L)
                        delay(500L)
                    }
                }
            }
        }

        // 2. Spawn floating emoji reactions from incoming chat reactions
        viewModelScope.launch {
            messagesState.collect { state ->
                val list = (state as? UiState.Success)?.data ?: return@collect
                val reactionMsgs = list.filter { it.parsedType == MessageType.REACTION && !it.reactionEmoji.isNullOrBlank() }
                if (!initializedReactions) {
                    lastSeenReactionIds = reactionMsgs.map { it.id }.toSet()
                    initializedReactions = true
                    return@collect
                }
                val newOnes = reactionMsgs.filter { it.id !in lastSeenReactionIds }
                if (newOnes.isNotEmpty()) {
                    lastSeenReactionIds = reactionMsgs.map { it.id }.toSet()
                    newOnes.takeLast(5).forEach { msg ->
                        spawnFloatingReaction(msg.reactionEmoji!!)
                    }
                }
            }
        }

        // 3. Forward captured screen frames from MediaProjection foreground service to Firestore
        viewModelScope.launch {
            ScreenShareBus.frames
                .filter { it.roomId == roomId }
                .collect { frame ->
                    repository.publishScreenFrame(
                        roomId = roomId,
                        sharerName = displayName,
                        frameBase64 = frame.base64Jpeg,
                        width = frame.width,
                        height = frame.height,
                        sequence = frame.sequence,
                        active = true
                    )
                }
        }
    }

    private fun currentRoom(): WatchRoom? = (roomState.value as? UiState.Success)?.data

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun onLocalPositionTick(posMs: Long) {
        _localPlayerPosMs.value = posMs
    }

    fun onLocalPlaybackChanged(state: PlaybackState, posMs: Long) {
        val room = currentRoom() ?: return
        if (!room.canControl(currentUserId)) return
        viewModelScope.launch {
            repository.updatePlayback(roomId, state, posMs, room.playbackRate)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun togglePlayPause() {
        val room = currentRoom() ?: return
        if (!room.canControl(currentUserId)) {
            _statusBanner.value = "Only the host can control playback right now."
            return
        }
        val nextState = if (room.parsedPlaybackState == PlaybackState.PLAYING) {
            PlaybackState.PAUSED
        } else {
            PlaybackState.PLAYING
        }
        val pos = _localPlayerPosMs.value.takeIf { it > 0L } ?: _expectedPositionMs.value
        viewModelScope.launch {
            repository.updatePlayback(roomId, nextState, pos, room.playbackRate)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun seekBy(deltaMs: Long) {
        val room = currentRoom() ?: return
        if (!room.canControl(currentUserId)) return
        val current = _localPlayerPosMs.value.takeIf { it > 0L } ?: _expectedPositionMs.value
        val target = (current + deltaMs).coerceAtLeast(0L)
        viewModelScope.launch {
            repository.updatePlayback(roomId, room.parsedPlaybackState, target, room.playbackRate)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun cyclePlaybackRate() {
        val room = currentRoom() ?: return
        if (!room.canControl(currentUserId)) return
        val rates = listOf(1.0, 1.25, 1.5, 2.0, 0.75)
        val idx = rates.indexOfFirst { kotlin.math.abs(it - room.playbackRate) < 0.05 }
        val nextRate = rates[(idx + 1) % rates.size]
        val pos = _localPlayerPosMs.value.takeIf { it > 0L } ?: _expectedPositionMs.value
        viewModelScope.launch {
            repository.updatePlayback(roomId, room.parsedPlaybackState, pos, nextRate)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun resyncStage() {
        val room = currentRoom() ?: return
        _localPlayerPosMs.value = 0L
        _expectedPositionMs.value = room.positionMs
        _statusBanner.value = "Synced stage to ${MediaUrlParser.formatDuration(room.positionMs)}"
    }

    fun switchMediaSource(
        sourceType: SourceType,
        rawUrl: String,
        title: String
    ) {
        val room = currentRoom() ?: return
        if (!room.canControl(currentUserId)) {
            _statusBanner.value = "Only the host can change the stage source."
            return
        }
        val resolvedType = if (sourceType == SourceType.YOUTUBE && rawUrl.isNotBlank() && MediaUrlParser.extractYouTubeId(rawUrl) == null) {
            MediaUrlParser.inferSourceType(rawUrl)
        } else {
            sourceType
        }
        val resolvedUrl = when (resolvedType) {
            SourceType.SCREEN -> ""
            SourceType.YOUTUBE -> rawUrl.trim()
            SourceType.WEB -> MediaUrlParser.normalizeWebUrl(rawUrl)
            SourceType.VIDEO -> MediaUrlParser.normalizeWebUrl(rawUrl)
        }
        val cleanTitle = title.trim().ifBlank { resolvedType.label }.take(140)
        viewModelScope.launch {
            repository.updateStageSource(
                roomId = roomId,
                sourceType = resolvedType,
                sourceUrl = resolvedUrl,
                sourceTitle = cleanTitle,
                playbackState = PlaybackState.PLAYING,
                positionMs = 0L,
                screenSharingUid = if (resolvedType == SourceType.SCREEN) currentUserId else null
            ).onSuccess {
                repository.sendMessage(
                    roomId = roomId,
                    senderName = displayName,
                    senderPhotoUrl = photoUrl,
                    text = "$displayName switched stage to ${resolvedType.label}: $cleanTitle",
                    messageType = MessageType.SYSTEM,
                    memberUids = room.memberUids
                )
            }.onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun onWebUrlChanged(url: String, title: String) {
        val room = currentRoom() ?: return
        if (!room.canControl(currentUserId)) return
        if (url == room.sourceUrl) return
        viewModelScope.launch {
            repository.updateStageSource(
                roomId = roomId,
                sourceType = SourceType.WEB,
                sourceUrl = url,
                sourceTitle = title.ifBlank { "Web Co-Browse" },
                playbackState = PlaybackState.PAUSED,
                positionMs = 0L,
                screenSharingUid = null
            )
        }
    }

    fun onWebScrollChanged(scrollY: Long) {
        val room = currentRoom() ?: return
        if (!room.canControl(currentUserId)) return
        val now = System.currentTimeMillis()
        if (now - lastScrollWriteMs < 700L) return
        lastScrollWriteMs = now
        viewModelScope.launch {
            repository.updateWebScroll(roomId, scrollY)
        }
    }

    fun onScreenShareStarted() {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.updateStageSource(
                roomId = roomId,
                sourceType = SourceType.SCREEN,
                sourceUrl = "",
                sourceTitle = "$displayName's Screen",
                playbackState = PlaybackState.PLAYING,
                positionMs = 0L,
                screenSharingUid = currentUserId
            )
            repository.syncParticipantPresence(
                roomId = roomId,
                displayName = displayName,
                photoUrl = photoUrl,
                sharingScreen = true,
                memberUids = room.memberUids
            )
            repository.sendMessage(
                roomId = roomId,
                senderName = displayName,
                senderPhotoUrl = photoUrl,
                text = "$displayName started live screen sharing",
                messageType = MessageType.SYSTEM,
                memberUids = room.memberUids
            )
        }
    }

    fun onScreenShareStopped() {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.publishScreenFrame(
                roomId = roomId,
                sharerName = displayName,
                frameBase64 = "",
                width = 1,
                height = 1,
                sequence = 0L,
                active = false
            )
            repository.syncParticipantPresence(
                roomId = roomId,
                displayName = displayName,
                photoUrl = photoUrl,
                sharingScreen = false,
                memberUids = room.memberUids
            )
            repository.updateStageSource(
                roomId = roomId,
                sourceType = SourceType.YOUTUBE,
                sourceUrl = "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
                sourceTitle = "Big Buck Bunny",
                playbackState = PlaybackState.PAUSED,
                positionMs = 0L,
                screenSharingUid = null
            )
        }
    }

    fun sendChatMessage(text: String) {
        val room = currentRoom() ?: return
        val clean = text.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.sendMessage(
                roomId = roomId,
                senderName = displayName,
                senderPhotoUrl = photoUrl,
                text = clean,
                messageType = MessageType.TEXT,
                memberUids = room.memberUids
            ).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun sendReaction(emoji: String) {
        val room = currentRoom() ?: return
        spawnFloatingReaction(emoji)
        viewModelScope.launch {
            repository.sendMessage(
                roomId = roomId,
                senderName = displayName,
                senderPhotoUrl = photoUrl,
                text = emoji,
                messageType = MessageType.REACTION,
                reactionEmoji = emoji,
                memberUids = room.memberUids
            )
        }
    }

    private fun spawnFloatingReaction(emoji: String) {
        val reaction = FloatingReaction(
            id = System.nanoTime(),
            emoji = emoji,
            offsetXFraction = Random.nextFloat()
        )
        _floatingReactions.value = (_floatingReactions.value + reaction).takeLast(14)
        viewModelScope.launch {
            delay(2100L)
            _floatingReactions.value = _floatingReactions.value.filterNot { it.id == reaction.id }
        }
    }

    fun addQueueItem(sourceType: SourceType, rawUrl: String, title: String) {
        val room = currentRoom() ?: return
        if (sourceType == SourceType.SCREEN) return
        val resolvedType = if (sourceType == SourceType.YOUTUBE && MediaUrlParser.extractYouTubeId(rawUrl) == null) {
            MediaUrlParser.inferSourceType(rawUrl)
        } else {
            sourceType
        }
        val cleanUrl = if (resolvedType == SourceType.YOUTUBE) rawUrl.trim() else MediaUrlParser.normalizeWebUrl(rawUrl)
        val thumb = if (resolvedType == SourceType.YOUTUBE) MediaUrlParser.youtubeThumbnailFor(cleanUrl) else null
        val currentQueue = (queueState.value as? UiState.Success)?.data.orEmpty()
        val nextIndex = (currentQueue.maxOfOrNull { it.orderIndex } ?: 0L) + 1L

        viewModelScope.launch {
            repository.addToQueue(
                roomId = roomId,
                addedByName = displayName,
                title = title.ifBlank { cleanUrl.take(60) },
                sourceType = resolvedType,
                sourceUrl = cleanUrl,
                thumbnailUrl = thumb,
                orderIndex = nextIndex,
                memberUids = room.memberUids
            ).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun playQueueItem(item: QueueItem) {
        switchMediaSource(
            sourceType = item.parsedSourceType,
            rawUrl = item.sourceUrl,
            title = item.title
        )
    }

    fun removeQueueItem(queueItemId: String) {
        viewModelScope.launch {
            repository.removeFromQueue(roomId, queueItemId)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun setControlMode(mode: ControlMode) {
        val room = currentRoom() ?: return
        if (room.hostId != currentUserId) return
        viewModelScope.launch {
            repository.updateControlMode(roomId, mode)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun leaveOrEndRoom(onDone: () -> Unit) {
        val room = currentRoom()
        viewModelScope.launch {
            if (room != null) {
                if (room.hostId == currentUserId) {
                    repository.endRoom(roomId)
                } else {
                    repository.leaveRoom(roomId, room.hostId, displayName)
                }
            }
            onDone()
        }
    }

    private companion object {
        const val TAG = "RoomViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
