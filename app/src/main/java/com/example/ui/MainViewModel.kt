package com.example.ui

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DirectChat
import com.example.data.DirectMessage
import com.example.data.FamilyGroup
import com.example.data.GiftItem
import com.example.data.GreedySlot
import com.example.data.MedalSpec
import com.example.data.PublicProfile
import com.example.data.RocketTierSpec
import com.example.data.RoomMessage
import com.example.data.RoomSeat
import com.example.data.StoreItemSpec
import com.example.data.SupportTicket
import com.example.data.UserNotification
import com.example.data.UserPrivate
import com.example.data.VipTierSpec
import com.example.data.VoiceRoom
import com.example.data.WalletPackage
import com.example.data.WalletTransaction
import com.example.data.ZikuCatalog
import com.example.data.ZikuRepository
import com.example.data.formatIndianCoins
import com.example.voice.NoOpVoiceEngineController
import com.example.voice.VoiceConnectionState
import com.example.voice.VoiceEngineController
import com.example.voice.VoiceServerConfig
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.exp
import kotlin.random.Random

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class RocketLaunchEvent(
    val id: Long = System.currentTimeMillis(),
    val senderName: String,
    val giftName: String,
    val giftEmoji: String,
    val coins: Long,
    val recipientName: String,
    val tierLevel: Int = 0
)

data class GiftCelebrationEvent(
    val id: Long = System.nanoTime(),
    val gift: GiftItem,
    val senderName: String,
    val recipientName: String,
    val comboCount: Int
)

data class ActiveLuckyComboState(
    val gift: GiftItem,
    val recipientName: String,
    val comboCount: Int,
    val remainingMillis: Long
)

data class RoomEffectsSettings(
    val giftBannerStripEnabled: Boolean = true,
    val giftAnimationsEnabled: Boolean = true,
    val rocketEffectsEnabled: Boolean = true,
    val roomSoundsEnabled: Boolean = true
) {
    val anyVisualEffectEnabled: Boolean
        get() = giftBannerStripEnabled || giftAnimationsEnabled || rocketEffectsEnabled
}

data class GiftBannerStripEvent(
    val id: Long = System.nanoTime(),
    val senderName: String,
    val recipientName: String,
    val giftName: String,
    val giftEmoji: String,
    val coins: Long,
    val comboCount: Int = 1,
    val isRocket: Boolean = false
)

enum class RoomGameMode {
    LUCKY_FRUIT,
    GREEDY,
    ROCKET_CRASH
}

enum class GreedyPhase {
    BETTING,
    SPINNING,
    RESULT
}

data class GreedyGameState(
    val roundNumber: Int = 1,
    val remainingSeconds: Int = 30,
    val phase: GreedyPhase = GreedyPhase.BETTING,
    val bets: Map<String, Long> = emptyMap(),
    val selectedChip: Long = ZikuCatalog.greedyChipOptions.first(),
    val isAllInSelected: Boolean = false,
    val highlightedSlotIndex: Int = -1,
    val winningSlot: GreedySlot? = null,
    val lastWonCoins: Long = 0L,
    val lastLostCoins: Long = 0L,
    val todayWinCoins: Long = 0L,
    val totalWageredCoins: Long = 0L,
    val displayCoinsOverride: Long? = null,
    val recentHistory: List<GreedySlot> = listOf(
        ZikuCatalog.greedySlots[4],
        ZikuCatalog.greedySlots[4],
        ZikuCatalog.greedySlots[7],
        ZikuCatalog.greedySlots[5],
        ZikuCatalog.greedySlots[3],
        ZikuCatalog.greedySlots[0],
        ZikuCatalog.greedySlots[5],
        ZikuCatalog.greedySlots[1]
    )
) {
    fun effectiveAvailableCoins(firestoreCoins: Long): Long =
        displayCoinsOverride ?: (firestoreCoins - bets.values.sum()).coerceAtLeast(0L)
}

data class LuckyFruitGameState(
    val roundNumber: Int = 1,
    val remainingSeconds: Int = 30,
    val phase: GreedyPhase = GreedyPhase.BETTING,
    val bets: Map<String, Long> = emptyMap(),
    val selectedChip: Long = ZikuCatalog.greedyChipOptions.first(),
    val isAllInSelected: Boolean = false,
    val highlightedBoardKey: String = "",
    val winningSlot: GreedySlot? = null,
    val winningBonusLabel: String? = null,
    val lastWonCoins: Long = 0L,
    val lastLostCoins: Long = 0L,
    val todayWinCoins: Long = 0L,
    val totalWageredCoins: Long = 0L,
    val displayCoinsOverride: Long? = null,
    val recentHistory: List<GreedySlot> = listOf(
        ZikuCatalog.luckyFruitSlots[3],
        ZikuCatalog.luckyFruitSlots[4],
        ZikuCatalog.luckyFruitSlots[2],
        ZikuCatalog.luckyFruitSlots[2],
        ZikuCatalog.luckyFruitSlots[2],
        ZikuCatalog.luckyFruitSlots[6],
        ZikuCatalog.luckyFruitSlots[4],
        ZikuCatalog.luckyFruitSlots[1]
    )
) {
    fun effectiveAvailableCoins(firestoreCoins: Long): Long =
        displayCoinsOverride ?: (firestoreCoins - bets.values.sum()).coerceAtLeast(0L)
}

enum class CrashPhase {
    BETTING,
    FLYING,
    CRASHED
}

