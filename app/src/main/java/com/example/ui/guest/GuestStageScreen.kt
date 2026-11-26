package com.example.ui.guest

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.auth.onGoogleSignInClicked
import com.example.data.GuestSessionStore
import com.example.model.ControlMode
import com.example.model.MediaPreset
import com.example.model.MediaUrlParser
import com.example.model.PlaybackState
import com.example.model.RoomStatus
import com.example.model.SourceType
import com.example.model.WatchRoom
import com.example.player.FloatingReaction
import com.example.player.StageMediaHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun GuestStageScreen(
    onExitGuest: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    BackHandler { onExitGuest() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val initialLastWatched = remember(context) { GuestSessionStore.getLastWatched(context) }
    var sourceType by remember { mutableStateOf(initialLastWatched?.sourceType ?: SourceType.YOUTUBE) }
    var sourceUrl by remember { mutableStateOf(initialLastWatched?.sourceUrl ?: "https://www.youtube.com/watch?v=aqz-KE-bpKQ") }
    var sourceTitle by remember { mutableStateOf(initialLastWatched?.title ?: "Big Buck Bunny (4K Blender Open Movie)") }
    var playbackState by remember { mutableStateOf(PlaybackState.PAUSED) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var localPosMs by remember { mutableLongStateOf(0L) }
    var playbackRate by remember { mutableDoubleStateOf(1.0) }
    var webScrollY by remember { mutableLongStateOf(0L) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSourceDialog by remember { mutableStateOf(false) }
    var showAddQueueDialog by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }

    val localQueue = remember(context) {
        mutableStateListOf<MediaPreset>().apply {
            addAll(GuestSessionStore.getDisplayPlaylist(context))
        }
    }
    val floatingReactions = remember { mutableStateListOf<FloatingReaction>() }

    LaunchedEffect(playbackState, positionMs, playbackRate) {
        if (playbackState == PlaybackState.PLAYING) {
            val anchor = System.currentTimeMillis()
            val startPos = positionMs
            while (true) {
                delay(500L)
                positionMs = (startPos + ((System.currentTimeMillis() - anchor) * playbackRate).toLong())
                    .coerceAtLeast(0L)
            }
        }
    }

    val guestRoom = remember(sourceType, sourceUrl, sourceTitle, playbackState, positionMs, playbackRate, webScrollY) {
        WatchRoom(
            id = "GUEST",
            title = "Guest Theater",
            hostId = "guest",
            hostName = "Guest",
            sourceType = sourceType.wireValue,
            sourceUrl = sourceUrl,
            sourceTitle = sourceTitle,
            playbackState = playbackState.wireValue,
            positionMs = positionMs,
            playbackRate = playbackRate,
            webScrollY = webScrollY,
            controlMode = ControlMode.EVERYONE.wireValue,
            status = RoomStatus.ACTIVE.wireValue,
            memberUids = listOf("guest")
        )
    }

    val launchSignIn: () -> Unit = {
        if (!isSigningIn) {
            isSigningIn = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isSigningIn = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isSigningIn = false
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                scope = scope,
                onAuthCancelled = { isSigningIn = false }
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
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
                        onClick = onExitGuest,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("guest_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to sign in")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guest Theater",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Local preview • Sign in to sync with friends",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = launchSignIn,
                        enabled = !isSigningIn,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("guest_header_sign_in_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Text("Sign In", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            StageMediaHost(
                room = guestRoom,
                expectedPositionMs = positionMs,
                canControl = true,
                isLocalScreenSharing = false,
                screenFrame = null,
                floatingReactions = floatingReactions,
                onLocalPlaybackChanged = { state, pos ->
                    playbackState = state
                    positionMs = pos
                },
                onLocalPositionTick = { pos -> localPosMs = pos },
                onWebUrlChanged = { url, title ->
                    sourceType = SourceType.WEB
                    sourceUrl = url
                    sourceTitle = title.ifBlank { "Web Stage" }
                    GuestSessionStore.recordWatched(
                        context,
                        MediaPreset(sourceTitle, "Web Co-Browse", SourceType.WEB, url)
                    )
                },
                onWebScrollChanged = { scrollY -> webScrollY = scrollY },
                onSwitchToWebFallback = { url ->
                    sourceType = SourceType.WEB
                    sourceUrl = url
                },
                onStartScreenShare = {
                    scope.launch {
                        snackbarHostState.showSnackbar("Sign in with Google to broadcast your screen to a live watch room.")
                    }
                },
                onStopScreenShare = {}
            )

            // Playback controls + reactions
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
                        if (sourceType != SourceType.SCREEN) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { positionMs = (localPosMs - 10_000L).coerceAtLeast(0L) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Filled.FastRewind, contentDescription = "Rewind 10s", modifier = Modifier.size(20.dp))
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            val current = localPosMs.takeIf { it > 0L } ?: positionMs
                                            positionMs = current
                                            playbackState = if (playbackState == PlaybackState.PLAYING) {
                                                PlaybackState.PAUSED
                                            } else {
                                                PlaybackState.PLAYING
                                            }
                                        }
                                        .testTag("guest_play_pause_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (playbackState == PlaybackState.PLAYING) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = "Play or pause",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { positionMs = (localPosMs + 10_000L).coerceAtLeast(0L) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Filled.FastForward, contentDescription = "Forward 10s", modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = MediaUrlParser.formatDuration(localPosMs.takeIf { it > 0L } ?: positionMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        } else {
                            Text(
                                text = sourceTitle,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (sourceType != SourceType.SCREEN) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val rates = listOf(1.0, 1.25, 1.5, 2.0, 0.75)
                                            val idx = rates.indexOfFirst { kotlin.math.abs(it - playbackRate) < 0.05 }
                                            playbackRate = rates[(idx + 1) % rates.size]
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("${playbackRate}x", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { showSourceDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("guest_switch_source_button")
                            ) {
                                Text("Media / Site", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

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
                                    .clickable {
                                        val reaction = FloatingReaction(
                                            id = System.nanoTime(),
                                            emoji = emoji,
                                            offsetXFraction = Random.nextFloat()
                                        )
                                        floatingReactions.add(reaction)
                                        scope.launch {
                                            delay(2000L)
                                            floatingReactions.removeAll { it.id == reaction.id }
                                        }
                                    }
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

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Playlist & Sites") },
                    icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Friends & Chat") },
                    icon = { Icon(Icons.Filled.Group, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAddQueueDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Load Custom YouTube, Web, or MP4 Link")
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(localQueue) { item ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        sourceType = item.sourceType
                                        sourceUrl = item.sourceUrl
                                        sourceTitle = item.title
                                        positionMs = 0L
                                        playbackState = PlaybackState.PLAYING
                                        GuestSessionStore.recordWatched(context, item)
                                    }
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
                                                imageVector = when (item.sourceType) {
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
                                            text = item.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = {
                                        localQueue.remove(item)
                                        GuestSessionStore.removeCustomItem(context, item.sourceUrl)
                                    }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Sign in to Watch Together Live",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Guest mode lets you watch YouTube, browse sites, and play videos locally. Sign in with Google to create invite rooms, sync playback with friends, share your screen, and chat live.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = launchSignIn,
                        enabled = !isSigningIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("guest_upgrade_sign_in_button")
                    ) {
                        Text(if (isSigningIn) "Signing in..." else "Sign in with Google", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showSourceDialog || showAddQueueDialog) {
        var urlInput by remember { mutableStateOf("") }
        var titleInput by remember { mutableStateOf("") }
        var pickedType by remember { mutableStateOf(SourceType.YOUTUBE) }
        val isQueueAdd = showAddQueueDialog

        AlertDialog(
            onDismissRequest = {
                showSourceDialog = false
                showAddQueueDialog = false
            },
            title = { Text(if (isQueueAdd) "Add to Guest Playlist" else "Load Video or Website") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SourceType.YOUTUBE, SourceType.WEB, SourceType.VIDEO).forEach { mode ->
                            FilterChip(
                                selected = pickedType == mode,
                                onClick = { pickedType = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it.take(500) },
                        label = { Text("YouTube, Website, or MP4 URL") },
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
                    enabled = urlInput.isNotBlank(),
                    onClick = {
                        val inferred = if (pickedType == SourceType.YOUTUBE && MediaUrlParser.extractYouTubeId(urlInput) == null) {
                            MediaUrlParser.inferSourceType(urlInput)
                        } else pickedType
                        val normalized = if (inferred == SourceType.YOUTUBE) urlInput.trim() else MediaUrlParser.normalizeWebUrl(urlInput)
                        val title = titleInput.trim().ifBlank { inferred.label }
                        val thumb = if (inferred == SourceType.YOUTUBE) MediaUrlParser.youtubeThumbnailFor(normalized) else null
                        val preset = MediaPreset(
                            title = title,
                            subtitle = inferred.label,
                            sourceType = inferred,
                            sourceUrl = normalized,
                            thumbnailUrl = thumb
                        )
                        if (isQueueAdd) {
                            localQueue.removeAll { it.sourceUrl == preset.sourceUrl }
                            localQueue.add(0, preset)
                            GuestSessionStore.addCustomItem(context, preset)
                        } else {
                            sourceType = inferred
                            sourceUrl = normalized
                            sourceTitle = title
                            positionMs = 0L
                            playbackState = PlaybackState.PLAYING
                            GuestSessionStore.recordWatched(context, preset)
                        }
                        showSourceDialog = false
                        showAddQueueDialog = false
                    }
                ) {
                    Text(if (isQueueAdd) "Add" else "Load")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSourceDialog = false
                        showAddQueueDialog = false
                    }
                ) { Text("Cancel") }
            }
        )
    }
}
