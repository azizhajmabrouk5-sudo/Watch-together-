package com.example.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SyncStageRepository
import com.example.model.ControlMode
import com.example.model.MediaPreset
import com.example.model.MediaUrlParser
import com.example.model.SavedMediaItem
import com.example.model.SourceType
import com.example.model.UiState
import com.example.model.WatchRoom
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeActionState(
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class HomeViewModel(
    private val repository: SyncStageRepository,
    private val currentUserId: String,
    private val displayName: String,
    private val photoUrl: String?,
    private val pendingGuestItems: List<MediaPreset> = emptyList()
) : ViewModel() {

    val roomsState: StateFlow<UiState<List<WatchRoom>>> = repository.observeUserRooms(currentUserId)
        .map<List<WatchRoom>, UiState<List<WatchRoom>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing watch rooms", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load watch rooms"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val savedMediaState: StateFlow<UiState<List<SavedMediaItem>>> = repository.observeSavedMedia(currentUserId)
        .map<List<SavedMediaItem>, UiState<List<SavedMediaItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing saved media", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load saved media"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _actionState = MutableStateFlow(HomeActionState())
    val actionState: StateFlow<HomeActionState> = _actionState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(displayName, photoUrl)
            if (pendingGuestItems.isNotEmpty()) {
                repository.importGuestMedia(pendingGuestItems).onSuccess { count ->
                    if (count > 0) {
                        _actionState.value = _actionState.value.copy(
                            infoMessage = "Kept $count video/site item(s) from Guest Mode in your account!"
                        )
                    }
                }
            }
        }
    }

    fun clearMessages() {
        _actionState.value = _actionState.value.copy(errorMessage = null, infoMessage = null)
    }

    fun removeSavedMedia(itemId: String) {
        viewModelScope.launch {
            repository.removeSavedMedia(itemId)
        }
    }

    fun createRoom(
        title: String,
        sourceType: SourceType,
        rawUrl: String,
        sourceTitle: String,
        controlMode: ControlMode,
        onRoomCreated: (String) -> Unit
    ) {
        if (_actionState.value.isBusy) return
        _actionState.value = HomeActionState(isBusy = true)

        val resolvedType = if (sourceType == SourceType.SCREEN) {
            SourceType.SCREEN
        } else if (rawUrl.isNotBlank() && sourceType == SourceType.YOUTUBE && MediaUrlParser.extractYouTubeId(rawUrl) == null) {
            MediaUrlParser.inferSourceType(rawUrl)
        } else {
            sourceType
        }

        val resolvedUrl = when (resolvedType) {
            SourceType.SCREEN -> ""
            SourceType.YOUTUBE -> rawUrl.trim().ifBlank { "https://www.youtube.com/watch?v=aqz-KE-bpKQ" }
            SourceType.WEB -> MediaUrlParser.normalizeWebUrl(rawUrl.ifBlank { "https://m.youtube.com" })
            SourceType.VIDEO -> MediaUrlParser.normalizeWebUrl(
                rawUrl.ifBlank { "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4" }
            )
        }

        viewModelScope.launch {
            val result = repository.createRoom(
                title = title,
                hostName = displayName,
                hostPhotoUrl = photoUrl,
                sourceType = resolvedType,
                sourceUrl = resolvedUrl,
                sourceTitle = sourceTitle,
                controlMode = controlMode
            )
            result.onSuccess { roomId ->
                _actionState.value = HomeActionState(isBusy = false)
                onRoomCreated(roomId)
            }.onFailure { err ->
                _actionState.value = HomeActionState(
                    isBusy = false,
                    errorMessage = err.localizedMessage ?: "Failed to create room"
                )
            }
        }
    }

    fun joinRoom(codeOrLink: String, onJoined: (String) -> Unit) {
        if (_actionState.value.isBusy) return
        val normalized = MediaUrlParser.extractInviteCode(codeOrLink)
        if (normalized == null) {
            _actionState.value = HomeActionState(errorMessage = "Enter a valid private party link or invite code.")
            return
        }
        _actionState.value = HomeActionState(isBusy = true)
        viewModelScope.launch {
            val result = repository.joinRoomByCode(normalized, displayName, photoUrl)
            result.onSuccess { room ->
                _actionState.value = HomeActionState(isBusy = false)
                onJoined(room.id.ifBlank { normalized })
            }.onFailure { err ->
                _actionState.value = HomeActionState(
                    isBusy = false,
                    errorMessage = err.localizedMessage ?: "Could not join room $normalized"
                )
            }
        }
    }

    private companion object {
        const val TAG = "HomeViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
