package com.example.ui.room

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.model.ChatMessage
import com.example.model.ControlMode
import com.example.model.MediaUrlParser
import com.example.model.MessageType
import com.example.model.PlaybackState
import com.example.model.QueueItem
import com.example.model.RoomParticipant
import com.example.model.RoomStatus
import com.example.model.SourceType
import com.example.model.UiState
import com.example.model.WatchRoom
import com.example.player.StageMediaHost
import com.example.screen.ScreenShareBus
import com.example.screen.ScreenShareService
import kotlinx.coroutines.launch

@Composable
fun RoomScreen(
    viewModel: RoomViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val queueState by viewModel.queueState.collectAsStateWithLifecycle()
    val participantsState by viewModel.participantsState.collectAsStateWithLifecycle()
    val screenFrame by viewModel.screenFrameState.collectAsStateWithLifecycle()
    val expectedPosMs by viewModel.expectedPositionMs.collectAsStateWithLifecycle()
    val localPosMs by viewModel.localPlayerPosMs.collectAsStateWithLifecycle()
    val floatingReactions by viewModel.floatingReactions.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val isSharingGlobally by ScreenShareBus.isSharing.collectAsStateWithLifecycle()
    val sharingRoomId by ScreenShareBus.activeRoomId.collectAsStateWithLifecycle()
    val isLocalScreenSharing = isSharingGlobally && sharingRoomId == viewModel.roomId

    var selectedTab by remember { mutableIntStateOf(0) }
    var showChangeSourceDialog by remember { mutableStateOf(false) }
    var showAddQueueDialog by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val intent = ScreenShareService.startIntent(
                context = context,
                roomId = viewModel.roomId,
                resultCode = result.resultCode,
                data = result.data!!
            )
            ContextCompat.startForegroundService(context, intent)
            viewModel.onScreenShareStarted()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Screen capture permission was not granted.")
            }
        }
    }

    val startScreenCapture: () -> Unit = {
        val manager = context.getSystemService(MediaProjectionManager::class.java)
        if (manager != null) {
            projectionLauncher.launch(manager.createScreenCaptureIntent())
        } else {
            scope.launch { snackbarHostState.showSnackbar("Screen capture unavailable on this device.") }
        }
    }

    val stopScreenCapture: () -> Unit = {
        context.startService(ScreenShareService.stopIntent(context))
        viewModel.onScreenShareStopped()
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            val room = (roomState as? UiState.Success)?.data
            RoomTopBar(
                roomId = viewModel.roomId,
                room = room,
                onBack = onNavigateBack,
                onCopyCode = {
                    copyInviteCode(context, viewModel.roomId)
                    scope.launch { snackbarHostState.showSnackbar("Copied invite code ${viewModel.roomId}") }
                },
                onShareInvite = { shareInvite(context, viewModel.roomId, room?.title ?: "Watch Party") }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val state = roomState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                    }
                }

                is UiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onNavigateBack) { Text("Back to Lobby") }
                    }
                }

                is UiState.Success -> {
                    val room = state.data
                    if (room == null || room.parsedStatus == RoomStatus.ENDED) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (room == null) "This watch room no longer exists." else "This watch party has ended.",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = onNavigateBack) { Text("Return to Lobby") }
                        }
                    } else {
                        val canControl = room.canControl(viewModel.currentUserId)

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val isWideTheater = maxWidth >= 720.dp
                            if (isWideTheater) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Column(
                                        modifier = Modifier
                                            .weight(0.6f)
                                            .fillMaxHeight()
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        StageMediaHost(
                                            room = room,
                                            expectedPositionMs = expectedPosMs,
                                            canControl = canControl,
                                            isLocalScreenSharing = isLocalScreenSharing,
                                            screenFrame = screenFrame,
                                            floatingReactions = floatingReactions,
                                            onLocalPlaybackChanged = viewModel::onLocalPlaybackChanged,
                                            onLocalPositionTick = viewModel::onLocalPositionTick,
                                            onWebUrlChanged = viewModel::onWebUrlChanged,
                                            onWebScrollChanged = viewModel::onWebScrollChanged,
                                            onSwitchToWebFallback = { url ->
                                                viewModel.switchMediaSource(SourceType.WEB, url, room.sourceTitle)
                                            },
                                            onStartScreenShare = startScreenCapture,
                                            onStopScreenShare = stopScreenCapture
                                        )
                                        StageControlStrip(
                                            room = room,
                                            canControl = canControl,
                                            displayPosMs = localPosMs.takeIf { it > 0L } ?: expectedPosMs,
                                            onTogglePlay = viewModel::togglePlayPause,
                                            onRewind = { viewModel.seekBy(-10_000L) },
                                            onForward = { viewModel.seekBy(10_000L) },
                                            onCycleSpeed = viewModel::cyclePlaybackRate,
                                            onResync = viewModel::resyncStage,
                                            onSwitchSource = { showChangeSourceDialog = true },
                                            onReaction = viewModel::sendReaction
                                        )
                                    }

                                    Column(
                                        modifier = Modifier
                                            .weight(0.4f)
                                            .fillMaxHeight()
                                            .background(MaterialTheme.colorScheme.surface)
                                    ) {
                                        RoomTabsWorkspace(
                                            selectedTab = selectedTab,
                                            onSelectTab = { selectedTab = it },
                                            room = room,
                                            currentUserId = viewModel.currentUserId,
                                            messagesState = messagesState,
                                            queueState = queueState,
                                            participantsState = participantsState,
                                            onSendChat = viewModel::sendChatMessage,
                                            onOpenAddQueue = { showAddQueueDialog = true },
                                            onPlayQueueItem = viewModel::playQueueItem,
                                            onRemoveQueueItem = viewModel::removeQueueItem,
                                            onChangeControlMode = viewModel::setControlMode,
                                            onCopyCode = {
                                                copyInviteCode(context, viewModel.roomId)
                                                scope.launch { snackbarHostState.showSnackbar("Copied invite code ${viewModel.roomId}") }
                                            },
                                            onShareInvite = { shareInvite(context, viewModel.roomId, room.title) },
                                            onLeaveOrEnd = { showLeaveDialog = true },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    StageMediaHost(
                                        room = room,
                                        expectedPositionMs = expectedPosMs,
                                        canControl = canControl,
                                        isLocalScreenSharing = isLocalScreenSharing,
                                        screenFrame = screenFrame,
                                        floatingReactions = floatingReactions,
                                        onLocalPlaybackChanged = viewModel::onLocalPlaybackChanged,
                                        onLocalPositionTick = viewModel::onLocalPositionTick,
                                        onWebUrlChanged = viewModel::onWebUrlChanged,
                                        onWebScrollChanged = viewModel::onWebScrollChanged,
                                        onSwitchToWebFallback = { url ->
                                            viewModel.switchMediaSource(SourceType.WEB, url, room.sourceTitle)
                                        },
                                        onStartScreenShare = startScreenCapture,
                                        onStopScreenShare = stopScreenCapture
                                    )
                                    StageControlStrip(
                                        room = room,
                                        canControl = canControl,
                                        displayPosMs = localPosMs.takeIf { it > 0L } ?: expectedPosMs,
                                        onTogglePlay = viewModel::togglePlayPause,
                                        onRewind = { viewModel.seekBy(-10_000L) },
                                        onForward = { viewModel.seekBy(10_000L) },
                                        onCycleSpeed = viewModel::cyclePlaybackRate,
                                        onResync = viewModel::resyncStage,
                                        onSwitchSource = { showChangeSourceDialog = true },
                                        onReaction = viewModel::sendReaction
                                    )
                                    RoomTabsWorkspace(
                                        selectedTab = selectedTab,
                                        onSelectTab = { selectedTab = it },
                                        room = room,
                                        currentUserId = viewModel.currentUserId,
                                        messagesState = messagesState,
                                        queueState = queueState,
                                        participantsState = participantsState,
                                        onSendChat = viewModel::sendChatMessage,
                                        onOpenAddQueue = { showAddQueueDialog = true },
                                        onPlayQueueItem = viewModel::playQueueItem,
                                        onRemoveQueueItem = viewModel::removeQueueItem,
                                        onChangeControlMode = viewModel::setControlMode,
                                        onCopyCode = {
                                            copyInviteCode(context, viewModel.roomId)
                                            scope.launch { snackbarHostState.showSnackbar("Copied invite code ${viewModel.roomId}") }
                                        },
                                        onShareInvite = { shareInvite(context, viewModel.roomId, room.title) },
                                        onLeaveOrEnd = { showLeaveDialog = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                    )
                                }
                            }
                        }

                        if (showChangeSourceDialog) {
                            ChangeStageSourceDialog(
                                currentSourceType = room.parsedSourceType,
                                currentUrl = room.sourceUrl,
                                onDismiss = { showChangeSourceDialog = false },
                                onApply = { type, url, title ->
                                    showChangeSourceDialog = false
                                    if (type == SourceType.SCREEN) {
                                        startScreenCapture()
                                    } else {
                                        if (isLocalScreenSharing) {
                                            context.startService(ScreenShareService.stopIntent(context))
                                        }
                                        viewModel.switchMediaSource(type, url, title)
                                    }
                                }
                            )
                        }

                        if (showAddQueueDialog) {
                            AddQueueItemDialog(
                                onDismiss = { showAddQueueDialog = false },
                                onAdd = { type, url, title ->
                                    showAddQueueDialog = false
                                    viewModel.addQueueItem(type, url, title)
                                }
                            )
                        }

                        if (showLeaveDialog) {
                            val isHost = room.hostId == viewModel.currentUserId
                            AlertDialog(
                                onDismissRequest = { showLeaveDialog = false },
                                title = { Text(if (isHost) "End Watch Party?" else "Leave Watch Room?") },
                                text = {
                                    Text(
                                        if (isHost) "Ending the room closes the stage for all participants."
                                        else "You can rejoin later with invite code ${room.id}."
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            showLeaveDialog = false
                                            if (isLocalScreenSharing) {
                                                context.startService(ScreenShareService.stopIntent(context))
                                            }
                                            viewModel.leaveOrEndRoom(onNavigateBack)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Text(if (isHost) "End Room" else "Leave")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showLeaveDialog = false }) { Text("Cancel") }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomTopBar(
    roomId: String,
    room: WatchRoom?,
    onBack: () -> Unit,
    onCopyCode: () -> Unit,
    onShareInvite: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("room_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to lobby")
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room?.title ?: "Watch Room",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(
                                if (room?.parsedPlaybackState == PlaybackState.PLAYING) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.tertiary,
                                CircleShape
                            )
                    )
                    Text(
                        text = room?.let { "${it.parsedSourceType.label} • ${it.memberUids.size} watching" }
                            ?: "Connecting...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCopyCode)
                    .testTag("copy_room_code_chip")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = roomId,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy invite code",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            IconButton(
                onClick = onShareInvite,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("share_room_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = "Share room invite")
            }
        }
    }
}

@Composable
private fun StageControlStrip(
    room: WatchRoom,
    canControl: Boolean,
    displayPosMs: Long,
    onTogglePlay: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onCycleSpeed: () -> Unit,
    onResync: () -> Unit,
    onSwitchSource: () -> Unit,
    onReaction: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (room.parsedSourceType != SourceType.SCREEN) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onRewind,
                            enabled = canControl,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Filled.FastRewind, contentDescription = "Rewind 10s", modifier = Modifier.size(20.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (canControl) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(enabled = canControl, onClick = onTogglePlay)
                                .testTag("stage_play_pause_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (room.parsedPlaybackState == PlaybackState.PLAYING) {
                                        Icons.Filled.Pause
                                    } else {
                                        Icons.Filled.PlayArrow
                                    },
                                    contentDescription = "Play or pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onForward,
                            enabled = canControl,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Filled.FastForward, contentDescription = "Forward 10s", modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = MediaUrlParser.formatDuration(displayPosMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                } else {
                    Text(
                        text = room.sourceTitle.ifBlank { room.parsedSourceType.label },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (room.parsedSourceType != SourceType.SCREEN) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = canControl, onClick = onCycleSpeed)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${room.playbackRate}x", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    IconButton(
                        onClick = onResync,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("resync_button")
                    ) {
                        Icon(
                            Icons.Filled.Sync,
                            contentDescription = "Resync playback",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    if (canControl) {
                        OutlinedButton(
                            onClick = onSwitchSource,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("switch_stage_source_button")
                        ) {
                            Text("Stage", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Quick live reaction strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                items(listOf("❤️", "🔥", "😂", "😮", "👏", "🍿")) { emoji ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onReaction(emoji) }
                            .testTag("reaction_$emoji")
                    ) {
                        Text(
                            text = emoji,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomTabsWorkspace(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    room: WatchRoom,
    currentUserId: String,
    messagesState: UiState<List<ChatMessage>>,
    queueState: UiState<List<QueueItem>>,
    participantsState: UiState<List<RoomParticipant>>,
    onSendChat: (String) -> Unit,
    onOpenAddQueue: () -> Unit,
    onPlayQueueItem: (QueueItem) -> Unit,
    onRemoveQueueItem: (String) -> Unit,
    onChangeControlMode: (ControlMode) -> Unit,
    onCopyCode: () -> Unit,
    onShareInvite: () -> Unit,
    onLeaveOrEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                text = { Text("Chat", style = MaterialTheme.typography.labelLarge) },
                icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                text = { Text("Queue", style = MaterialTheme.typography.labelLarge) },
                icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { onSelectTab(2) },
                text = { Text("Friends (${room.memberUids.size})", style = MaterialTheme.typography.labelLarge) },
                icon = { Icon(Icons.Filled.Group, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        when (selectedTab) {
            0 -> ChatTabContent(
                messagesState = messagesState,
                currentUserId = currentUserId,
                onSendChat = onSendChat,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            1 -> QueueTabContent(
                queueState = queueState,
                canControl = room.canControl(currentUserId),
                currentUserId = currentUserId,
                hostId = room.hostId,
                onOpenAddQueue = onOpenAddQueue,
                onPlayQueueItem = onPlayQueueItem,
                onRemoveQueueItem = onRemoveQueueItem,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            2 -> FriendsTabContent(
                room = room,
                currentUserId = currentUserId,
                participantsState = participantsState,
                onChangeControlMode = onChangeControlMode,
                onCopyCode = onCopyCode,
                onShareInvite = onShareInvite,
                onLeaveOrEnd = onLeaveOrEnd,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
private fun ChatTabContent(
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    onSendChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val messages = (messagesState as? UiState.Success)?.data
        ?.filter { it.parsedType != MessageType.REACTION }
        .orEmpty()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .imePadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                    )
                }
                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        Text(
                            text = "Say hello to your watch party!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                ChatMessageRow(
                                    message = msg,
                                    isMe = msg.senderId == currentUserId
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(500) },
                    placeholder = { Text("Message friends...") },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draft.isNotBlank()) {
                                onSendChat(draft)
                                draft = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                Surface(
                    shape = CircleShape,
                    color = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = draft.isNotBlank()) {
                            onSendChat(draft)
                            draft = ""
                        }
                        .testTag("send_chat_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = if (draft.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageRow(
    message: ChatMessage,
    isMe: Boolean
) {
    if (message.parsedType == MessageType.SYSTEM) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMe) {
            if (!message.senderPhotoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = message.senderPhotoUrl,
                    contentDescription = message.senderName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = message.senderName.firstOrNull()?.uppercase() ?: "F",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMe) 16.dp else 4.dp,
                bottomEnd = if (isMe) 4.dp else 16.dp
            ),
            color = if (isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!isMe) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isMe) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun QueueTabContent(
    queueState: UiState<List<QueueItem>>,
    canControl: Boolean,
    currentUserId: String,
    hostId: String,
    onOpenAddQueue: () -> Unit,
    onPlayQueueItem: (QueueItem) -> Unit,
    onRemoveQueueItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onOpenAddQueue,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_to_queue_button")
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add YouTube, Video, or Site to Queue")
        }

        when (queueState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Text(queueState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                if (queueState.data.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Queue is empty. Add videos or websites to watch next!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(queueState.data, key = { it.id }) { item ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 64.dp, height = 46.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!item.thumbnailUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = item.thumbnailUrl,
                                                contentDescription = item.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = when (item.parsedSourceType) {
                                                    SourceType.YOUTUBE -> Icons.Filled.SmartDisplay
                                                    SourceType.WEB -> Icons.Filled.Public
                                                    else -> Icons.Filled.Movie
                                                },
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }

                                    Spacer(Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.parsedSourceType.label} • Added by ${item.addedByName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (canControl) {
                                        IconButton(onClick = { onPlayQueueItem(item) }) {
                                            Icon(
                                                Icons.Filled.PlayArrow,
                                                contentDescription = "Play now",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    if (item.addedByUid == currentUserId || hostId == currentUserId) {
                                        IconButton(onClick = { onRemoveQueueItem(item.id) }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Remove from queue",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendsTabContent(
    room: WatchRoom,
    currentUserId: String,
    participantsState: UiState<List<RoomParticipant>>,
    onChangeControlMode: (ControlMode) -> Unit,
    onCopyCode: () -> Unit,
    onShareInvite: () -> Unit,
    onLeaveOrEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isHost = room.hostId == currentUserId

    LazyColumn(
        modifier = modifier.navigationBarsPadding(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Private Party Invite (Link or Code)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = MediaUrlParser.buildInviteLink(room.id),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = room.id,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onCopyCode) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy Link")
                            }
                            Button(onClick = onShareInvite) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }
        }

        if (isHost) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Stage Control Permissions", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ControlMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = room.parsedControlMode == mode,
                                    onClick = { onChangeControlMode(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("In This Room (${room.memberUids.size})", style = MaterialTheme.typography.titleSmall)
        }

        when (participantsState) {
            is UiState.Loading -> {
                item { CircularProgressIndicator() }
            }
            is UiState.Error -> {
                item { Text(participantsState.message, color = MaterialTheme.colorScheme.error) }
            }
            is UiState.Success -> {
                items(participantsState.data, key = { it.id }) { person ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            if (!person.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = person.photoUrl,
                                    contentDescription = person.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = person.displayName.firstOrNull()?.uppercase() ?: "F",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = person.displayName + if (person.userId == currentUserId) " (You)" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = buildString {
                                        append(if (person.userId == room.hostId) "Room Host" else "Viewer")
                                        if (person.sharingScreen) append(" • Sharing Screen")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (person.sharingScreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onLeaveOrEnd,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("leave_or_end_room_button")
            ) {
                Text(if (isHost) "End Watch Party" else "Leave Room")
            }
        }
    }
}

@Composable
private fun ChangeStageSourceDialog(
    currentSourceType: SourceType,
    currentUrl: String,
    onDismiss: () -> Unit,
    onApply: (SourceType, String, String) -> Unit
) {
    var selectedType by remember { mutableStateOf(currentSourceType) }
    var urlInput by remember { mutableStateOf(currentUrl) }
    var titleInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Switch Stage Media") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SourceType.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedType == mode,
                            onClick = {
                                selectedType = mode
                                if (mode == SourceType.WEB && urlInput.isBlank()) {
                                    urlInput = "https://m.youtube.com"
                                }
                            },
                            label = {
                                Text(
                                    when (mode) {
                                        SourceType.YOUTUBE -> "YT"
                                        SourceType.WEB -> "Web"
                                        SourceType.VIDEO -> "MP4"
                                        SourceType.SCREEN -> "Screen"
                                    }
                                )
                            }
                        )
                    }
                }

                if (selectedType != SourceType.SCREEN) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it.take(500) },
                        label = { Text("YouTube, Video, or Website URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it.take(120) },
                        label = { Text("Title (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Curated Quick Picks:", style = MaterialTheme.typography.labelMedium)
                    MediaUrlParser.curatedPresets.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedType = preset.sourceType
                                    urlInput = preset.sourceUrl
                                    titleInput = preset.title
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = preset.sourceType.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Tap Apply to share your Android screen live with everyone in this room.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedType, urlInput, titleInput) },
                enabled = selectedType == SourceType.SCREEN || urlInput.isNotBlank()
            ) {
                Text(if (selectedType == SourceType.SCREEN) "Share Screen" else "Load on Stage")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddQueueItemDialog(
    onDismiss: () -> Unit,
    onAdd: (SourceType, String, String) -> Unit
) {
    var selectedType by remember { mutableStateOf(SourceType.YOUTUBE) }
    var urlInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to Shared Queue") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(SourceType.YOUTUBE, SourceType.WEB, SourceType.VIDEO).forEach { mode ->
                        FilterChip(
                            selected = selectedType == mode,
                            onClick = { selectedType = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it.take(500) },
                    label = { Text("Paste URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it.take(120) },
                    label = { Text("Title (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(selectedType, urlInput, titleInput) },
                enabled = urlInput.isNotBlank()
            ) {
                Text("Add to Queue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun copyInviteCode(context: Context, roomId: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val inviteLink = MediaUrlParser.buildInviteLink(roomId)
    clipboard?.setPrimaryClip(
        ClipData.newPlainText("Watch Together Invite", "$inviteLink (Code: $roomId)")
    )
}

private fun shareInvite(context: Context, roomId: String, roomTitle: String) {
    val inviteLink = MediaUrlParser.buildInviteLink(roomId)
    val deepLink = MediaUrlParser.buildDeepLink(roomId)
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TEXT,
            "Join my private Watch Together party \"$roomTitle\"!\nLink: $inviteLink\nApp Link: $deepLink\nInvite Code: $roomId"
        )
    }
    context.startActivity(Intent.createChooser(sendIntent, "Invite Friends to Watch Together"))
}
