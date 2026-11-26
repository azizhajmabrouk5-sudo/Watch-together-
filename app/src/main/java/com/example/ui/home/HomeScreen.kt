package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ControlMode
import com.example.model.MediaUrlParser
import com.example.model.RoomStatus
import com.example.model.SavedMediaItem
import com.example.model.SourceType
import com.example.model.UiState
import com.example.model.WatchRoom

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    currentUserId: String,
    displayName: String,
    photoUrl: String?,
    onOpenRoom: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val roomsState by viewModel.roomsState.collectAsStateWithLifecycle()
    val savedMediaState by viewModel.savedMediaState.collectAsStateWithLifecycle()
    val actionState by viewModel.actionState.collectAsStateWithLifecycle()

    var joinCode by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var initialSourceType by remember { mutableStateOf(SourceType.YOUTUBE) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    initialSourceType = SourceType.YOUTUBE
                    showCreateDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("create_room_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Host Watch Party")
            }
        }
    ) { innerPadding ->
        val primaryGlow = MaterialTheme.colorScheme.primary
        val secondaryGlow = MaterialTheme.colorScheme.secondary
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primaryGlow.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.08f),
                            radius = size.width * 0.85f
                        ),
                        radius = size.width * 0.85f,
                        center = Offset(size.width * 0.9f, size.height * 0.08f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(secondaryGlow.copy(alpha = 0.12f), Color.Transparent),
                            center = Offset(size.width * 0.08f, size.height * 0.45f),
                            radius = size.width * 0.7f
                        ),
                        radius = size.width * 0.7f,
                        center = Offset(size.width * 0.08f, size.height * 0.45f)
                    )
                }
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                item {
                    HomeHeader(
                        displayName = displayName,
                        photoUrl = photoUrl,
                        onSignOut = onSignOut
                    )
                }

                // Info banner (e.g. Guest Mode imported items)
                if (actionState.infoMessage != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_info_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = actionState.infoMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::clearMessages) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }

                // Error banner
                if (actionState.errorMessage != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = actionState.errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::clearMessages) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }

                // Hero Theater Card + Join by Link or Code
                item {
                    HeroStageCard(
                        joinCode = joinCode,
                        isBusy = actionState.isBusy,
                        onJoinCodeChange = { joinCode = it.take(240) },
                        onHostClicked = {
                            initialSourceType = SourceType.YOUTUBE
                            showCreateDialog = true
                        },
                        onJoinClicked = {
                            viewModel.joinRoom(joinCode) { roomId ->
                                joinCode = ""
                                onOpenRoom(roomId)
                            }
                        }
                    )
                }

                // Quick Stage Modes
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Quick Launch Stage",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            item {
                                QuickModeCard(
                                    icon = Icons.Filled.SmartDisplay,
                                    accent = MaterialTheme.colorScheme.primary,
                                    title = "YouTube Sync",
                                    subtitle = "Watch videos together",
                                    onClick = {
                                        initialSourceType = SourceType.YOUTUBE
                                        showCreateDialog = true
                                    }
                                )
                            }
                            item {
                                QuickModeCard(
                                    icon = Icons.Filled.Public,
                                    accent = MaterialTheme.colorScheme.secondary,
                                    title = "Any Movie Site",
                                    subtitle = "Movies & any website",
                                    onClick = {
                                        initialSourceType = SourceType.WEB
                                        showCreateDialog = true
                                    }
                                )
                            }
                            item {
                                QuickModeCard(
                                    icon = Icons.Filled.Cast,
                                    accent = MaterialTheme.colorScheme.tertiary,
                                    title = "Screen Share",
                                    subtitle = "Cast phone live",
                                    onClick = {
                                        initialSourceType = SourceType.SCREEN
                                        showCreateDialog = true
                                    }
                                )
                            }
                            item {
                                QuickModeCard(
                                    icon = Icons.Filled.Movie,
                                    accent = Color(0xFF9F8CFF),
                                    title = "Video Stream",
                                    subtitle = "MP4 & HLS cinema",
                                    onClick = {
                                        initialSourceType = SourceType.VIDEO
                                        showCreateDialog = true
                                    }
                                )
                            }
                        }
                    }
                }

                // Saved Watchlist (imported from Guest Mode & saved items)
                val savedItems = (savedMediaState as? UiState.Success)?.data.orEmpty()
                if (savedItems.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bookmark,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Saved Watchlist",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.testTag("saved_watchlist_row")
                            ) {
                                items(savedItems, key = { it.id }) { item ->
                                    SavedMediaCard(
                                        item = item,
                                        isBusy = actionState.isBusy,
                                        onHost = {
                                            viewModel.createRoom(
                                                title = item.title.ifBlank { "Watch Party" }.take(80),
                                                sourceType = item.parsedSourceType,
                                                rawUrl = item.sourceUrl,
                                                sourceTitle = item.title,
                                                controlMode = ControlMode.EVERYONE,
                                                onRoomCreated = onOpenRoom
                                            )
                                        },
                                        onDelete = { viewModel.removeSavedMedia(item.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Rooms List Section
                item {
                    Text(
                        text = "Your Watch Rooms",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                when (val state = roomsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        val activeRooms = state.data.filter { it.parsedStatus == RoomStatus.ACTIVE }
                        if (activeRooms.isEmpty()) {
                            item {
                                EmptyRoomsCard(
                                    onHostClicked = {
                                        initialSourceType = SourceType.YOUTUBE
                                        showCreateDialog = true
                                    }
                                )
                            }
                        } else {
                            items(activeRooms, key = { it.id }) { room ->
                                WatchRoomCard(
                                    room = room,
                                    isHost = room.hostId == currentUserId,
                                    onClick = { onOpenRoom(room.id) }
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateDialog) {
        CreateRoomDialog(
            initialSourceType = initialSourceType,
            isBusy = actionState.isBusy,
            onDismiss = { showCreateDialog = false },
            onCreate = { title, sourceType, url, sourceTitle, controlMode ->
                viewModel.createRoom(
                    title = title,
                    sourceType = sourceType,
                    rawUrl = url,
                    sourceTitle = sourceTitle,
                    controlMode = controlMode
                ) { roomId ->
                    showCreateDialog = false
                    onOpenRoom(roomId)
                }
            }
        )
    }
}

@Composable
private fun HomeHeader(
    displayName: String,
    photoUrl: String?,
    onSignOut: () -> Unit
) {
    val ringBrush = Brush.linearGradient(
        colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ringBrush)
                    .padding(2.dp)
            ) {
                if (!photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "$displayName avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = displayName.firstOrNull()?.uppercase() ?: "W",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "WATCH TOGETHER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Hey, ${displayName.substringBefore(" ")}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        ) {
            IconButton(
                onClick = onSignOut,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = "Sign out",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HeroStageCard(
    joinCode: String,
    isBusy: Boolean,
    onJoinCodeChange: (String) -> Unit,
    onHostClicked: () -> Unit,
    onJoinClicked: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)
                )
            )
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_watch_party_hero),
                    contentDescription = "Watch party banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.12f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                )
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "PRIVATE THEATER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Start a Private Watch Party",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Sync YouTube, any movie website, or screen cast via invite link or code",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onHostClicked,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("host_party_button")
                ) {
                    Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Host Private Watch Party", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = onJoinCodeChange,
                        singleLine = true,
                        label = { Text("Private Link or Code") },
                        placeholder = { Text("Code (STG49K) or invite link") },
                        textStyle = MaterialTheme.typography.labelMedium,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { onJoinClicked() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("join_code_input")
                    )

                    OutlinedButton(
                        onClick = onJoinClicked,
                        enabled = !isBusy && MediaUrlParser.extractInviteCode(joinCode) != null,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (MediaUrlParser.extractInviteCode(joinCode) != null) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        ),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("join_room_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Join")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickModeCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        tonalElevation = 3.dp,
        modifier = Modifier
            .width(154.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SavedMediaCard(
    item: SavedMediaItem,
    isBusy: Boolean,
    onHost: () -> Unit,
    onDelete: () -> Unit
) {
    val thumb = remember(item.sourceType, item.sourceUrl, item.thumbnailUrl) {
        item.thumbnailUrl ?: if (item.parsedSourceType == SourceType.YOUTUBE) {
            MediaUrlParser.youtubeThumbnailFor(item.sourceUrl)
        } else null
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .width(232.dp)
            .testTag("saved_media_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                if (!thumb.isNullOrBlank()) {
                    AsyncImage(
                        model = thumb,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = when (item.parsedSourceType) {
                            SourceType.YOUTUBE -> Icons.Filled.SmartDisplay
                            SourceType.WEB -> Icons.Filled.Public
                            SourceType.VIDEO -> Icons.Filled.Movie
                            SourceType.SCREEN -> Icons.Filled.Cast
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = item.parsedSourceType.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = item.title.ifBlank { item.parsedSourceType.label },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.sourceUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = onHost,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("host_saved_media_${item.id}")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Host Room", style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_saved_media_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Remove saved item",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchRoomCard(
    room: WatchRoom,
    isHost: Boolean,
    onClick: () -> Unit
) {
    val thumb = remember(room.sourceType, room.sourceUrl) {
        if (room.parsedSourceType == SourceType.YOUTUBE) {
            MediaUrlParser.youtubeThumbnailFor(room.sourceUrl)
        } else null
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("room_card_${room.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 88.dp, height = 62.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    AsyncImage(
                        model = thumb,
                        contentDescription = room.sourceTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = when (room.parsedSourceType) {
                            SourceType.YOUTUBE -> Icons.Filled.SmartDisplay
                            SourceType.WEB -> Icons.Filled.Public
                            SourceType.VIDEO -> Icons.Filled.Movie
                            SourceType.SCREEN -> Icons.Filled.Cast
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = room.id,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = if (isHost) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isHost) "HOST" else room.parsedSourceType.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isHost) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = room.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Group,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${room.memberUids.size} in room • ${room.sourceTitle.ifBlank { room.parsedSourceType.label }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Enter room",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun EmptyRoomsCard(onHostClicked: () -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_room),
                contentDescription = "No active watch rooms",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "No Active Watch Rooms Yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Host a private YouTube party, watch movies on any website, or share your screen via invite link or code.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onHostClicked) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Create Your First Room")
            }
        }
    }
}

@Composable
private fun CreateRoomDialog(
    initialSourceType: SourceType,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, SourceType, String, String, ControlMode) -> Unit
) {
    var title by remember { mutableStateOf("Private Watch Party") }
    var sourceType by remember { mutableStateOf(initialSourceType) }
    var sourceUrl by remember(initialSourceType) {
        mutableStateOf(
            when (initialSourceType) {
                SourceType.YOUTUBE -> "https://www.youtube.com/watch?v=aqz-KE-bpKQ"
                SourceType.WEB -> "https://archive.org/details/feature_films"
                SourceType.VIDEO -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
                SourceType.SCREEN -> ""
            }
        )
    }
    var sourceTitle by remember(initialSourceType) {
        mutableStateOf(
            when (initialSourceType) {
                SourceType.YOUTUBE -> "Big Buck Bunny"
                SourceType.WEB -> "Internet Archive Movies"
                SourceType.VIDEO -> "Sintel Open Movie"
                SourceType.SCREEN -> "Live Screen Cast"
            }
        )
    }
    var controlMode by remember { mutableStateOf(ControlMode.EVERYONE) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text("Host Private Watch Stage", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Room Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_title_input")
                )

                Text("Stage Mode", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SourceType.entries.forEach { mode ->
                        FilterChip(
                            selected = sourceType == mode,
                            onClick = {
                                sourceType = mode
                                when (mode) {
                                    SourceType.YOUTUBE -> {
                                        sourceUrl = "https://www.youtube.com/watch?v=aqz-KE-bpKQ"
                                        sourceTitle = "Big Buck Bunny"
                                    }
                                    SourceType.WEB -> {
                                        sourceUrl = "https://archive.org/details/feature_films"
                                        sourceTitle = "Internet Archive Movies"
                                    }
                                    SourceType.VIDEO -> {
                                        sourceUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
                                        sourceTitle = "Sintel Open Movie"
                                    }
                                    SourceType.SCREEN -> {
                                        sourceUrl = ""
                                        sourceTitle = "Live Screen Cast"
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = when (mode) {
                                        SourceType.YOUTUBE -> "YT"
                                        SourceType.WEB -> "Web"
                                        SourceType.VIDEO -> "MP4"
                                        SourceType.SCREEN -> "Screen"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }

                if (sourceType != SourceType.SCREEN) {
                    OutlinedTextField(
                        value = sourceUrl,
                        onValueChange = { sourceUrl = it.take(500) },
                        label = {
                            Text(
                                when (sourceType) {
                                    SourceType.YOUTUBE -> "YouTube URL or Video ID"
                                    SourceType.WEB -> "Website URL"
                                    SourceType.VIDEO -> "Direct MP4 / Stream URL"
                                    SourceType.SCREEN -> ""
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_source_url_input")
                    )

                    Text("Or pick a quick preset:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MediaUrlParser.curatedPresets.take(3).forEach { preset ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        sourceType = preset.sourceType
                                        sourceUrl = preset.sourceUrl
                                        sourceTitle = preset.title
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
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
                    }
                } else {
                    Text(
                        text = "You'll be prompted for Android screen capture permission inside the stage room.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text("Playback Control", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlMode.entries.forEach { mode ->
                        FilterChip(
                            selected = controlMode == mode,
                            onClick = { controlMode = mode },
                            label = { Text(mode.label, style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, sourceType, sourceUrl, sourceTitle, controlMode) },
                enabled = !isBusy && title.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_room_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Launch Stage")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        }
    )
}