data class RocketCrashState(
    val roundNumber: Int = 1,
    val remainingSeconds: Int = 10,
    val phase: CrashPhase = CrashPhase.BETTING,
    val betCoins: Long = 0L,
    val selectedChip: Long = ZikuCatalog.greedyChipOptions.first(),
    val isAllInSelected: Boolean = false,
    val autoCashout: Double? = null,
    val currentMultiplier: Double = 1.00,
    val crashTargetMultiplier: Double = 28.40,
    val cashedOutMultiplier: Double? = null,
    val wonCoins: Long = 0L,
    val lostCoins: Long = 0L,
    val displayCoinsOverride: Long? = null,
    val recentCrashes: List<Double> = listOf(24.60, 38.15, 21.40, 46.80, 31.25)
) {
    fun effectiveAvailableCoins(firestoreCoins: Long): Long =
        displayCoinsOverride ?: (firestoreCoins - betCoins).coerceAtLeast(0L)
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: ZikuRepository,
    private val currentUserId: String,
    private val voiceEngine: VoiceEngineController = NoOpVoiceEngineController()
) : ViewModel() {

    val voiceConnectionState: StateFlow<VoiceConnectionState> = voiceEngine.connectionState
    val voiceActiveSpeakers: StateFlow<Set<String>> = voiceEngine.activeSpeakers
    val voiceServerConfig: StateFlow<VoiceServerConfig> = voiceEngine.serverConfig

    private val _selectedRoomId = MutableStateFlow<String?>(null)
    val selectedRoomId: StateFlow<String?> = _selectedRoomId.asStateFlow()

    private val _isRoomMinimized = MutableStateFlow(false)
    val isRoomMinimized: StateFlow<Boolean> = _isRoomMinimized.asStateFlow()

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    private val _rocketEvent = MutableStateFlow<RocketLaunchEvent?>(null)
    val rocketEvent: StateFlow<RocketLaunchEvent?> = _rocketEvent.asStateFlow()

    private val _giftCelebration = MutableStateFlow<GiftCelebrationEvent?>(null)
    val giftCelebration: StateFlow<GiftCelebrationEvent?> = _giftCelebration.asStateFlow()

    private val _activeLuckyCombo = MutableStateFlow<ActiveLuckyComboState?>(null)
    val activeLuckyCombo: StateFlow<ActiveLuckyComboState?> = _activeLuckyCombo.asStateFlow()

    private val _roomEffectsSettings = MutableStateFlow(RoomEffectsSettings())
    val roomEffectsSettings: StateFlow<RoomEffectsSettings> = _roomEffectsSettings.asStateFlow()

    private val _giftBannerStripEvent = MutableStateFlow<GiftBannerStripEvent?>(null)
    val giftBannerStripEvent: StateFlow<GiftBannerStripEvent?> = _giftBannerStripEvent.asStateFlow()

    private val _selectedGameMode = MutableStateFlow(RoomGameMode.LUCKY_FRUIT)
    val selectedGameMode: StateFlow<RoomGameMode> = _selectedGameMode.asStateFlow()

    private val _luckyFruitState = MutableStateFlow(LuckyFruitGameState())
    val luckyFruitState: StateFlow<LuckyFruitGameState> = _luckyFruitState.asStateFlow()

    private val _greedyState = MutableStateFlow(GreedyGameState())
    val greedyState: StateFlow<GreedyGameState> = _greedyState.asStateFlow()

    private val _crashState = MutableStateFlow(RocketCrashState())
    val crashState: StateFlow<RocketCrashState> = _crashState.asStateFlow()

    private val _userSyncError = MutableStateFlow<String?>(null)
    val userSyncError: StateFlow<String?> = _userSyncError.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private var luckyFruitLoopJob: Job? = null
    private var greedyLoopJob: Job? = null
    private var crashLoopJob: Job? = null
    private var activeCrashSettlementJob: Job? = null
    private var comboExpiryJob: Job? = null
    private var crashCoinsAtFlightStart: Long = 0L
    private val inFlightGiftCoins = AtomicLong(0L)

    private fun <T> Flow<T>.toUiStateFlow(tag: String, fallbackMsg: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w("MainVM:$tag", fallbackMsg, root)
                emit(UiState.Error(root.message ?: fallbackMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userState: StateFlow<UiState<UserPrivate?>> =
        repository.observeUserPrivate().toUiStateFlow("User", "Failed to load profile")

    val roomsState: StateFlow<UiState<List<VoiceRoom>>> =
        repository.observeActiveRooms().toUiStateFlow("Rooms", "Failed to load rooms")

    val searchableProfilesState: StateFlow<UiState<List<PublicProfile>>> =
        repository.observeSearchableProfiles().toUiStateFlow("Profiles", "Failed to load directory")

    val directChatsState: StateFlow<UiState<List<DirectChat>>> =
        repository.observeDirectChats().toUiStateFlow("Chats", "Failed to load chats")

    val notificationsState: StateFlow<UiState<List<UserNotification>>> =
        repository.observeNotifications().toUiStateFlow("Notifs", "Failed to load notifications")

    val supportTicketsState: StateFlow<UiState<List<SupportTicket>>> =
        repository.observeSupportTickets().toUiStateFlow("Support", "Failed to load tickets")

    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> =
        repository.observeTransactions().toUiStateFlow("Tx", "Failed to load transactions")

    val familiesState: StateFlow<UiState<List<FamilyGroup>>> =
        repository.observeFamilies().toUiStateFlow("Families", "Failed to load families")

    val activeRoomState: StateFlow<UiState<VoiceRoom?>> =
        _selectedRoomId.flatMapLatest { roomId ->
            if (roomId == null) flowOf(null) else repository.observeRoom(roomId)
        }.toUiStateFlow("ActiveRoom", "Failed to observe room")

    val activeRoomSeatsState: StateFlow<UiState<List<RoomSeat>>> =
        _selectedRoomId.flatMapLatest { roomId ->
            if (roomId == null) flowOf(emptyList()) else repository.observeRoomSeats(roomId)
        }.toUiStateFlow("RoomSeats", "Failed to observe seats")

    val activeRoomMessagesState: StateFlow<UiState<List<RoomMessage>>> =
        _selectedRoomId.flatMapLatest { roomId ->
            if (roomId == null) flowOf(emptyList()) else repository.observeRoomMessages(roomId)
        }.toUiStateFlow("RoomMsgs", "Failed to observe chat")

    val activeDirectMessagesState: StateFlow<UiState<List<DirectMessage>>> =
        _selectedChatId.flatMapLatest { chatId ->
            if (chatId == null) flowOf(emptyList()) else repository.observeDirectMessages(chatId)
        }.toUiStateFlow("DirectMsgs", "Failed to observe messages")

    init {
        viewModelScope.launch {
            combine(
                _selectedRoomId,
                activeRoomSeatsState
            ) { roomId, seatsUi ->
                if (roomId == null) {
                    false to true
                } else {
                    val seats = (seatsUi as? UiState.Success)?.data
                    val mySeat = seats?.firstOrNull { it.occupantUid == currentUserId }
                    (mySeat != null) to (mySeat?.muted ?: true)
                }
            }
                .distinctUntilChanged()
                .collect { (isSeated, isMuted) ->
                    voiceEngine.syncMicrophone(isSeated = isSeated, isMuted = isMuted)
                }
        }
    }

    fun ensureUserInitialized(firebaseUser: FirebaseUser) {
        if (firebaseUser.uid != currentUserId) return
        viewModelScope.launch {
            _userSyncError.value = null
            var lastError: Throwable? = null
            repeat(3) { attempt ->
                val result = repository.ensureUserInitialized(firebaseUser)
                if (result.isSuccess) {
                    _userSyncError.value = null
                    return@launch
                }
                lastError = result.exceptionOrNull()
                if (attempt < 2) delay(700L * (attempt + 1))
            }
            val msg = lastError?.message ?: "Account sync failed"
            _userSyncError.value = msg
            _toastEvents.tryEmit(msg)
        }
    }

    fun selectGameMode(mode: RoomGameMode) {
        _selectedGameMode.value = mode
    }

    fun enterRoom(roomId: String) {
        _isRoomMinimized.value = false
        if (_selectedRoomId.value == roomId &&
            luckyFruitLoopJob?.isActive == true &&
            greedyLoopJob?.isActive == true &&
            crashLoopJob?.isActive == true
        ) return
        _selectedRoomId.value = roomId
        viewModelScope.launch {
            repository.ensureTwelveSeatsIfHost(roomId)
        }
        viewModelScope.launch {
            val loadedUser = (userState.value as? UiState.Success)?.data
                ?: userState.map { (it as? UiState.Success)?.data }.firstOrNull { it != null }
            if (_selectedRoomId.value == roomId) {
                val displayName = loadedUser?.displayName?.ifBlank { null }
                    ?: "Ziku ${loadedUser?.zikuId ?: currentUserId.take(6)}"
                voiceEngine.connectRoom(
                    roomId = roomId,
                    userId = currentUserId,
                    displayName = displayName,
                    canPublish = true
                )
            }
        }
        startLuckyFruitLoop(roomId)
        startGreedyLoop(roomId)
        startCrashLoop(roomId)
    }

    fun minimizeRoom() {
        if (_selectedRoomId.value != null) {
            _isRoomMinimized.value = true
        }
    }

    fun maximizeRoom() {
        if (_selectedRoomId.value != null) {
            _isRoomMinimized.value = false
        }
    }

    fun leaveRoom() {
        val leavingRoomId = _selectedRoomId.value
        _isRoomMinimized.value = false
        comboExpiryJob?.cancel()
        comboExpiryJob = null
        _activeLuckyCombo.value = null
        _giftCelebration.value = null
        _giftBannerStripEvent.value = null
        luckyFruitLoopJob?.cancel()
        luckyFruitLoopJob = null
        greedyLoopJob?.cancel()
        greedyLoopJob = null
        crashLoopJob?.cancel()
        crashLoopJob = null
        _luckyFruitState.update {
            it.copy(
                bets = emptyMap(),
                phase = GreedyPhase.BETTING,
                remainingSeconds = 30,
                highlightedBoardKey = "",
                winningSlot = null,
                winningBonusLabel = null,
                lastWonCoins = 0L,
                lastLostCoins = 0L,
                displayCoinsOverride = null
            )
        }
        _greedyState.update {
            it.copy(
                bets = emptyMap(),
                phase = GreedyPhase.BETTING,
                remainingSeconds = 30,
                highlightedSlotIndex = -1,
                winningSlot = null,
                lastWonCoins = 0L,
                lastLostCoins = 0L,
                displayCoinsOverride = null
            )
        }
        _crashState.update {
            it.copy(
                betCoins = 0L,
                phase = CrashPhase.BETTING,
                remainingSeconds = 10,
                currentMultiplier = 1.00,
                cashedOutMultiplier = null,
                wonCoins = 0L,
                lostCoins = 0L,
                displayCoinsOverride = null
            )
        }
        _selectedRoomId.value = null
        viewModelScope.launch {
            if (leavingRoomId != null) {
                repository.vacateMySeats(leavingRoomId)
            }
            voiceEngine.disconnect()
        }
    }

    fun openDirectChatScreen(chatId: String?) {
        _selectedChatId.value = chatId
    }

    fun createRoom(user: UserPrivate, title: String, country: String, category: String) {
        viewModelScope.launch {
            repository.createRoom(user, title, country, category)
                .onSuccess { roomId ->
                    _toastEvents.tryEmit("Room created! Entering party...")
                    enterRoom(roomId)
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Failed to create room") }
        }
    }

    fun toggleSeat(roomId: String, seat: RoomSeat, user: UserPrivate) {
        viewModelScope.launch {
            repository.toggleSeatOccupancy(roomId, seat, user)
                .onFailure { _toastEvents.tryEmit(it.message ?: "Seat update failed") }
        }
    }

    fun toggleMicMute(roomId: String, seat: RoomSeat) {
        viewModelScope.launch {
            repository.toggleSeatMute(roomId, seat)
                .onFailure { _toastEvents.tryEmit(it.message ?: "Mic toggle failed") }
        }
    }

    fun toggleSeatLock(roomId: String, seatIndex: Int) {
        viewModelScope.launch {
            repository.toggleSeatLock(roomId, seatIndex)
                .onSuccess { locked ->
                    _toastEvents.tryEmit(
                        if (locked) "Seat #${seatIndex + 1} locked by host."
                        else "Seat #${seatIndex + 1} unlocked."
                    )
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Seat lock failed") }
        }
    }

    fun hostSetSeatMuted(roomId: String, seatIndex: Int, muted: Boolean) {
        viewModelScope.launch {
            repository.hostSetSeatMuted(roomId, seatIndex, muted)
                .onSuccess {
                    _toastEvents.tryEmit(
                        if (muted) "Muted Seat #${seatIndex + 1}."
                        else "Unmuted Seat #${seatIndex + 1}."
                    )
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Seat mute update failed") }
        }
    }

    fun kickSeatOccupant(roomId: String, seatIndex: Int) {
        viewModelScope.launch {
            repository.kickSeatOccupant(roomId, seatIndex)
                .onSuccess { _toastEvents.tryEmit("Removed participant from Seat #${seatIndex + 1}.") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Could not remove participant") }
        }
    }

    fun updateVoiceServerConfig(liveKitUrl: String, tokenEndpoint: String, user: UserPrivate) {
        voiceEngine.updateServerConfig(liveKitUrl, tokenEndpoint)
        val roomId = _selectedRoomId.value
        if (roomId != null) {
            viewModelScope.launch {
                voiceEngine.disconnect()
                voiceEngine.connectRoom(
                    roomId = roomId,
                    userId = currentUserId,
                    displayName = user.displayName.ifBlank { "Ziku ${user.zikuId}" },
                    canPublish = true
                )
            }
        }
        _toastEvents.tryEmit(
            if (tokenEndpoint.trim().isNotEmpty()) "Voice server saved & reconnecting..."
            else "Custom voice endpoint cleared."
        )
    }

    fun retryVoiceConnection(user: UserPrivate) {
        val roomId = _selectedRoomId.value ?: return
        viewModelScope.launch {
            voiceEngine.disconnect()
            voiceEngine.connectRoom(
                roomId = roomId,
                userId = currentUserId,
                displayName = user.displayName.ifBlank { "Ziku ${user.zikuId}" },
                canPublish = true
            )
        }
    }

    fun sendRoomChat(roomId: String, user: UserPrivate, text: String) {
        viewModelScope.launch {
            repository.sendRoomChatMessage(roomId, user, text)
                .onFailure { _toastEvents.tryEmit(it.message ?: "Failed to send message") }
        }
    }

    private fun activeLuckyFruitHold(): Long = _luckyFruitState.value.let {
        if (it.phase == GreedyPhase.BETTING || it.phase == GreedyPhase.SPINNING) it.bets.values.sum() else 0L
    }

    private fun activeGreedyHold(): Long = _greedyState.value.let {
        if (it.phase == GreedyPhase.BETTING || it.phase == GreedyPhase.SPINNING) it.bets.values.sum() else 0L
    }

    private fun activeCrashHold(): Long = _crashState.value.let {
        if (it.phase == CrashPhase.BETTING || (it.phase == CrashPhase.FLYING && it.cashedOutMultiplier == null)) {
            it.betCoins
        } else {
            0L
        }
    }

    fun sendGift(
        roomId: String,
        room: VoiceRoom,
        user: UserPrivate,
        gift: GiftItem,
        recipientName: String
    ) {
        val totalHold = activeLuckyFruitHold() + activeGreedyHold() + activeCrashHold() + inFlightGiftCoins.get()
        if ((user.coins - totalHold) < gift.coins) {
            comboExpiryJob?.cancel()
            _activeLuckyCombo.value = null
            _toastEvents.tryEmit("Coins finished! Recharge in Wallet or claim Daily Task.")
            return
        }

        val nextCombo = if (gift.isCombo) {
            val prev = _activeLuckyCombo.value
            if (prev != null && prev.gift.id == gift.id && prev.recipientName == recipientName) {
                prev.comboCount + 1
            } else 1
        } else 1

        if (gift.isCombo) {
            startOrRefreshComboTimer(gift, recipientName, nextCombo)
        }

        inFlightGiftCoins.addAndGet(gift.coins)
        viewModelScope.launch {
            try {
                repository.sendRoomGift(roomId, room, user, gift, recipientName, nextCombo)
                    .onSuccess { launchedRocket ->
                        val effects = _roomEffectsSettings.value
                        if (effects.giftBannerStripEnabled) {
                            _giftBannerStripEvent.value = GiftBannerStripEvent(
                                senderName = user.displayName,
                                recipientName = recipientName,
                                giftName = gift.name,
                                giftEmoji = gift.emoji,
                                coins = gift.coins,
                                comboCount = nextCombo,
                                isRocket = launchedRocket || gift.triggersRocket
                            )
                        }
                        if (launchedRocket || gift.triggersRocket) {
                            if (effects.rocketEffectsEnabled) {
                                _rocketEvent.value = RocketLaunchEvent(
                                    senderName = user.displayName,
                                    giftName = gift.name,
                                    giftEmoji = gift.emoji,
                                    coins = gift.coins,
                                    recipientName = recipientName,
                                    tierLevel = room.rocketTier
                                )
                            } else {
                                _toastEvents.tryEmit("🚀 ${gift.name} sent to $recipientName!")
                            }
                        } else if (effects.giftAnimationsEnabled) {
                            _giftCelebration.value = GiftCelebrationEvent(
                                gift = gift,
                                senderName = user.displayName,
                                recipientName = recipientName,
                                comboCount = nextCombo
                            )
                        } else if (!effects.giftBannerStripEnabled) {
                            _toastEvents.tryEmit("${gift.emoji} Sent ${gift.name} to $recipientName")
                        }
                    }
                    .onFailure {
                        if (gift.isCombo) _activeLuckyCombo.value = null
                        _toastEvents.tryEmit(it.message ?: "Could not send gift")
                    }
            } finally {
                inFlightGiftCoins.addAndGet(-gift.coins)
            }
        }
    }

    private fun startOrRefreshComboTimer(gift: GiftItem, recipientName: String, comboCount: Int) {
        comboExpiryJob?.cancel()
        val durationMs = 5_000L
        val endElapsed = SystemClock.elapsedRealtime() + durationMs
        _activeLuckyCombo.value = ActiveLuckyComboState(gift, recipientName, comboCount, durationMs)
        comboExpiryJob = viewModelScope.launch {
            while (isActive) {
                val left = endElapsed - SystemClock.elapsedRealtime()
                if (left <= 0L) {
                    _activeLuckyCombo.value = null
                    break
                }
                _activeLuckyCombo.update { cur ->
                    cur?.copy(remainingMillis = left)
                }
                delay(minOf(left, 80L))
            }
        }
    }

    fun clearGiftCelebration() {
        _giftCelebration.value = null
    }

    fun clearGiftBannerStrip() {
        _giftBannerStripEvent.value = null
    }

    fun toggleGiftBannerStrip() {
        _roomEffectsSettings.update { cur ->
            val next = !cur.giftBannerStripEnabled
            if (!next) _giftBannerStripEvent.value = null
            cur.copy(giftBannerStripEnabled = next)
        }
    }

    fun toggleGiftAnimations() {
        _roomEffectsSettings.update { cur ->
            val next = !cur.giftAnimationsEnabled
            if (!next) _giftCelebration.value = null
            cur.copy(giftAnimationsEnabled = next)
        }
    }

    fun toggleRocketEffects() {
        _roomEffectsSettings.update { cur ->
            val next = !cur.rocketEffectsEnabled
            if (!next) _rocketEvent.value = null
            cur.copy(rocketEffectsEnabled = next)
        }
    }

    fun toggleRoomSounds() {
        _roomEffectsSettings.update { cur ->
            cur.copy(roomSoundsEnabled = !cur.roomSoundsEnabled)
        }
    }

    fun setAllEffectsEnabled(enabled: Boolean) {
        if (!enabled) {
            _giftBannerStripEvent.value = null
            _giftCelebration.value = null
            _rocketEvent.value = null
        }
        _roomEffectsSettings.update {
            it.copy(
                giftBannerStripEnabled = enabled,
                giftAnimationsEnabled = enabled,
                rocketEffectsEnabled = enabled
            )
        }
    }

    fun triggerManualRocketLaunch(roomId: String, room: VoiceRoom, user: UserPrivate) {
        val rocketGift = ZikuCatalog.gifts.firstOrNull { it.id == "rocket" }
            ?: GiftItem("rocket", "Ziku Rocket", "🚀", 500_000L, 100L, true)
        sendGift(roomId, room, user, rocketGift, room.hostName)
    }

    fun clearRocketEvent() {
        _rocketEvent.value = null
    }

    fun selectLuckyFruitChip(amount: Long, isAllIn: Boolean = false) {
        _luckyFruitState.update {
            it.copy(
                selectedChip = if (isAllIn) it.selectedChip else amount,
                isAllInSelected = isAllIn
            )
        }
    }

    fun placeLuckyFruitBet(slot: GreedySlot, user: UserPrivate) {
        val state = _luckyFruitState.value
        if (state.phase != GreedyPhase.BETTING || state.remainingSeconds <= 0) {
            _toastEvents.tryEmit("Betting closed! Spinning now...")
            return
        }
        val otherHold = activeGreedyHold() + activeCrashHold()
        val available = (state.effectiveAvailableCoins(user.coins) - otherHold).coerceAtLeast(0L)
        val stake = if (state.isAllInSelected) available else state.selectedChip
        if (stake <= 0L || available < stake) {
            _toastEvents.tryEmit("Insufficient coins (${formatIndianCoins(available)})! Recharge in Wallet.")
            return
        }
        _luckyFruitState.update { current ->
            if (current.phase != GreedyPhase.BETTING || current.remainingSeconds <= 0) {
                current
            } else {
                val curAvailable = (current.effectiveAvailableCoins(user.coins) - activeGreedyHold() - activeCrashHold()).coerceAtLeast(0L)
                val curStake = if (current.isAllInSelected) curAvailable else current.selectedChip
                if (curStake <= 0L || curAvailable < curStake) {
                    current
                } else {
                    val updatedBets = current.bets.toMutableMap()
                    updatedBets[slot.id] = (updatedBets[slot.id] ?: 0L) + curStake
                    current.copy(bets = updatedBets)
                }
            }
        }
    }

    fun doubleLuckyFruitBets(user: UserPrivate) {
        val state = _luckyFruitState.value
        if (state.phase != GreedyPhase.BETTING || state.remainingSeconds <= 0) return
        val totalCurrent = state.bets.values.sum()
        if (totalCurrent <= 0L) return
        val available = (state.effectiveAvailableCoins(user.coins) - activeGreedyHold() - activeCrashHold()).coerceAtLeast(0L)
        if (available < totalCurrent) {
            _toastEvents.tryEmit("Need ${formatIndianCoins(totalCurrent)} more coins to 2x!")
            return
        }
        _luckyFruitState.update { current ->
            if (current.phase != GreedyPhase.BETTING) current
            else current.copy(bets = current.bets.mapValues { (_, v) -> v * 2L })
        }
    }

    fun clearLuckyFruitBets() {
        _luckyFruitState.update { current ->
            if (current.phase != GreedyPhase.BETTING || current.bets.isEmpty()) current
            else current.copy(bets = emptyMap())
        }
    }

    fun selectGreedyChip(amount: Long, isAllIn: Boolean = false) {
        _greedyState.update {
            it.copy(
                selectedChip = if (isAllIn) it.selectedChip else amount,
                isAllInSelected = isAllIn
            )
        }
    }

    fun placeGreedyBet(slot: GreedySlot, user: UserPrivate) {
        val state = _greedyState.value
        if (state.phase != GreedyPhase.BETTING || state.remainingSeconds <= 0) {
            _toastEvents.tryEmit("Betting closed! Spinning now...")
            return
        }
        val otherHold = activeLuckyFruitHold() + activeCrashHold()
        val available = (state.effectiveAvailableCoins(user.coins) - otherHold).coerceAtLeast(0L)
        val stake = if (state.isAllInSelected) available else state.selectedChip
        if (stake <= 0L || available < stake) {
            _toastEvents.tryEmit("Insufficient coins (${formatIndianCoins(available)})! Recharge in Wallet.")
            return
        }
        _greedyState.update { current ->
            if (current.phase != GreedyPhase.BETTING || current.remainingSeconds <= 0) {
                current
            } else {
                val curAvailable = (current.effectiveAvailableCoins(user.coins) - activeLuckyFruitHold() - activeCrashHold()).coerceAtLeast(0L)
                val curStake = if (current.isAllInSelected) curAvailable else current.selectedChip
                if (curStake <= 0L || curAvailable < curStake) {
                    current
                } else {
                    val updatedBets = current.bets.toMutableMap()
                    updatedBets[slot.id] = (updatedBets[slot.id] ?: 0L) + curStake
                    current.copy(bets = updatedBets)
                }
            }
        }
    }

    fun placeGreedyFruitBasketBet(user: UserPrivate) {
        val state = _greedyState.value
        if (state.phase != GreedyPhase.BETTING || state.remainingSeconds <= 0) return
        val x5Fruits = ZikuCatalog.greedySlots.filter { it.multiplier == 5 }
        val otherHold = activeLuckyFruitHold() + activeCrashHold()
        val available = (state.effectiveAvailableCoins(user.coins) - otherHold).coerceAtLeast(0L)
        val perSlot = if (state.isAllInSelected) (available / x5Fruits.size) else state.selectedChip
        val totalNeeded = perSlot * x5Fruits.size
        if (perSlot <= 0L || available < totalNeeded) {
            _toastEvents.tryEmit("Need ${formatIndianCoins(totalNeeded)} coins to bet all 4 Fruits!")
            return
        }
        _greedyState.update { current ->
            if (current.phase != GreedyPhase.BETTING || current.remainingSeconds <= 0) current
            else {
                val updated = current.bets.toMutableMap()
                x5Fruits.forEach { slot -> updated[slot.id] = (updated[slot.id] ?: 0L) + perSlot }
                current.copy(bets = updated)
            }
        }
    }

    fun doubleGreedyBets(user: UserPrivate) {
        val state = _greedyState.value
        if (state.phase != GreedyPhase.BETTING || state.remainingSeconds <= 0) return
        val totalCurrent = state.bets.values.sum()
        if (totalCurrent <= 0L) return
        val available = (state.effectiveAvailableCoins(user.coins) - activeLuckyFruitHold() - activeCrashHold()).coerceAtLeast(0L)
        if (available < totalCurrent) {
            _toastEvents.tryEmit("Need ${formatIndianCoins(totalCurrent)} more coins to 2x!")
            return
        }
        _greedyState.update { current ->
            if (current.phase != GreedyPhase.BETTING) current
            else current.copy(bets = current.bets.mapValues { (_, v) -> v * 2L })
        }
    }

    fun clearGreedyBets() {
        _greedyState.update { current ->
            if (current.phase != GreedyPhase.BETTING || current.bets.isEmpty()) current
            else current.copy(bets = emptyMap())
        }
    }

    fun selectCrashChip(amount: Long, isAllIn: Boolean = false) {
        _crashState.update {
            it.copy(
                selectedChip = if (isAllIn) it.selectedChip else amount,
                isAllInSelected = isAllIn
            )
        }
    }

    fun selectCrashAutoCashout(targetMultiplier: Double?) {
        _crashState.update { it.copy(autoCashout = targetMultiplier) }
    }

    fun placeCrashBet(user: UserPrivate) {
        val state = _crashState.value
        if (state.phase != CrashPhase.BETTING || state.remainingSeconds <= 0) {
            _toastEvents.tryEmit("Flight in progress! Wait for next 10s countdown.")
            return
        }
        val otherHold = activeLuckyFruitHold() + activeGreedyHold()
        val available = (state.effectiveAvailableCoins(user.coins) - otherHold).coerceAtLeast(0L)
        val stake = if (state.isAllInSelected) available else state.selectedChip
        if (stake <= 0L || available < stake) {
            _toastEvents.tryEmit("Insufficient coins (${formatIndianCoins(available)})! Recharge in Wallet.")
            return
        }
        _crashState.update { current ->
            if (current.phase != CrashPhase.BETTING || current.remainingSeconds <= 0) {
                current
            } else {
                val curAvailable = (current.effectiveAvailableCoins(user.coins) - activeLuckyFruitHold() - activeGreedyHold()).coerceAtLeast(0L)
                val curStake = if (current.isAllInSelected) curAvailable else current.selectedChip
                if (curStake <= 0L || curAvailable < curStake) current
                else current.copy(betCoins = current.betCoins + curStake)
            }
        }
    }

    fun doubleCrashBet(user: UserPrivate) {
        val state = _crashState.value
        if (state.phase != CrashPhase.BETTING || state.remainingSeconds <= 0 || state.betCoins <= 0L) return
        val available = (state.effectiveAvailableCoins(user.coins) - activeLuckyFruitHold() - activeGreedyHold()).coerceAtLeast(0L)
        if (available < state.betCoins) {
            _toastEvents.tryEmit("Need ${formatIndianCoins(state.betCoins)} more coins to 2x!")
            return
        }
        _crashState.update { current ->
            if (current.phase != CrashPhase.BETTING) current
            else current.copy(betCoins = current.betCoins * 2L)
        }
    }

    fun clearCrashBet() {
        _crashState.update { current ->
            if (current.phase != CrashPhase.BETTING || current.betCoins <= 0L) current
            else current.copy(betCoins = 0L)
        }
    }

    fun cashOutCrash() {
        val roomId = _selectedRoomId.value ?: return
        val state = _crashState.value
        if (state.phase != CrashPhase.FLYING || state.betCoins <= 0L || state.cashedOutMultiplier != null) return
        performCrashCashOut(roomId, state.currentMultiplier)
    }

    private fun performCrashCashOut(roomId: String, multiplier: Double) {
        val lockedState = _crashState.value
        if (lockedState.phase != CrashPhase.FLYING || lockedState.betCoins <= 0L || lockedState.cashedOutMultiplier != null) {
            return
        }
        val safeMult = multiplier.coerceAtLeast(1.00)
        val payout = (lockedState.betCoins * safeMult).toLong().coerceAtLeast(lockedState.betCoins)
        val player = (userState.value as? UiState.Success)?.data
        val newDisplayCoins = (crashCoinsAtFlightStart - lockedState.betCoins + payout).coerceAtLeast(0L)

        _crashState.update { current ->
            if (current.phase != CrashPhase.FLYING || current.cashedOutMultiplier != null) current
            else current.copy(
                cashedOutMultiplier = safeMult,
                wonCoins = payout,
                displayCoinsOverride = newDisplayCoins
            )
        }

        activeCrashSettlementJob = viewModelScope.launch {
            repository.settleCrashRound(
                roomId = roomId,
                betCoins = lockedState.betCoins,
                wonCoins = payout,
                cashoutMultiplier = safeMult,
                crashMultiplier = lockedState.crashTargetMultiplier,
                userName = player?.displayName ?: "Ziku Player",
                zikuId = player?.zikuId ?: "",
                vipLevel = player?.vipLevel ?: 0,
                svipLevel = player?.svipLevel ?: 0
            )
        }

        _toastEvents.tryEmit(
            "🚀 Cashed out at ${String.format(java.util.Locale.US, "%.2f", safeMult)}x -> +${formatIndianCoins(payout)} Coins!"
        )
    }

    private fun startLuckyFruitLoop(roomId: String) {
        luckyFruitLoopJob?.cancel()
        luckyFruitLoopJob = viewModelScope.launch {
            val boardCycle = listOf("orange", "lemon", "grapes", "cherry", "super_lucky", "apple", "watermelon", "mango", "strawberry", "lucky")
            while (isActive && _selectedRoomId.value == roomId) {
                _luckyFruitState.update {
                    it.copy(
                        remainingSeconds = 30,
                        phase = GreedyPhase.BETTING,
                        bets = emptyMap(),
                        highlightedBoardKey = "",
                        winningSlot = null,
                        winningBonusLabel = null,
                        lastWonCoins = 0L,
                        lastLostCoins = 0L,
                        displayCoinsOverride = null
                    )
                }

                val roundEndMs = SystemClock.elapsedRealtime() + 30_000L
                while (isActive && _selectedRoomId.value == roomId) {
                    val remainingMs = roundEndMs - SystemClock.elapsedRealtime()
                    if (remainingMs <= 0L) break
                    val sec = ((remainingMs + 999L) / 1000L).toInt().coerceIn(1, 30)
                    if (_luckyFruitState.value.remainingSeconds != sec) {
                        _luckyFruitState.update { it.copy(remainingSeconds = sec) }
                    }
                    delay(minOf(remainingMs, 100L))
                }

                if (!isActive || _selectedRoomId.value != roomId) return@launch

                val player = (userState.value as? UiState.Success)?.data
                val coinsBeforeRound = player?.coins ?: 0L
                val roundBets = _luckyFruitState.value.bets
                val totalStaked = roundBets.values.sum().coerceAtMost(coinsBeforeRound)

                val slots = ZikuCatalog.luckyFruitSlots
                val winnerIndex = pickWeightedSlotIndex(slots)
                val winningSlot = slots[winnerIndex]
                val luckyRoll = Random.nextInt(100)
                val isSuperLucky = luckyRoll < 6
                val isLucky = luckyRoll in 6..15
                val targetKey = when {
                    isSuperLucky -> "super_lucky"
                    isLucky -> "lucky"
                    else -> winningSlot.id
                }
                val bonusLabel = when {
                    isSuperLucky -> "SUPER LUCKY 2x"
                    isLucky -> "LUCKY BONUS"
                    else -> null
                }
                val expectedWon = if (totalStaked > 0L) {
                    when {
                        isSuperLucky -> (roundBets[winningSlot.id] ?: 0L) * winningSlot.multiplier.toLong() * 2L
                        isLucky -> {
                            val hitWin = (roundBets[winningSlot.id] ?: 0L) * winningSlot.multiplier.toLong()
                            if (hitWin > 0L) hitWin else totalStaked * 2L
                        }
                        else -> (roundBets[winningSlot.id] ?: 0L) * winningSlot.multiplier.toLong()
                    }
                } else 0L

                _luckyFruitState.update {
                    it.copy(
                        remainingSeconds = 0,
                        phase = GreedyPhase.SPINNING,
                        highlightedBoardKey = boardCycle.first(),
                        displayCoinsOverride = (coinsBeforeRound - totalStaked).coerceAtLeast(0L)
                    )
                }

                val settlementDeferred = if (totalStaked > 0L) {
                    async {
                        repository.settleGreedyRound(
                            roomId = roomId,
                            winningSlot = winningSlot,
                            totalBetCoins = totalStaked,
                            wonCoins = expectedWon,
                            userName = player?.displayName ?: "Ziku Player",
                            zikuId = player?.zikuId ?: "",
                            vipLevel = player?.vipLevel ?: 0,
                            svipLevel = player?.svipLevel ?: 0
                        )
                    }
                } else null

                val targetBoardIdx = boardCycle.indexOf(targetKey).coerceAtLeast(0)
                val totalSteps = (boardCycle.size * 2) + targetBoardIdx
                for (step in 0..totalSteps) {
                    if (!isActive || _selectedRoomId.value != roomId) return@launch
                    _luckyFruitState.update { it.copy(highlightedBoardKey = boardCycle[step % boardCycle.size]) }
                    val progress = step.toFloat() / totalSteps.coerceAtLeast(1).toFloat()
                    delay(40L + (progress * progress * 70f).toLong())
                }

                val actualWon = settlementDeferred?.await()?.getOrElse { expectedWon } ?: 0L
                val lostCoins = if (totalStaked > 0L && actualWon == 0L) totalStaked else 0L
                val finalBalance = (coinsBeforeRound - totalStaked + actualWon).coerceAtLeast(0L)

                _luckyFruitState.update { current ->
                    current.copy(
                        phase = GreedyPhase.RESULT,
                        highlightedBoardKey = targetKey,
                        winningSlot = winningSlot,
                        winningBonusLabel = bonusLabel,
                        lastWonCoins = actualWon,
                        lastLostCoins = lostCoins,
                        todayWinCoins = current.todayWinCoins + actualWon,
                        totalWageredCoins = current.totalWageredCoins + totalStaked,
                        displayCoinsOverride = if (totalStaked > 0L) finalBalance else null,
                        recentHistory = (listOf(winningSlot) + current.recentHistory).take(12)
                    )
                }

                if (actualWon > 0L) {
                    _toastEvents.tryEmit(
                        "🍓 Lucky Fruit Win! ${winningSlot.emoji} ${winningSlot.name} (${winningSlot.multiplier}x) -> +${formatIndianCoins(actualWon)} Coins!"
                    )
                } else if (totalStaked > 0L) {
                    _toastEvents.tryEmit(
                        "${winningSlot.emoji} ${winningSlot.name} (${winningSlot.multiplier}x) landed! Lost ${formatIndianCoins(totalStaked)} Coins."
                    )
                }

                delay(2200L)
                _luckyFruitState.update { it.copy(roundNumber = it.roundNumber + 1) }
            }
        }
    }

    private fun startGreedyLoop(roomId: String) {
        greedyLoopJob?.cancel()
        greedyLoopJob = viewModelScope.launch {
            while (isActive && _selectedRoomId.value == roomId) {
                // Phase 1: Drift-free 30-second countdown using monotonic clock
                _greedyState.update {
                    it.copy(
                        remainingSeconds = 30,
                        phase = GreedyPhase.BETTING,
                        bets = emptyMap(),
                        highlightedSlotIndex = -1,
                        winningSlot = null,
                        lastWonCoins = 0L,
                        lastLostCoins = 0L,
                        displayCoinsOverride = null
                    )
                }

                val roundEndMs = SystemClock.elapsedRealtime() + 30_000L
                while (isActive && _selectedRoomId.value == roomId) {
                    val remainingMs = roundEndMs - SystemClock.elapsedRealtime()
                    if (remainingMs <= 0L) break
                    val sec = ((remainingMs + 999L) / 1000L).toInt().coerceIn(1, 30)
                    if (_greedyState.value.remainingSeconds != sec) {
                        _greedyState.update { it.copy(remainingSeconds = sec) }
                    }
                    delay(minOf(remainingMs, 100L))
                }

                if (!isActive || _selectedRoomId.value != roomId) return@launch

                // Snapshot bets & freeze displayed coins during spin
                val player = (userState.value as? UiState.Success)?.data
                val coinsBeforeRound = player?.coins ?: 0L
                val roundBets = _greedyState.value.bets
                val totalStaked = roundBets.values.sum().coerceAtMost(coinsBeforeRound)

                val slots = ZikuCatalog.greedySlots
                val winnerIndex = pickWeightedSlotIndex(slots)
                val winningSlot = slots[winnerIndex]
                val betOnWinner = roundBets[winningSlot.id] ?: 0L
                val expectedWon = if (totalStaked > 0L) betOnWinner * winningSlot.multiplier.toLong() else 0L

                _greedyState.update {
                    it.copy(
                        remainingSeconds = 0,
                        phase = GreedyPhase.SPINNING,
                        highlightedSlotIndex = 0,
                        displayCoinsOverride = (coinsBeforeRound - totalStaked).coerceAtLeast(0L)
                    )
                }

                // Settle once in background WHILE the spin animation plays (~0ms extra wait!)
                val settlementDeferred = if (totalStaked > 0L) {
                    async {
                        repository.settleGreedyRound(
                            roomId = roomId,
                            winningSlot = winningSlot,
                            totalBetCoins = totalStaked,
                            wonCoins = expectedWon,
                            userName = player?.displayName ?: "Ziku Player",
                            zikuId = player?.zikuId ?: "",
                            vipLevel = player?.vipLevel ?: 0,
                            svipLevel = player?.svipLevel ?: 0
                        )
                    }
                } else {
                    null
                }

                // Crisp 1.4s clockwise light chase animation
                val totalSteps = (slots.size * 2) + winnerIndex
                for (step in 0..totalSteps) {
                    if (!isActive || _selectedRoomId.value != roomId) return@launch
                    _greedyState.update { it.copy(highlightedSlotIndex = step % slots.size) }
                    val progress = step.toFloat() / totalSteps.coerceAtLeast(1).toFloat()
                    val stepDelay = (42L + (progress * progress * 75f).toLong())
                    delay(stepDelay)
                }

                // Wait for background Firestore settlement if not yet finished
                val actualWon = settlementDeferred?.await()?.getOrElse { expectedWon } ?: 0L
                val lostCoins = if (totalStaked > 0L && actualWon == 0L) totalStaked else 0L
                val finalBalance = (coinsBeforeRound - totalStaked + actualWon).coerceAtLeast(0L)

                _greedyState.update { current ->
                    current.copy(
                        phase = GreedyPhase.RESULT,
                        highlightedSlotIndex = winnerIndex,
                        winningSlot = winningSlot,
                        lastWonCoins = actualWon,
                        lastLostCoins = lostCoins,
                        todayWinCoins = current.todayWinCoins + actualWon,
                        totalWageredCoins = current.totalWageredCoins + totalStaked,
                        displayCoinsOverride = if (totalStaked > 0L) finalBalance else null,
                        recentHistory = (listOf(winningSlot) + current.recentHistory).take(10)
                    )
                }

                if (actualWon > 0L) {
                    _toastEvents.tryEmit(
                        "🎉 Greedy Win! ${winningSlot.emoji} ${winningSlot.name} (${winningSlot.multiplier}x) -> +${formatIndianCoins(actualWon)} Coins!"
                    )
                } else if (totalStaked > 0L) {
                    _toastEvents.tryEmit(
                        "${winningSlot.emoji} ${winningSlot.name} (${winningSlot.multiplier}x) landed! Lost ${formatIndianCoins(totalStaked)} Coins."
                    )
                }

                delay(2200L)
                _greedyState.update { it.copy(roundNumber = it.roundNumber + 1) }
            }
        }
    }

    private fun pickWeightedSlotIndex(slots: List<GreedySlot>): Int {
        val totalWeight = slots.sumOf { it.weight.coerceAtLeast(1) }
        var roll = Random.nextInt(totalWeight)
        slots.forEachIndexed { index, slot ->
            roll -= slot.weight.coerceAtLeast(1)
            if (roll < 0) return index
        }
        return 0
    }

    private fun startCrashLoop(roomId: String) {
        crashLoopJob?.cancel()
        crashLoopJob = viewModelScope.launch {
            while (isActive && _selectedRoomId.value == roomId) {
                // Phase 1: Drift-free 10-second Betting Countdown
                _crashState.update {
                    it.copy(
                        remainingSeconds = 10,
                        phase = CrashPhase.BETTING,
                        betCoins = 0L,
                        currentMultiplier = 1.00,
                        cashedOutMultiplier = null,
                        wonCoins = 0L,
                        lostCoins = 0L,
                        displayCoinsOverride = null
                    )
                }

                val betEndMs = SystemClock.elapsedRealtime() + 10_000L
                while (isActive && _selectedRoomId.value == roomId) {
                    val remainingMs = betEndMs - SystemClock.elapsedRealtime()
                    if (remainingMs <= 0L) break
                    val sec = ((remainingMs + 999L) / 1000L).toInt().coerceIn(1, 10)
                    if (_crashState.value.remainingSeconds != sec) {
                        _crashState.update { it.copy(remainingSeconds = sec) }
                    }
                    delay(minOf(remainingMs, 100L))
                }

                if (!isActive || _selectedRoomId.value != roomId) return@launch

                // Snapshot bet and generate crash target strictly in 20.00x .. 50.00x
                val player = (userState.value as? UiState.Success)?.data
                crashCoinsAtFlightStart = player?.coins ?: 0L
                val betCoins = _crashState.value.betCoins.coerceAtMost(crashCoinsAtFlightStart)
                val rawTarget = 20.0 + (Random.nextDouble() * 30.0)
                val crashTarget = kotlin.math.round(rawTarget * 100.0) / 100.0

                _crashState.update {
                    it.copy(
                        remainingSeconds = 0,
                        phase = CrashPhase.FLYING,
                        betCoins = betCoins,
                        currentMultiplier = 1.00,
                        crashTargetMultiplier = crashTarget,
                        cashedOutMultiplier = null,
                        wonCoins = 0L,
                        lostCoins = 0L,
                        displayCoinsOverride = if (betCoins > 0L) {
                            (crashCoinsAtFlightStart - betCoins).coerceAtLeast(0L)
                        } else {
                            null
                        }
                    )
                }

                // Phase 2: Rocket Climb Flight (1.00x -> 20.00x..50.00x)
                val flightStartMs = SystemClock.elapsedRealtime()
                while (isActive && _selectedRoomId.value == roomId) {
                    val elapsedSec = (SystemClock.elapsedRealtime() - flightStartMs) / 1000.0
                    val nextMult = (kotlin.math.round(exp(0.52 * elapsedSec) * 100.0) / 100.0)
                        .coerceAtLeast(1.00)

                    val curState = _crashState.value
                    val autoTarget = curState.autoCashout
                    if (autoTarget != null &&
                        curState.betCoins > 0L &&
                        curState.cashedOutMultiplier == null &&
                        nextMult >= autoTarget &&
                        autoTarget < crashTarget
                    ) {
                        _crashState.update { it.copy(currentMultiplier = autoTarget) }
                        performCrashCashOut(roomId, autoTarget)
                    }

                    if (nextMult >= crashTarget) {
                        break
                    }

                    _crashState.update { it.copy(currentMultiplier = nextMult) }
                    delay(50L)
                }

                if (!isActive || _selectedRoomId.value != roomId) return@launch

                // Phase 3: CRASHED at 20.00x..50.00x
                val endState = _crashState.value
                val didNotCashOut = endState.betCoins > 0L && endState.cashedOutMultiplier == null
                if (didNotCashOut) {
                    activeCrashSettlementJob = viewModelScope.launch {
                        repository.settleCrashRound(
                            roomId = roomId,
                            betCoins = endState.betCoins,
                            wonCoins = 0L,
                            cashoutMultiplier = null,
                            crashMultiplier = crashTarget,
                            userName = player?.displayName ?: "Ziku Player",
                            zikuId = player?.zikuId ?: "",
                            vipLevel = player?.vipLevel ?: 0,
                            svipLevel = player?.svipLevel ?: 0
                        )
                    }
                }

                _crashState.update { current ->
                    current.copy(
                        phase = CrashPhase.CRASHED,
                        currentMultiplier = crashTarget,
                        lostCoins = if (didNotCashOut) current.betCoins else 0L,
                        displayCoinsOverride = when {
                            didNotCashOut -> (crashCoinsAtFlightStart - current.betCoins).coerceAtLeast(0L)
                            else -> current.displayCoinsOverride
                        },
                        recentCrashes = (listOf(crashTarget) + current.recentCrashes).take(10)
                    )
                }

                if (didNotCashOut) {
                    _toastEvents.tryEmit(
                        "💥 Rocket Crashed at ${String.format(java.util.Locale.US, "%.2f", crashTarget)}x! Lost ${formatIndianCoins(endState.betCoins)} Coins."
                    )
                }

                delay(2400L)
                activeCrashSettlementJob?.join()
                activeCrashSettlementJob = null
                _crashState.update { it.copy(roundNumber = it.roundNumber + 1) }
            }
        }
    }

    override fun onCleared() {
        luckyFruitLoopJob?.cancel()
        greedyLoopJob?.cancel()
        crashLoopJob?.cancel()
        voiceEngine.release()
        super.onCleared()
    }

    fun startChatWithProfile(user: UserPrivate, target: PublicProfile) {
        viewModelScope.launch {
            repository.openOrCreateDirectChat(user, target)
                .onSuccess { chatId -> _selectedChatId.value = chatId }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Unable to open chat") }
        }
    }

    fun sendDirectMessage(chat: DirectChat, user: UserPrivate, text: String) {
        viewModelScope.launch {
            repository.sendDirectMessage(chat, user, text)
                .onFailure { _toastEvents.tryEmit(it.message ?: "Message failed") }
        }
    }

    fun rechargeWallet(user: UserPrivate, pkg: WalletPackage) {
        viewModelScope.launch {
            repository.rechargeWalletPackage(user, pkg)
                .onSuccess { _toastEvents.tryEmit("Added ${pkg.label} to Wallet!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Recharge failed") }
        }
    }

    fun unlockOrEquipVip(user: UserPrivate, spec: VipTierSpec) {
        viewModelScope.launch {
            repository.unlockAndEquipTier(user, spec)
                .onSuccess { _toastEvents.tryEmit("${spec.badgeText} (${spec.title}) equipped!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Unlock failed") }
        }
    }

    fun gainActivityXp(user: UserPrivate) {
        viewModelScope.launch {
            repository.gainActivityXp(user, 1500L)
                .onSuccess { lvl -> _toastEvents.tryEmit("Party XP Boosted! Current Level: $lvl") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "XP update failed") }
        }
    }

    fun claimLevelMilestone(user: UserPrivate, milestoneLevel: Int) {
        viewModelScope.launch {
            repository.claimLevelMilestoneReward(user, milestoneLevel)
                .onSuccess { _toastEvents.tryEmit("🎉 Level $milestoneLevel Milestone: +1 Crore Coins!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Cannot claim yet") }
        }
    }

    fun updateSecurity(user: UserPrivate, pinEnabled: Boolean, twoFactorEnabled: Boolean) {
        viewModelScope.launch {
            repository.updateSecuritySettings(user, pinEnabled, twoFactorEnabled)
                .onSuccess { _toastEvents.tryEmit("Security preferences saved") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Failed to save security settings") }
        }
    }

    fun recordInvite(user: UserPrivate) {
        viewModelScope.launch {
            repository.recordInviteShare(user)
                .onSuccess { _toastEvents.tryEmit("Invite link shared! +1 Lakh bonus coins") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Invite failed") }
        }
    }

    fun submitSupportOrGlitch(user: UserPrivate, subject: String, description: String, isGlitchAlert: Boolean) {
        viewModelScope.launch {
            repository.submitGlitchOrSupportTicket(user, subject, description, isGlitchAlert)
                .onSuccess {
                    _toastEvents.tryEmit(
                        if (isGlitchAlert) "Glitch alert logged & notification sent!"
                        else "Support ticket submitted to Customer Care!"
                    )
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Failed to submit") }
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notifId)
        }
    }

    fun buyStoreItem(user: UserPrivate, item: StoreItemSpec) {
        viewModelScope.launch {
            repository.buyStoreItem(user, item)
                .onSuccess { _toastEvents.tryEmit("${item.name} unlocked & equipped in your Bag!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Purchase failed") }
        }
    }

    fun sendStoreGift(user: UserPrivate, item: StoreItemSpec, target: PublicProfile) {
        viewModelScope.launch {
            repository.sendStoreGift(user, item, target)
                .onSuccess { _toastEvents.tryEmit("Sent ${item.name} ${item.emoji} to ${target.displayName}!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Could not send item") }
        }
    }

    fun equipStoreItem(user: UserPrivate, item: StoreItemSpec, equip: Boolean) {
        viewModelScope.launch {
            repository.equipStoreItem(user, item, equip)
                .onSuccess {
                    _toastEvents.tryEmit(if (equip) "Equipped ${item.name}!" else "Unequipped ${item.name}")
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Equip failed") }
        }
    }

    fun toggleMedal(user: UserPrivate, medal: MedalSpec) {
        viewModelScope.launch {
            repository.toggleOrClaimMedal(user, medal)
                .onSuccess { equipped ->
                    _toastEvents.tryEmit(
                        if (equipped) "🏅 ${medal.title} equipped on Medal Shelf!"
                        else "Removed ${medal.title} from showcase"
                    )
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Medal update failed") }
        }
    }

    fun bindCpPartner(user: UserPrivate, partner: PublicProfile) {
        viewModelScope.launch {
            repository.bindCpPartner(user, partner)
                .onSuccess { _toastEvents.tryEmit("💞 CP Space bound with ${partner.displayName}!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Could not bind CP partner") }
        }
    }

    fun upgradeCpLevel(user: UserPrivate) {
        viewModelScope.launch {
            repository.upgradeCpLevel(user)
                .onSuccess { lvl -> _toastEvents.tryEmit("💖 CP Heart upgraded to Lv.$lvl!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Upgrade failed") }
        }
    }

    fun unbindCpPartner(user: UserPrivate) {
        viewModelScope.launch {
            repository.unbindCpPartner(user)
                .onSuccess { _toastEvents.tryEmit("CP Space partner unbound.") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Unbind failed") }
        }
    }

    fun createFamily(user: UserPrivate, name: String, motto: String) {
        viewModelScope.launch {
            repository.createFamily(user, name, motto)
                .onSuccess { _toastEvents.tryEmit("👑 Family '$name' created!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Could not create family") }
        }
    }

    fun joinFamily(user: UserPrivate, family: FamilyGroup) {
        viewModelScope.launch {
            repository.joinFamily(user, family)
                .onSuccess { _toastEvents.tryEmit("🛡️ Joined Family: ${family.name}!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Could not join family") }
        }
    }

    fun redeemCdKey(user: UserPrivate, code: String) {
        viewModelScope.launch {
            repository.redeemCdKey(user, code)
                .onSuccess { promo ->
                    _toastEvents.tryEmit("🎟️ ${promo.code} redeemed! +${formatIndianCoins(promo.bonusCoins)} Coins!")
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "CD-KEY redemption failed") }
        }
    }

    fun fuelRoomRocket(roomId: String, room: VoiceRoom, user: UserPrivate, tierSpec: RocketTierSpec, fuelBoostPercent: Int, coinCost: Long) {
        val totalHold = activeLuckyFruitHold() + activeGreedyHold() + activeCrashHold() + inFlightGiftCoins.get()
        if ((user.coins - totalHold) < coinCost) {
            _toastEvents.tryEmit("Insufficient available coins (need ${formatIndianCoins(coinCost)})!")
            return
        }
        inFlightGiftCoins.addAndGet(coinCost)
        viewModelScope.launch {
            try {
                repository.fuelRoomRocketEvent(roomId, room, user, tierSpec, fuelBoostPercent, coinCost)
                    .onSuccess { launched ->
                        val effects = _roomEffectsSettings.value
                        if (launched) {
                            if (effects.giftBannerStripEnabled) {
                                _giftBannerStripEvent.value = GiftBannerStripEvent(
                                    senderName = user.displayName,
                                    recipientName = room.title,
                                    giftName = tierSpec.title,
                                    giftEmoji = "🚀",
                                    coins = coinCost,
                                    comboCount = 1,
                                    isRocket = true
                                )
                            }
                            if (effects.rocketEffectsEnabled) {
                                _rocketEvent.value = RocketLaunchEvent(
                                    senderName = user.displayName,
                                    giftName = tierSpec.title,
                                    giftEmoji = "🚀",
                                    coins = coinCost,
                                    recipientName = room.title,
                                    tierLevel = tierSpec.tierLevel
                                )
                            } else {
                                _toastEvents.tryEmit("🚀 Lv.${tierSpec.tierLevel} Rocket Launched!")
                            }
                        } else {
                            _toastEvents.tryEmit("⛽ Fueled Lv.${tierSpec.tierLevel} Rocket (+$fuelBoostPercent%)!")
                        }
                    }
                    .onFailure { _toastEvents.tryEmit(it.message ?: "Fuel failed") }
            } finally {
                inFlightGiftCoins.addAndGet(-coinCost)
            }
        }
    }

    fun claimDailyTask(user: UserPrivate) {
        val todayEpochDay = System.currentTimeMillis() / 86_400_000L
        viewModelScope.launch {
            repository.claimDailyTaskDay(user, todayEpochDay)
                .onSuccess { daySpec ->
                    _toastEvents.tryEmit("🎁 Day ${daySpec.day}: +${daySpec.label} Coins claimed!")
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Daily Task claim failed") }
        }
    }

    fun updateUserProfile(
        displayName: String,
        country: String,
        photoUrl: String,
        gender: String
    ) {
        val roomId = _selectedRoomId.value
        val mySeatIdx = (activeRoomSeatsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.occupantUid == currentUserId }
            ?.seatIndex
        viewModelScope.launch {
            repository.updateUserProfile(
                displayName = displayName,
                country = country,
                photoUrl = photoUrl,
                gender = gender,
                activeRoomId = roomId,
                mySeatIndex = mySeatIdx
            )
                .onSuccess { _toastEvents.tryEmit("Profile updated successfully!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Profile update failed") }
        }
    }

    fun updateRoomHostSettings(
        roomId: String,
        title: String,
        country: String,
        category: String
    ) {
        viewModelScope.launch {
            repository.updateRoomHostSettings(roomId, title, country, category)
                .onSuccess { _toastEvents.tryEmit("Room settings updated!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Could not update room settings") }
        }
    }
}
