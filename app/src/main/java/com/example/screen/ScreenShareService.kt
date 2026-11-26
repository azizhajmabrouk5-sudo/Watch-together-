package com.example.screen

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.Base64
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream

data class CapturedScreenFrame(
    val roomId: String,
    val base64Jpeg: String,
    val width: Int,
    val height: Int,
    val sequence: Long
)

object ScreenShareBus {
    private val _isSharing = MutableStateFlow(false)
    val isSharing = _isSharing.asStateFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId = _activeRoomId.asStateFlow()

    private val _frames = MutableSharedFlow<CapturedScreenFrame>(extraBufferCapacity = 2)
    val frames = _frames.asSharedFlow()

    internal fun setSharing(sharing: Boolean, roomId: String?) {
        _isSharing.value = sharing
        _activeRoomId.value = if (sharing) roomId else null
    }

    internal fun emitFrame(frame: CapturedScreenFrame) {
        _frames.tryEmit(frame)
    }
}

class ScreenShareService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null

    private var roomId: String = ""
    private var lastEmitMs: Long = 0L
    private var sequence: Long = 0L

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.i(TAG, "MediaProjection stopped by system")
            stopCaptureAndSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopCaptureAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val dataIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_DATA_INTENT)
                }
                val targetRoomId = intent.getStringExtra(EXTRA_ROOM_ID).orEmpty()

                if (resultCode != Activity.RESULT_OK || dataIntent == null || targetRoomId.isBlank()) {
                    Log.w(TAG, "Missing MediaProjection permission data; stopping service")
                    stopCaptureAndSelf()
                    return START_NOT_STICKY
                }

                roomId = targetRoomId
                startForegroundCompat()
                startProjection(resultCode, dataIntent)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Watch Together Screen Sharing",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active while sharing your screen with a Watch Together room"
            }
            manager?.createNotificationChannel(channel)
        }

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Watch Together Screen Cast Active")
            .setContentText("Sharing your screen live to room $roomId")
            .setSmallIcon(R.drawable.ic_cast_notification)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startProjection(resultCode: Int, data: Intent) {
        try {
            cleanupProjection()
            val projectionManager = getSystemService(MediaProjectionManager::class.java)
            val projection = projectionManager?.getMediaProjection(resultCode, data)
            if (projection == null) {
                stopCaptureAndSelf()
                return
            }
            mediaProjection = projection

            val thread = HandlerThread("SyncStageScreenCapture").apply { start() }
            captureThread = thread
            val handler = Handler(thread.looper)
            captureHandler = handler

            projection.registerCallback(projectionCallback, handler)

            val (captureWidth, captureHeight, densityDpi) = resolveCaptureMetrics()
            val reader = ImageReader.newInstance(captureWidth, captureHeight, PixelFormat.RGBA_8888, 2)
            imageReader = reader

            reader.setOnImageAvailableListener({ imgReader ->
                val image = try {
                    imgReader.acquireLatestImage()
                } catch (_: Exception) {
                    null
                } ?: return@setOnImageAvailableListener

                try {
                    val now = System.currentTimeMillis()
                    if (now - lastEmitMs < FRAME_INTERVAL_MS) {
                        return@setOnImageAvailableListener
                    }
                    lastEmitMs = now

                    val plane = image.planes.firstOrNull() ?: return@setOnImageAvailableListener
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * image.width

                    val rawBitmap = Bitmap.createBitmap(
                        image.width + rowPadding / pixelStride,
                        image.height,
                        Bitmap.Config.ARGB_8888
                    )
                    rawBitmap.copyPixelsFromBuffer(buffer)

                    val croppedBitmap = Bitmap.createBitmap(rawBitmap, 0, 0, image.width, image.height)
                    if (croppedBitmap != rawBitmap) rawBitmap.recycle()

                    val outStream = ByteArrayOutputStream()
                    croppedBitmap.compress(Bitmap.CompressFormat.JPEG, 54, outStream)
                    val w = croppedBitmap.width
                    val h = croppedBitmap.height
                    croppedBitmap.recycle()

                    val bytes = outStream.toByteArray()
                    val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    if (encoded.length <= 420_000) {
                        sequence += 1L
                        ScreenShareBus.emitFrame(
                            CapturedScreenFrame(
                                roomId = roomId,
                                base64Jpeg = encoded,
                                width = w,
                                height = h,
                                sequence = sequence
                            )
                        )
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Frame capture error: ${e.message}")
                } finally {
                    image.close()
                }
            }, handler)

            virtualDisplay = projection.createVirtualDisplay(
                "SyncStageCast",
                captureWidth,
                captureHeight,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler
            )
            ScreenShareBus.setSharing(true, roomId)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaProjection", e)
            stopCaptureAndSelf()
        }
    }

    private fun resolveCaptureMetrics(): Triple<Int, Int, Int> {
        val windowManager = getSystemService(WindowManager::class.java)
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager?.defaultDisplay?.getRealMetrics(metrics)
        val rawWidth = metrics.widthPixels.takeIf { it > 0 } ?: 1080
        val rawHeight = metrics.heightPixels.takeIf { it > 0 } ?: 1920
        val density = metrics.densityDpi.takeIf { it > 0 } ?: DisplayMetrics.DENSITY_HIGH

        val maxDim = 480
        val scale = if (rawWidth >= rawHeight) {
            maxDim.toFloat() / rawWidth.toFloat()
        } else {
            maxDim.toFloat() / rawHeight.toFloat()
        }.coerceAtMost(1f)

        val w = (rawWidth * scale).toInt().coerceAtLeast(160)
        val h = (rawHeight * scale).toInt().coerceAtLeast(160)
        return Triple(w, h, density)
    }

    private fun cleanupProjection() {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {}
        virtualDisplay = null

        try {
            imageReader?.close()
        } catch (_: Exception) {}
        imageReader = null

        try {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        } catch (_: Exception) {}
        mediaProjection = null

        captureThread?.quitSafely()
        captureThread = null
        captureHandler = null
    }

    private fun stopCaptureAndSelf() {
        cleanupProjection()
        ScreenShareBus.setSharing(false, null)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        cleanupProjection()
        ScreenShareBus.setSharing(false, null)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ScreenShareService"
        private const val CHANNEL_ID = "syncstage_screen_share"
        private const val NOTIFICATION_ID = 4092
        private const val FRAME_INTERVAL_MS = 1400L

        const val ACTION_START = "com.example.screen.ACTION_START"
        const val ACTION_STOP = "com.example.screen.ACTION_STOP"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_DATA_INTENT = "extra_data_intent"
        const val EXTRA_ROOM_ID = "extra_room_id"

        fun startIntent(context: Context, roomId: String, resultCode: Int, data: Intent): Intent =
            Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ROOM_ID, roomId)
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA_INTENT, data)
            }

        fun stopIntent(context: Context): Intent =
            Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_STOP
            }
    }
}
