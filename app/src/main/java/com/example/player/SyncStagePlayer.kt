package com.example.player

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.automirrored.filled.StopScreenShare
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.MediaUrlParser
import com.example.model.PlaybackState
import com.example.model.ScreenFrame
import com.example.model.SourceType
import com.example.model.WatchRoom
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class FloatingReaction(
    val id: Long,
    val emoji: String,
    val offsetXFraction: Float
)

@Composable
fun StageMediaHost(
    room: WatchRoom,
    expectedPositionMs: Long,
    canControl: Boolean,
    isLocalScreenSharing: Boolean,
    screenFrame: ScreenFrame?,
    floatingReactions: List<FloatingReaction>,
    onLocalPlaybackChanged: (PlaybackState, Long) -> Unit,
    onLocalPositionTick: (Long) -> Unit,
    onWebUrlChanged: (String, String) -> Unit,
    onWebScrollChanged: (Long) -> Unit,
    onSwitchToWebFallback: (String) -> Unit,
    onStartScreenShare: () -> Unit,
    onStopScreenShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color(0xFF06070B))
    ) {
        when (room.parsedSourceType) {
            SourceType.YOUTUBE -> {
                val videoId = MediaUrlParser.extractYouTubeId(room.sourceUrl)
                if (videoId != null) {
                    YouTubeSyncWebView(
                        videoId = videoId,
                        playbackState = room.parsedPlaybackState,
                        expectedPositionMs = expectedPositionMs,
                        playbackRate = room.playbackRate,
                        canControl = canControl,
                        onLocalPlaybackChanged = onLocalPlaybackChanged,
                        onLocalPositionTick = onLocalPositionTick,
                        onEmbedBlockedFallback = {
                            onSwitchToWebFallback("https://m.youtube.com/watch?v=$videoId")
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CoBrowseWebView(
                        syncedUrl = MediaUrlParser.normalizeWebUrl(room.sourceUrl),
                        syncedScrollY = room.webScrollY,
                        playbackState = room.parsedPlaybackState,
                        expectedPositionMs = expectedPositionMs,
                        playbackRate = room.playbackRate,
                        canControl = canControl,
                        onLocalPlaybackChanged = onLocalPlaybackChanged,
                        onLocalPositionTick = onLocalPositionTick,
                        onUrlChanged = onWebUrlChanged,
                        onScrollChanged = onWebScrollChanged,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            SourceType.VIDEO -> {
                Html5VideoSyncWebView(
                    videoUrl = MediaUrlParser.normalizeWebUrl(room.sourceUrl),
                    playbackState = room.parsedPlaybackState,
                    expectedPositionMs = expectedPositionMs,
                    playbackRate = room.playbackRate,
                    canControl = canControl,
                    onLocalPlaybackChanged = onLocalPlaybackChanged,
                    onLocalPositionTick = onLocalPositionTick,
                    modifier = Modifier.fillMaxSize()
                )
            }

            SourceType.WEB -> {
                CoBrowseWebView(
                    syncedUrl = MediaUrlParser.normalizeWebUrl(room.sourceUrl),
                    syncedScrollY = room.webScrollY,
                    playbackState = room.parsedPlaybackState,
                    expectedPositionMs = expectedPositionMs,
                    playbackRate = room.playbackRate,
                    canControl = canControl,
                    onLocalPlaybackChanged = onLocalPlaybackChanged,
                    onLocalPositionTick = onLocalPositionTick,
                    onUrlChanged = onWebUrlChanged,
                    onScrollChanged = onWebScrollChanged,
                    modifier = Modifier.fillMaxSize()
                )
            }

            SourceType.SCREEN -> {
                ScreenCastStageView(
                    screenFrame = screenFrame,
                    isLocalScreenSharing = isLocalScreenSharing,
                    canControl = canControl,
                    onStartScreenShare = onStartScreenShare,
                    onStopScreenShare = onStopScreenShare,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Live floating reaction bursts
        FloatingReactionsOverlay(
            reactions = floatingReactions,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeSyncWebView(
    videoId: String,
    playbackState: PlaybackState,
    expectedPositionMs: Long,
    playbackRate: Double,
    canControl: Boolean,
    onLocalPlaybackChanged: (PlaybackState, Long) -> Unit,
    onLocalPositionTick: (Long) -> Unit,
    onEmbedBlockedFallback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var playerReady by remember { mutableStateOf(false) }
    var loadedVideoId by remember { mutableStateOf("") }
    var localPosMs by remember { mutableLongStateOf(0L) }
    var embedErrorCode by remember { mutableIntStateOf(0) }
    var suppressOutgoingUntilMs by remember { mutableLongStateOf(0L) }

    var renderProcessError by remember { mutableStateOf(false) }

    val mainScope = rememberCoroutineScope()

    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadsImagesAutomatically = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    renderProcessError = true
                    return true
                }
            }

            val bridge = object {
                @JavascriptInterface
                fun onReady() {
                    mainScope.launch {
                        playerReady = true
                        embedErrorCode = 0
                    }
                }

                @JavascriptInterface
                fun onStateChange(state: Int, currentSec: Double) {
                    mainScope.launch {
                        val posMs = (currentSec * 1000.0).toLong().coerceAtLeast(0L)
                        localPosMs = posMs
                        onLocalPositionTick(posMs)
                        if (System.currentTimeMillis() < suppressOutgoingUntilMs) return@launch
                        if (!canControl) return@launch
                        when (state) {
                            1 -> onLocalPlaybackChanged(PlaybackState.PLAYING, posMs)
                            2 -> onLocalPlaybackChanged(PlaybackState.PAUSED, posMs)
                        }
                    }
                }

                @JavascriptInterface
                fun onTimeTick(currentSec: Double) {
                    mainScope.launch {
                        val posMs = (currentSec * 1000.0).toLong().coerceAtLeast(0L)
                        localPosMs = posMs
                        onLocalPositionTick(posMs)
                    }
                }

                @JavascriptInterface
                fun onPlayerError(code: Int) {
                    mainScope.launch {
                        embedErrorCode = code
                    }
                }
            }
            addJavascriptInterface(bridge, "SyncBridge")
        }
    }

    DisposableEffect(webView) {
        webViewRef = webView
        onDispose {
            webViewRef = null
            runCatching {
                webView.stopLoading()
                webView.removeJavascriptInterface("SyncBridge")
                webView.onPause()
                webView.removeAllViews()
                webView.destroy()
            }
        }
    }

    // Load or switch YouTube video cleanly
    LaunchedEffect(videoId) {
        embedErrorCode = 0
        if (loadedVideoId.isEmpty() || !playerReady) {
            loadedVideoId = videoId
            val html = buildYouTubePlayerHtml(videoId)
            webView.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null)
        } else if (loadedVideoId != videoId) {
            loadedVideoId = videoId
            suppressOutgoingUntilMs = System.currentTimeMillis() + 1800L
            webView.evaluateJavascript("if (window.loadStageVideo) window.loadStageVideo('$videoId');", null)
        }
    }

    // Sync remote playback state, position, and playback rate into player
    LaunchedEffect(playerReady, videoId, playbackState, expectedPositionMs, playbackRate) {
        if (!playerReady) return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect

        val targetSec = expectedPositionMs / 1000.0
        val driftMs = abs(localPosMs - expectedPositionMs)
        val shouldPlay = playbackState == PlaybackState.PLAYING

        suppressOutgoingUntilMs = System.currentTimeMillis() + 1400L
        if (driftMs > 2200L) {
            wv.evaluateJavascript("if (window.syncSeek) window.syncSeek($targetSec);", null)
            localPosMs = expectedPositionMs
        }
        wv.evaluateJavascript("if (window.syncRate) window.syncRate($playbackRate);", null)
        wv.evaluateJavascript(
            if (shouldPlay) "if (window.syncPlay) window.syncPlay();"
            else "if (window.syncPause) window.syncPause();",
            null
        )
    }

    Box(modifier = modifier) {
        if (!renderProcessError) {
            AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Video renderer paused on this device.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = {
                        renderProcessError = false
                        playerReady = false
                        webView.loadDataWithBaseURL(
                            "https://www.youtube.com",
                            buildYouTubePlayerHtml(videoId),
                            "text/html",
                            "utf-8",
                            null
                        )
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reload Video")
                    }
                }
            }
        }

        if (embedErrorCode != 0) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "This YouTube video restricts embedded playback (code $embedErrorCode).",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    if (canControl) {
                        Button(onClick = onEmbedBlockedFallback) {
                            Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Watch on YouTube Web Stage")
                        }
                    } else {
                        Text(
                            text = "Ask the host to switch to YouTube Web Stage mode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun Html5VideoSyncWebView(
    videoUrl: String,
    playbackState: PlaybackState,
    expectedPositionMs: Long,
    playbackRate: Double,
    canControl: Boolean,
    onLocalPlaybackChanged: (PlaybackState, Long) -> Unit,
    onLocalPositionTick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var loadedUrl by remember { mutableStateOf("") }
    var playerReady by remember { mutableStateOf(false) }
    var localPosMs by remember { mutableLongStateOf(0L) }
    var suppressOutgoingUntilMs by remember { mutableLongStateOf(0L) }
    val mainScope = rememberCoroutineScope()

    val webView = remember(context) {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean = true
            }

            val bridge = object {
                @JavascriptInterface
                fun onReady() {
                    mainScope.launch { playerReady = true }
                }

                @JavascriptInterface
                fun onStateChange(playing: Boolean, currentSec: Double) {
                    mainScope.launch {
                        val posMs = (currentSec * 1000.0).toLong().coerceAtLeast(0L)
                        localPosMs = posMs
                        onLocalPositionTick(posMs)
                        if (System.currentTimeMillis() < suppressOutgoingUntilMs || !canControl) return@launch
                        onLocalPlaybackChanged(
                            if (playing) PlaybackState.PLAYING else PlaybackState.PAUSED,
                            posMs
                        )
                    }
                }

                @JavascriptInterface
                fun onTimeTick(currentSec: Double) {
                    mainScope.launch {
                        val posMs = (currentSec * 1000.0).toLong().coerceAtLeast(0L)
                        localPosMs = posMs
                        onLocalPositionTick(posMs)
                    }
                }
            }
            addJavascriptInterface(bridge, "VideoBridge")
        }
    }

    DisposableEffect(webView) {
        onDispose {
            runCatching {
                webView.stopLoading()
                webView.removeJavascriptInterface("VideoBridge")
                webView.onPause()
                webView.removeAllViews()
                webView.destroy()
            }
        }
    }

    LaunchedEffect(videoUrl) {
        if (loadedUrl != videoUrl) {
            loadedUrl = videoUrl
            playerReady = false
            webView.loadDataWithBaseURL(
                "https://syncstage.local",
                buildHtml5VideoPlayerHtml(videoUrl),
                "text/html",
                "utf-8",
                null
            )
        }
    }

    LaunchedEffect(playerReady, videoUrl, playbackState, expectedPositionMs, playbackRate) {
        if (!playerReady) return@LaunchedEffect
        val targetSec = expectedPositionMs / 1000.0
        val driftMs = abs(localPosMs - expectedPositionMs)
        suppressOutgoingUntilMs = System.currentTimeMillis() + 1400L
        if (driftMs > 2000L) {
            webView.evaluateJavascript("window.syncVideoSeek($targetSec);", null)
            localPosMs = expectedPositionMs
        }
        webView.evaluateJavascript("window.syncVideoRate($playbackRate);", null)
        webView.evaluateJavascript(
            if (playbackState == PlaybackState.PLAYING) "window.syncVideoPlay();" else "window.syncVideoPause();",
            null
        )
    }

    AndroidView(factory = { webView }, modifier = modifier)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CoBrowseWebView(
    syncedUrl: String,
    syncedScrollY: Long,
    playbackState: PlaybackState,
    expectedPositionMs: Long,
    playbackRate: Double,
    canControl: Boolean,
    onLocalPlaybackChanged: (PlaybackState, Long) -> Unit,
    onLocalPositionTick: (Long) -> Unit,
    onUrlChanged: (String, String) -> Unit,
    onScrollChanged: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var addressText by remember(syncedUrl) { mutableStateOf(syncedUrl) }
    var lastLoadedUrl by remember { mutableStateOf("") }
    var suppressScrollSyncUntil by remember { mutableLongStateOf(0L) }
    var suppressMediaSyncUntil by remember { mutableLongStateOf(0L) }
    var localMediaPosMs by remember { mutableLongStateOf(0L) }
    var desktopMode by remember { mutableStateOf(false) }
    var isTheaterFullscreen by remember { mutableStateOf(false) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val mainScope = rememberCoroutineScope()

    val desktopUa = remember {
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }

    val webView = remember(context) {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.parseColor("#0B0D14"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)

            val wv = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(wv, true)
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    customViewCallback?.onCustomViewHidden()
                    customFullscreenView = view
                    customViewCallback = callback
                }

                override fun onHideCustomView() {
                    customViewCallback?.onCustomViewHidden()
                    customViewCallback = null
                    customFullscreenView = null
                }
            }

            val bridge = object {
                @JavascriptInterface
                fun onScroll(scrollY: Long) {
                    mainScope.launch {
                        if (canControl && System.currentTimeMillis() > suppressScrollSyncUntil) {
                            onScrollChanged(scrollY.coerceAtLeast(0L))
                        }
                    }
                }

                @JavascriptInterface
                fun onVideoState(playing: Boolean, currentSec: Double) {
                    mainScope.launch {
                        val posMs = (currentSec * 1000.0).toLong().coerceAtLeast(0L)
                        localMediaPosMs = posMs
                        onLocalPositionTick(posMs)
                        if (!canControl || System.currentTimeMillis() < suppressMediaSyncUntil) return@launch
                        onLocalPlaybackChanged(
                            if (playing) PlaybackState.PLAYING else PlaybackState.PAUSED,
                            posMs
                        )
                    }
                }

                @JavascriptInterface
                fun onVideoTick(currentSec: Double) {
                    mainScope.launch {
                        val posMs = (currentSec * 1000.0).toLong().coerceAtLeast(0L)
                        localMediaPosMs = posMs
                        onLocalPositionTick(posMs)
                    }
                }
            }
            addJavascriptInterface(bridge, "WebBridge")

            webViewClient = object : WebViewClient() {
                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean = true

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val nextUrl = request?.url?.toString() ?: return false
                    if (!nextUrl.startsWith("http://", ignoreCase = true) &&
                        !nextUrl.startsWith("https://", ignoreCase = true)
                    ) {
                        return true // Ignore intent://, market://, or external ad redirects
                    }
                    if (request.isForMainFrame) {
                        if (!canControl) return true // Viewers follow host navigation
                        addressText = nextUrl
                        if (nextUrl != lastLoadedUrl) {
                            lastLoadedUrl = nextUrl
                            onUrlChanged(nextUrl, view?.title ?: "Web Movie Stage")
                        }
                    }
                    return false
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (url != null) {
                        addressText = url
                        lastLoadedUrl = url
                    }
                    view?.evaluateJavascript(WEB_STAGE_SYNC_SCRIPT, null)
                }
            }
        }
    }

    val defaultUa = remember(webView) { webView.settings.userAgentString }

    LaunchedEffect(desktopMode) {
        webView.settings.userAgentString = if (desktopMode) desktopUa else defaultUa
        if (lastLoadedUrl.isNotBlank()) {
            webView.reload()
        }
    }

    DisposableEffect(webView) {
        onDispose {
            runCatching {
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                customFullscreenView = null
                webView.stopLoading()
                webView.removeJavascriptInterface("WebBridge")
                webView.onPause()
                webView.removeAllViews()
                webView.destroy()
            }
        }
    }

    LaunchedEffect(syncedUrl) {
        if (syncedUrl.isNotBlank() && syncedUrl != lastLoadedUrl) {
            lastLoadedUrl = syncedUrl
            addressText = syncedUrl
            webView.loadUrl(syncedUrl)
        }
    }

    LaunchedEffect(syncedScrollY) {
        if (!canControl) {
            suppressScrollSyncUntil = System.currentTimeMillis() + 800L
            webView.evaluateJavascript("window.scrollTo({ top: $syncedScrollY, behavior: 'smooth' });", null)
        }
    }

    LaunchedEffect(playbackState, expectedPositionMs, playbackRate) {
        val targetSec = expectedPositionMs / 1000.0
        val driftMs = abs(localMediaPosMs - expectedPositionMs)
        suppressMediaSyncUntil = System.currentTimeMillis() + 1400L
        if (driftMs > 2500L && expectedPositionMs > 0L) {
            webView.evaluateJavascript("if (window.__syncStageWebSeek) window.__syncStageWebSeek($targetSec);", null)
            localMediaPosMs = expectedPositionMs
        }
        webView.evaluateJavascript("if (window.__syncStageWebRate) window.__syncStageWebRate($playbackRate);", null)
        webView.evaluateJavascript(
            if (playbackState == PlaybackState.PLAYING) {
                "if (window.__syncStageWebPlay) window.__syncStageWebPlay();"
            } else {
                "if (window.__syncStageWebPause) window.__syncStageWebPause();"
            },
            null
        )
    }

    val webToolbar: @Composable () -> Unit = {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                IconButton(
                    onClick = { if (canControl && webView.canGoBack()) webView.goBack() },
                    enabled = canControl,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { if (canControl && webView.canGoForward()) webView.goForward() },
                    enabled = canControl,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { webView.reload() },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reload", modifier = Modifier.size(18.dp))
                }
                OutlinedTextField(
                    value = addressText,
                    onValueChange = { if (canControl) addressText = it },
                    enabled = canControl,
                    singleLine = true,
                    placeholder = { Text("Any site URL or search movies...", style = MaterialTheme.typography.bodySmall) },
                    textStyle = MaterialTheme.typography.bodySmall,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            val normalized = MediaUrlParser.normalizeWebUrl(addressText)
                            lastLoadedUrl = normalized
                            addressText = normalized
                            webView.loadUrl(normalized)
                            onUrlChanged(normalized, normalized.removePrefix("https://").take(60))
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("cobrowse_url_input")
                )
                IconButton(
                    onClick = { desktopMode = !desktopMode },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("cobrowse_desktop_toggle")
                ) {
                    Icon(
                        imageVector = if (desktopMode) Icons.Filled.Computer else Icons.Filled.Smartphone,
                        contentDescription = if (desktopMode) "Switch to mobile site" else "Switch to desktop site",
                        tint = if (desktopMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { isTheaterFullscreen = !isTheaterFullscreen },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("cobrowse_fullscreen_toggle")
                ) {
                    Icon(
                        imageVector = if (isTheaterFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = if (isTheaterFullscreen) "Exit fullscreen" else "Fullscreen theater",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (!isTheaterFullscreen && customFullscreenView == null) {
        Column(modifier = modifier) {
            webToolbar()
            AndroidView(
                factory = { viewCtx ->
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    webView
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    } else {
        // Keep stage container occupied while dialog displays fullscreen player
        Box(
            modifier = modifier.background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Playing in Fullscreen Theater",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.7f)
            )
        }
    }

    if (isTheaterFullscreen && customFullscreenView == null) {
        Dialog(
            onDismissRequest = { isTheaterFullscreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            BackHandler { isTheaterFullscreen = false }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                webToolbar()
                AndroidView(
                    factory = {
                        (webView.parent as? ViewGroup)?.removeView(webView)
                        webView
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }

    val fsView = customFullscreenView
    if (fsView != null) {
        Dialog(
            onDismissRequest = {
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                customFullscreenView = null
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            BackHandler {
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                customFullscreenView = null
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        fsView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

private const val WEB_STAGE_SYNC_SCRIPT = """
(function() {
  if (!window.__syncScrollHooked) {
    window.__syncScrollHooked = true;
    var t = null;
    window.addEventListener('scroll', function() {
      clearTimeout(t);
      t = setTimeout(function() {
        if (window.WebBridge) WebBridge.onScroll(Math.round(window.scrollY || 0));
      }, 350);
    }, { passive: true });
  }
  function findPrimaryVideo() {
    var vids = Array.prototype.slice.call(document.querySelectorAll('video'));
    if (!vids.length) return null;
    vids.sort(function(a, b) {
      var ra = a.getBoundingClientRect();
      var rb = b.getBoundingClientRect();
      return (rb.width * rb.height) - (ra.width * ra.height);
    });
    return vids[0];
  }
  function bindVideos() {
    var vids = document.querySelectorAll('video');
    for (var i = 0; i < vids.length; i++) {
      var v = vids[i];
      if (v.__syncBound) continue;
      v.__syncBound = true;
      v.addEventListener('play', function(e) {
        if (window.WebBridge) WebBridge.onVideoState(true, e.target.currentTime || 0);
      });
      v.addEventListener('pause', function(e) {
        if (window.WebBridge) WebBridge.onVideoState(false, e.target.currentTime || 0);
      });
      v.addEventListener('seeked', function(e) {
        if (window.WebBridge) WebBridge.onVideoState(!e.target.paused, e.target.currentTime || 0);
      });
    }
  }
  bindVideos();
  if (!window.__syncVideoPoller) {
    window.__syncVideoPoller = setInterval(function() {
      bindVideos();
      var v = findPrimaryVideo();
      if (v && !v.paused && window.WebBridge) {
        WebBridge.onVideoTick(v.currentTime || 0);
      }
    }, 900);
  }
  window.__syncStageWebPlay = function() {
    var v = findPrimaryVideo();
    if (v && v.paused) v.play().catch(function(){});
  };
  window.__syncStageWebPause = function() {
    var v = findPrimaryVideo();
    if (v && !v.paused) v.pause();
  };
  window.__syncStageWebSeek = function(sec) {
    var v = findPrimaryVideo();
    if (v && typeof sec === 'number') v.currentTime = sec;
  };
  window.__syncStageWebRate = function(rate) {
    var v = findPrimaryVideo();
    if (v && typeof rate === 'number') v.playbackRate = rate;
  };
})();
"""

@Composable
private fun ScreenCastStageView(
    screenFrame: ScreenFrame?,
    isLocalScreenSharing: Boolean,
    canControl: Boolean,
    onStartScreenShare: () -> Unit,
    onStopScreenShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val decodedBitmap = remember(screenFrame?.frameBase64, screenFrame?.sequence) {
        val b64 = screenFrame?.frameBase64
        if (b64.isNullOrBlank() || !screenFrame.active) {
            null
        } else {
            try {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }

    Box(
        modifier = modifier.background(Color(0xFF0A0C14)),
        contentAlignment = Alignment.Center
    ) {
        if (decodedBitmap != null && screenFrame?.active == true) {
            Image(
                bitmap = decodedBitmap,
                contentDescription = "Live screen share from ${screenFrame.sharerName}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${screenFrame.sharerName} • LIVE SCREEN",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isLocalScreenSharing) {
                OutlinedButton(
                    onClick = onStopScreenShare,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.72f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .testTag("stop_screen_share_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.StopScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Stop Sharing")
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(20.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Cast,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (isLocalScreenSharing) "Capturing your screen..." else "Screen Share Stage",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (canControl) {
                        "Broadcast your Android screen live to everyone in this room."
                    } else {
                        "Waiting for the host to start screen sharing."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (canControl) {
                    Spacer(Modifier.height(12.dp))
                    if (isLocalScreenSharing) {
                        Button(
                            onClick = onStopScreenShare,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("stop_screen_share_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.StopScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Stop Screen Cast")
                        }
                    } else {
                        Button(
                            onClick = onStartScreenShare,
                            modifier = Modifier.testTag("start_screen_share_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Share My Screen")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingReactionsOverlay(
    reactions: List<FloatingReaction>,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        reactions.forEach { reaction ->
            val progress = remember(reaction.id) { Animatable(0f) }
            LaunchedEffect(reaction.id) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1900, easing = FastOutSlowInEasing)
                )
            }
            val yOffsetDp = (-140f * progress.value).dp
            val alpha = (1f - (progress.value * progress.value)).coerceIn(0f, 1f)
            Text(
                text = reaction.emoji,
                fontSize = 28.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = (18 + (reaction.offsetXFraction * 56)).dp, bottom = 14.dp)
                    .offset { IntOffset(0, yOffsetDp.roundToPx()) }
                    .alpha(alpha)
            )
        }
    }
}

private fun buildYouTubePlayerHtml(videoId: String): String = """
<!DOCTYPE html>
<html>
<head>
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
  <style>
    html, body, #player { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
  </style>
</head>
<body>
  <div id="player"></div>
  <script src="https://www.youtube.com/iframe_api"></script>
  <script>
    var player;
    function onYouTubeIframeAPIReady() {
      player = new YT.Player('player', {
        width: '100%',
        height: '100%',
        videoId: '$videoId',
        playerVars: {
          playsinline: 1,
          enablejsapi: 1,
          rel: 0,
          modestbranding: 1,
          origin: 'https://www.youtube.com'
        },
        events: {
          onReady: function() {
            if (window.SyncBridge) SyncBridge.onReady();
            setInterval(function() {
              if (player && typeof player.getCurrentTime === 'function' && window.SyncBridge) {
                SyncBridge.onTimeTick(player.getCurrentTime() || 0);
              }
            }, 600);
          },
          onStateChange: function(e) {
            if (window.SyncBridge && player && typeof player.getCurrentTime === 'function') {
              SyncBridge.onStateChange(e.data, player.getCurrentTime() || 0);
            }
          },
          onError: function(e) {
            if (window.SyncBridge) SyncBridge.onPlayerError(e.data || 150);
          }
        }
      });
    }
    window.syncPlay = function() {
      if (player && typeof player.playVideo === 'function') player.playVideo();
    };
    window.syncPause = function() {
      if (player && typeof player.pauseVideo === 'function') player.pauseVideo();
    };
    window.syncSeek = function(sec) {
      if (player && typeof player.seekTo === 'function') player.seekTo(sec, true);
    };
    window.syncRate = function(rate) {
      if (player && typeof player.setPlaybackRate === 'function') player.setPlaybackRate(rate);
    };
    window.loadStageVideo = function(id) {
      if (player && typeof player.loadVideoById === 'function') player.loadVideoById(id);
    };
  </script>
</body>
</html>
""".trimIndent()

private fun buildHtml5VideoPlayerHtml(videoUrl: String): String {
    val safeUrl = videoUrl.replace("'", "%27")
    return """
<!DOCTYPE html>
<html>
<head>
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
  <style>
    html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; display: flex; align-items: center; justify-content: center; overflow: hidden; }
    video { width: 100%; height: 100%; object-fit: contain; background: #000; }
  </style>
</head>
<body>
  <video id="vid" src="$safeUrl" controls playsinline preload="metadata"></video>
  <script>
    var vid = document.getElementById('vid');
    vid.addEventListener('loadedmetadata', function() {
      if (window.VideoBridge) VideoBridge.onReady();
    });
    vid.addEventListener('play', function() {
      if (window.VideoBridge) VideoBridge.onStateChange(true, vid.currentTime || 0);
    });
    vid.addEventListener('pause', function() {
      if (window.VideoBridge) VideoBridge.onStateChange(false, vid.currentTime || 0);
    });
    vid.addEventListener('seeked', function() {
      if (window.VideoBridge) VideoBridge.onStateChange(!vid.paused, vid.currentTime || 0);
    });
    setInterval(function() {
      if (window.VideoBridge && !vid.paused) {
        VideoBridge.onTimeTick(vid.currentTime || 0);
      }
    }, 600);
    window.syncVideoPlay = function() { vid.play().catch(function(){}); };
    window.syncVideoPause = function() { vid.pause(); };
    window.syncVideoSeek = function(sec) { vid.currentTime = sec; };
    window.syncVideoRate = function(rate) { vid.playbackRate = rate; };
  </script>
</body>
</html>
""".trimIndent()
}
