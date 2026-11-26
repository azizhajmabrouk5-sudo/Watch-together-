package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChatMessage
import com.example.model.ControlMode
import com.example.model.MediaPreset
import com.example.model.MessageType
import com.example.model.PlaybackState
import com.example.model.QueueItem
import com.example.model.RoomParticipant
import com.example.model.RoomStatus
import com.example.model.SavedMediaItem
import com.example.model.ScreenFrame
import com.example.model.SourceType
import com.example.model.WatchRoom
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class SyncStageRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logAndRethrowFirestoreErrors(
        uid: String,
        opType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, opType, path)
        }
        throw error
    }

    // --- Real-Time Observation Flows ---

    fun observeUserRooms(userId: String): Flow<List<WatchRoom>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeRoom(roomId: String): Flow<WatchRoom?> = flow {
        val uid = requireUserId()
        require(isValidDocId(roomId)) { "Invalid room code" }
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            WatchRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .logAndRethrowFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeMessages(roomId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        require(isValidDocId(roomId)) { "Invalid room code" }
        val path = "rooms/$roomId/messages"
        emitAll(
            db.collection("rooms").document(roomId).collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeQueue(roomId: String, userId: String): Flow<List<QueueItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        require(isValidDocId(roomId)) { "Invalid room code" }
        val path = "rooms/$roomId/queue"
        emitAll(
            db.collection("rooms").document(roomId).collection("queue")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        QueueItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<QueueItem> { it.orderIndex }
                            .thenBy { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .logAndRethrowFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeParticipants(roomId: String, userId: String): Flow<List<RoomParticipant>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        require(isValidDocId(roomId)) { "Invalid room code" }
        val path = "rooms/$roomId/participants"
        emitAll(
            db.collection("rooms").document(roomId).collection("participants")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RoomParticipant::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.displayName.lowercase() }
                }
                .logAndRethrowFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeScreenFrame(roomId: String): Flow<ScreenFrame?> = flow {
        val uid = requireUserId()
        require(isValidDocId(roomId)) { "Invalid room code" }
        val path = "rooms/$roomId/screenFeed/latest"
        emitAll(
            db.collection("rooms").document(roomId)
                .collection("screenFeed").document("latest")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            ScreenFrame::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .logAndRethrowFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeSavedMedia(userId: String): Flow<List<SavedMediaItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/savedMedia"
        emitAll(
            db.collection("users").document(userId).collection("savedMedia")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedMediaItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    // --- Mutations ---

    suspend fun ensureUserProfile(
        displayName: String,
        photoUrl: String?
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Stage Guest" }.take(60)
            val safePhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) updates["photoUrl"] = safePhoto
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createRoom(
        title: String,
        hostName: String,
        hostPhotoUrl: String?,
        sourceType: SourceType,
        sourceUrl: String,
        sourceTitle: String,
        controlMode: ControlMode
    ): Result<String> {
        var path = "rooms"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "Watch Party" }.take(80)
            val cleanHostName = hostName.trim().ifBlank { "Host" }.take(60)
            val cleanUrl = sourceUrl.trim().take(1000)
            val cleanSourceTitle = sourceTitle.trim().ifBlank { sourceType.label }.take(140)

            var roomId = generateRoomCode()
            for (attempt in 0 until 3) {
                val existing = db.collection("rooms").document(roomId).get().await()
                if (!existing.exists()) break
                roomId = generateRoomCode()
            }

            val roomRef = db.collection("rooms").document(roomId)
            path = roomRef.path

            val members = listOf(uid)
            val roomPayload = mapOf(
                "title" to cleanTitle,
                "hostId" to uid,
                "hostName" to cleanHostName,
                "sourceType" to sourceType.wireValue,
                "sourceUrl" to cleanUrl,
                "sourceTitle" to cleanSourceTitle,
                "playbackState" to PlaybackState.PAUSED.wireValue,
                "positionMs" to 0L,
                "playbackRate" to 1.0,
                "webScrollY" to 0L,
                "controlMode" to controlMode.wireValue,
                "status" to RoomStatus.ACTIVE.wireValue,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(roomPayload).await()

            syncParticipantPresenceInternal(roomId, uid, cleanHostName, hostPhotoUrl, false, members)
            sendMessageInternal(
                roomId = roomId,
                uid = uid,
                senderName = cleanHostName,
                senderPhotoUrl = hostPhotoUrl,
                text = "Stage ready! Share invite code $roomId with friends.",
                messageType = MessageType.SYSTEM,
                reactionEmoji = null,
                memberUids = members
            )

            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(
        rawCode: String,
        displayName: String,
        photoUrl: String?
    ): Result<WatchRoom> {
        val code = rawCode.trim().uppercase()
        var path = "rooms/$code"
        return try {
            val uid = requireUserId()
            require(isValidDocId(code) && code.length >= 4) {
                "Enter a valid invite code (4–32 letters/numbers)."
            }
            val cleanName = displayName.trim().ifBlank { "Friend" }.take(60)
            val roomRef = db.collection("rooms").document(code)
            path = roomRef.path

            val snapshot = roomRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalStateException("No watch room found for code $code"))
            }
            val room = snapshot.toObject(
                WatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Unable to load room $code"))

            if (room.parsedStatus == RoomStatus.ENDED) {
                return Result.failure(IllegalStateException("This watch party has already ended."))
            }

            val updatedMembers = if (uid in room.memberUids) {
                room.memberUids
            } else {
                if (room.memberUids.size >= 25) {
                    return Result.failure(IllegalStateException("Room is full (25 participants max)."))
                }
                roomRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                (room.memberUids + uid).distinct()
            }

            syncParticipantPresenceInternal(code, uid, cleanName, photoUrl, false, updatedMembers)
            if (uid !in room.memberUids) {
                sendMessageInternal(
                    roomId = code,
                    uid = uid,
                    senderName = cleanName,
                    senderPhotoUrl = photoUrl,
                    text = "$cleanName joined the watch party",
                    messageType = MessageType.SYSTEM,
                    reactionEmoji = null,
                    memberUids = updatedMembers
                )
            }

            Result.success(room.copy(memberUids = updatedMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String, hostId: String, displayName: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(isValidDocId(roomId)) { "Invalid room code" }
            if (uid == hostId) {
                return Result.success(Unit)
            }
            db.collection("rooms").document(roomId).collection("participants").document(uid)
                .delete().await()
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endRoom(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            require(isValidDocId(roomId)) { "Invalid room code" }
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "status" to RoomStatus.ENDED.wireValue,
                    "playbackState" to PlaybackState.PAUSED.wireValue,
                    "screenSharingUid" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePlayback(
        roomId: String,
        playbackState: PlaybackState,
        positionMs: Long,
        playbackRate: Double = 1.0
    ): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            require(isValidDocId(roomId)) { "Invalid room code" }
            val clampedPos = positionMs.coerceIn(0L, 86_400_000L)
            val clampedRate = playbackRate.coerceIn(0.25, 4.0)
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "playbackState" to playbackState.wireValue,
                    "positionMs" to clampedPos,
                    "playbackRate" to clampedRate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStageSource(
        roomId: String,
        sourceType: SourceType,
        sourceUrl: String,
        sourceTitle: String,
        playbackState: PlaybackState = PlaybackState.PLAYING,
        positionMs: Long = 0L,
        screenSharingUid: String? = null
    ): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            require(isValidDocId(roomId)) { "Invalid room code" }
            val updates = mutableMapOf<String, Any>(
                "sourceType" to sourceType.wireValue,
                "sourceUrl" to sourceUrl.trim().take(1000),
                "sourceTitle" to sourceTitle.trim().ifBlank { sourceType.label }.take(140),
                "playbackState" to playbackState.wireValue,
                "positionMs" to positionMs.coerceIn(0L, 86_400_000L),
                "webScrollY" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (screenSharingUid != null && screenSharingUid.isNotBlank()) {
                updates["screenSharingUid"] = screenSharingUid.take(128)
            } else {
                updates["screenSharingUid"] = FieldValue.delete()
            }
            db.collection("rooms").document(roomId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWebScroll(roomId: String, scrollY: Long): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            require(isValidDocId(roomId)) { "Invalid room code" }
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "webScrollY" to scrollY.coerceIn(0L, 1_000_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateControlMode(roomId: String, controlMode: ControlMode): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            require(isValidDocId(roomId)) { "Invalid room code" }
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "controlMode" to controlMode.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        roomId: String,
        senderName: String,
        senderPhotoUrl: String?,
        text: String,
        messageType: MessageType = MessageType.TEXT,
        reactionEmoji: String? = null,
        memberUids: List<String>
    ): Result<Unit> {
        var path = "rooms/$roomId/messages"
        return try {
            val uid = requireUserId()
            require(isValidDocId(roomId)) { "Invalid room code" }
            val cleanText = text.trim().take(500)
            require(cleanText.isNotBlank()) { "Message cannot be empty" }
            val safeMembers = (memberUids + uid).distinct().take(25)
            path = sendMessageInternal(
                roomId = roomId,
                uid = uid,
                senderName = senderName.trim().ifBlank { "Guest" }.take(60),
                senderPhotoUrl = senderPhotoUrl,
                text = cleanText,
                messageType = messageType,
                reactionEmoji = reactionEmoji,
                memberUids = safeMembers
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun sendMessageInternal(
        roomId: String,
        uid: String,
        senderName: String,
        senderPhotoUrl: String?,
        text: String,
        messageType: MessageType,
        reactionEmoji: String?,
        memberUids: List<String>
    ): String {
        val docRef = db.collection("rooms").document(roomId).collection("messages").document()
        val safePhoto = senderPhotoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        val safeEmoji = reactionEmoji?.trim()?.takeIf { it.isNotBlank() }?.take(16)
        val payload = mapOf(
            "roomId" to roomId,
            "senderId" to uid,
            "senderName" to senderName,
            "senderPhotoUrl" to safePhoto,
            "text" to text,
            "messageType" to messageType.wireValue,
            "reactionEmoji" to safeEmoji,
            "memberUids" to memberUids,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        docRef.set(payload).await()
        return docRef.path
    }

    suspend fun addToQueue(
        roomId: String,
        addedByName: String,
        title: String,
        sourceType: SourceType,
        sourceUrl: String,
        thumbnailUrl: String?,
        orderIndex: Long,
        memberUids: List<String>
    ): Result<Unit> {
        var path = "rooms/$roomId/queue"
        return try {
            val uid = requireUserId()
            require(isValidDocId(roomId)) { "Invalid room code" }
            require(sourceType != SourceType.SCREEN) { "Screen share cannot be queued" }
            val cleanUrl = sourceUrl.trim().take(1000)
            require(cleanUrl.isNotBlank()) { "Media URL is required" }
            val safeMembers = (memberUids + uid).distinct().take(25)
            val safeThumb = thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            val docRef = db.collection("rooms").document(roomId).collection("queue").document()
            path = docRef.path
            val payload = mapOf(
                "roomId" to roomId,
                "addedByUid" to uid,
                "addedByName" to addedByName.trim().ifBlank { "Friend" }.take(60),
                "title" to title.trim().ifBlank { cleanUrl }.take(140),
                "sourceType" to sourceType.wireValue,
                "sourceUrl" to cleanUrl,
                "thumbnailUrl" to safeThumb,
                "orderIndex" to orderIndex.coerceAtLeast(0L),
                "memberUids" to safeMembers,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFromQueue(roomId: String, queueItemId: String): Result<Unit> {
        val path = "rooms/$roomId/queue/$queueItemId"
        return try {
            requireUserId()
            require(isValidDocId(roomId) && isValidDocId(queueItemId)) { "Invalid identifier" }
            db.collection("rooms").document(roomId).collection("queue").document(queueItemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncParticipantPresence(
        roomId: String,
        displayName: String,
        photoUrl: String?,
        sharingScreen: Boolean,
        memberUids: List<String>
    ): Result<Unit> {
        var path = "rooms/$roomId/participants"
        return try {
            val uid = requireUserId()
            require(isValidDocId(roomId)) { "Invalid room code" }
            val safeMembers = (memberUids + uid).distinct().take(25)
            path = syncParticipantPresenceInternal(
                roomId = roomId,
                uid = uid,
                displayName = displayName.trim().ifBlank { "Friend" }.take(60),
                photoUrl = photoUrl,
                sharingScreen = sharingScreen,
                memberUids = safeMembers
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncParticipantPresenceInternal(
        roomId: String,
        uid: String,
        displayName: String,
        photoUrl: String?,
        sharingScreen: Boolean,
        memberUids: List<String>
    ): String {
        val docRef = db.collection("rooms").document(roomId)
            .collection("participants").document(uid)
        val safePhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        val snapshot = docRef.get().await()
        if (snapshot.exists()) {
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName,
                "sharingScreen" to sharingScreen,
                "memberUids" to memberUids,
                "lastActiveAt" to FieldValue.serverTimestamp()
            )
            if (safePhoto != null) updates["photoUrl"] = safePhoto
            docRef.update(updates).await()
        } else {
            val payload = mapOf(
                "roomId" to roomId,
                "userId" to uid,
                "displayName" to displayName,
                "photoUrl" to safePhoto,
                "sharingScreen" to sharingScreen,
                "memberUids" to memberUids,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
        }
        return docRef.path
    }

    suspend fun publishScreenFrame(
        roomId: String,
        sharerName: String,
        frameBase64: String,
        width: Int,
        height: Int,
        sequence: Long,
        active: Boolean
    ): Result<Unit> {
        val path = "rooms/$roomId/screenFeed/latest"
        return try {
            val uid = requireUserId()
            require(isValidDocId(roomId)) { "Invalid room code" }
            require(frameBase64.length <= 450_000) { "Frame payload too large" }
            val docRef = db.collection("rooms").document(roomId)
                .collection("screenFeed").document("latest")
            val payload = mapOf(
                "roomId" to roomId,
                "sharerId" to uid,
                "sharerName" to sharerName.trim().ifBlank { "Host" }.take(60),
                "frameBase64" to frameBase64,
                "frameWidth" to width.coerceIn(1, 1920),
                "frameHeight" to height.coerceIn(1, 1920),
                "sequence" to sequence.coerceAtLeast(0L),
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun importGuestMedia(items: List<MediaPreset>): Result<Int> {
        var path = "users/unauthenticated/savedMedia"
        return try {
            val uid = requireUserId()
            val validItems = items.filter { it.sourceType != SourceType.SCREEN && it.sourceUrl.isNotBlank() }
            if (validItems.isEmpty()) return Result.success(0)

            val colRef = db.collection("users").document(uid).collection("savedMedia")
            path = colRef.path
            var importedCount = 0
            validItems.take(25).forEach { item ->
                val docRef = colRef.document()
                val payload = mapOf(
                    "title" to item.title.trim().ifBlank { item.sourceType.label }.take(140),
                    "sourceType" to item.sourceType.wireValue,
                    "sourceUrl" to item.sourceUrl.trim().take(1000),
                    "thumbnailUrl" to item.thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                importedCount += 1
            }
            Result.success(importedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeSavedMedia(itemId: String): Result<Unit> {
        var path = "users/unauthenticated/savedMedia/$itemId"
        return try {
            val uid = requireUserId()
            require(isValidDocId(itemId)) { "Invalid item ID" }
            val docRef = db.collection("users").document(uid).collection("savedMedia").document(itemId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun isValidDocId(id: String): Boolean =
        id.isNotEmpty() && id.length <= 128 && id.all { it.isLetterOrDigit() || it == '_' || it == '-' }

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }
}
