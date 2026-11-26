package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.GuestSessionStore
import com.example.data.SyncStageRepository
import com.example.model.MediaUrlParser
import com.example.ui.guest.GuestStageScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.room.RoomScreen
import com.example.ui.room.RoomViewModel
import com.example.ui.theme.SyncStageTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

const val ROUTE_HOME = "home"
const val ROUTE_ROOM = "room/{roomId}"

class MainActivity : ComponentActivity() {
    private var pendingInviteCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractInviteFromIntent(intent)
        setContent {
            SyncStageTheme {
                AppContent(
                    pendingInviteCode = pendingInviteCode,
                    onConsumeInviteCode = { pendingInviteCode = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractInviteFromIntent(intent)
    }

    private fun extractInviteFromIntent(intent: Intent?) {
        val dataString = intent?.data?.toString() ?: return
        val code = MediaUrlParser.extractInviteCode(dataString)
        if (!code.isNullOrBlank()) {
            pendingInviteCode = code
        }
    }
}

@Composable
fun AppContent(
    pendingInviteCode: String? = null,
    onConsumeInviteCode: () -> Unit = {}
) {
    val context = LocalContext.current
    val isFirebaseReady = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
    var currentUser by remember {
        mutableStateOf(if (isFirebaseReady) Firebase.auth.currentUser else null)
    }
    var isGuestMode by remember { mutableStateOf(false) }
    var showLaunchIntro by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(1800L)
        showLaunchIntro = false
    }

    DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                if (auth.currentUser != null) {
                    isGuestMode = false
                }
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        if (user == null) {
            if (isGuestMode) {
                GuestStageScreen(
                    onExitGuest = { isGuestMode = false },
                    onAuthSuccess = {
                        isGuestMode = false
                        currentUser = if (isFirebaseReady) Firebase.auth.currentUser else null
                    }
                )
            } else {
                AuthScreen(
                    onAuthSuccess = {
                        isGuestMode = false
                        currentUser = if (isFirebaseReady) Firebase.auth.currentUser else null
                    },
                    onContinueAsGuest = {
                        isGuestMode = true
                    }
                )
            }
        } else {
            val uid = user.uid
            val displayName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Friend"
            val photoUrl = user.photoUrl?.toString()

            key(uid) {
                AuthenticatedNavHost(
                    currentUserId = uid,
                    displayName = displayName,
                    photoUrl = photoUrl,
                    pendingInviteCode = pendingInviteCode,
                    onConsumeInviteCode = onConsumeInviteCode
                )
            }
        }

        AnimatedVisibility(
            visible = showLaunchIntro,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(420))
        ) {
            LaunchIntroOverlay(onDismiss = { showLaunchIntro = false })
        }
    }
}

@Composable
private fun LaunchIntroOverlay(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("launch_intro_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Surface(
                shape = CircleShape,
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(104.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_launcher_emblem),
                    contentDescription = "Watch Together logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "WATCH TOGETHER",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Synced Videos, Web & Live Chat",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                tonalElevation = 4.dp
            ) {
                Text(
                    text = "Created by aziz belhaj",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .testTag("creator_attribution_text")
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedNavHost(
    currentUserId: String,
    displayName: String,
    photoUrl: String?,
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            val homeViewModel: HomeViewModel = viewModel(
                key = "home_$currentUserId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        val pendingGuestItems = GuestSessionStore.consumePendingItemsForSignIn(app)
                        HomeViewModel(
                            repository = SyncStageRepository(db),
                            currentUserId = currentUserId,
                            displayName = displayName,
                            photoUrl = photoUrl,
                            pendingGuestItems = pendingGuestItems
                        )
                    }
                }
            )

            LaunchedEffect(pendingInviteCode) {
                val inviteCode = pendingInviteCode ?: return@LaunchedEffect
                onConsumeInviteCode()
                homeViewModel.joinRoom(inviteCode) { roomId ->
                    navController.navigate("room/$roomId")
                }
            }

            HomeScreen(
                viewModel = homeViewModel,
                currentUserId = currentUserId,
                displayName = displayName,
                photoUrl = photoUrl,
                onOpenRoom = { roomId ->
                    navController.navigate("room/$roomId")
                },
                onSignOut = {
                    signOut(credentialManager, scope)
                }
            )
        }

        composable(
            route = ROUTE_ROOM,
            arguments = listOf(navArgument("roomId") { type = NavType.StringType })
        ) { backStackEntry ->
            val roomId = backStackEntry.arguments?.getString("roomId").orEmpty()
            val roomViewModel: RoomViewModel = viewModel(
                key = "room_${currentUserId}_$roomId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        RoomViewModel(
                            repository = SyncStageRepository(db),
                            roomId = roomId,
                            currentUserId = currentUserId,
                            displayName = displayName,
                            photoUrl = photoUrl
                        )
                    }
                }
            )

            RoomScreen(
                viewModel = roomViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
