package com.uzuu.shipgoal.domain.usecase

import com.uzuu.shipgoal.domain.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

enum class SessionStatus { Loading, Ready, ReadFailed }
sealed interface SaveFailure {
    data class Ledger(val retry: () -> Unit) : SaveFailure
    data object Appearance : SaveFailure
}

/** One in-memory ledger for all destinations. Preview writes never reach the repository. */
@Singleton
class ShipGoalSession @Inject constructor(
    private val load: LoadShipGoalUseCase,
    private val save: SaveShipGoalUseCase,
    private val looks: AppearanceUseCase,
    private val buildLedger: BuildLedgerUseCase,
    private val scope: CoroutineScope
) {
    private val _today = MutableStateFlow(LocalDate.now())
    val today = _today.asStateFlow()
    private val _data = MutableStateFlow(ShipGoalPersistedData())
    val data = _data.asStateFlow()
    private val _ledger = MutableStateFlow(buildLedger(_data.value))
    val ledger = _ledger.asStateFlow()
    private val _status = MutableStateFlow(SessionStatus.Loading)
    val status = _status.asStateFlow()
    private val _appearance = MutableStateFlow(Appearance())
    val appearance = _appearance.asStateFlow()
    private val _draft = MutableStateFlow<Appearance?>(null)
    val draft = _draft.asStateFlow()
    private val _previewing = MutableStateFlow(false)
    val previewing = _previewing.asStateFlow()
    private val _failures = MutableSharedFlow<SaveFailure>(extraBufferCapacity = 1)
    val failures = _failures.asSharedFlow()
    private val writes = Mutex()
    private var generation = 0L
    private val _account = MutableStateFlow<String?>(null)
    val account = _account.asStateFlow()
    val premium = PremiumAccess(scope)

    // Serialize account switches and restores with normal ledger writes.
    suspend fun replaceLedger(
        expected: ShipGoalPersistedData,
        accountEmail: String?,
        persist: suspend () -> ShipGoalPersistedData
    ) = writes.withLock {
        check(status.value == SessionStatus.Ready && !previewing.value && data.value == expected)
        _status.value = SessionStatus.Loading
        try {
            withContext(NonCancellable) {
                val next = persist()
                generation++
                if (_account.value != accountEmail) premium.reset(accountEmail != null)
                _account.value = accountEmail
                _draft.value = null
                publish(next)
            }
        } finally {
            _status.value = SessionStatus.Ready
        }
    }

    private var original: ShipGoalPersistedData? = null

    init { reload() }

    fun reload() {
        _status.value = SessionStatus.Loading
        scope.launch {
            try {
                writes.withLock {
                    val settings = looks.load()
                    val loaded = load()
                    _appearance.value = settings
                    publish(loaded)
                    _status.value = SessionStatus.Ready
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                _status.value = SessionStatus.ReadFailed
            }
        }
    }

    private fun publish(next: ShipGoalPersistedData) {
        if (next.orders != data.value.orders || next.records != data.value.records) {
            _ledger.value = buildLedger(next)
        }
        _data.value = next
    }

    private val _celebrations = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val celebrations = _celebrations.asSharedFlow()

    fun update(
        onSaved: () -> Unit = {},
        onFailure: (() -> Unit)? = null,
        addedOrderId: String? = null,
        change: (ShipGoalPersistedData) -> ShipGoalPersistedData
    ) {
        if (status.value != SessionStatus.Ready) return
        if (previewing.value) {
            publish(change(data.value))
            onSaved()
            return
        }
        val requestedGeneration = generation
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            writes.withLock {
                if (requestedGeneration != generation) {
                    onFailure?.invoke()
                    return@withLock
                }
                // Preview may have opened while this real write waited for the lock.
                val before = original ?: data.value
                val next = change(before)
                if (next == before) return@withLock
                try {
                    save(next)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    java.util.logging.Logger.getLogger("ShipGoalSession").warning(
                        "Ledger save failed: ${error.javaClass.simpleName}"
                    )
                    if (onFailure != null) onFailure() else {
                        val used = java.util.concurrent.atomic.AtomicBoolean()
                        _failures.emit(SaveFailure.Ledger {
                            if (requestedGeneration == generation && !previewing.value && used.compareAndSet(false, true)) {
                                update(onSaved, addedOrderId = addedOrderId, change = change)
                            }
                        })
                    }
                    return@withLock
                }
                if (previewing.value) original = next else publish(next)
                if (addedOrderId != null && !previewing.value &&
                    before.entries().none { it.id == addedOrderId } && next.orders.any { it.id == addedOrderId }) {
                    val goal = CalculateGoalUseCase()
                    if (!goal(before).isComplete && goal(next).isComplete) _celebrations.tryEmit(Unit)
                }
                onSaved()
            }
        }
    }

    fun refreshDay() {
        _today.value = LocalDate.now()
        update { it.forDay(today.value) }
    }
    fun changeAppearance(look: Appearance) { _draft.value = look }

    fun startPreview() {
        if (status.value != SessionStatus.Ready || previewing.value) return
        original = data.value
        _previewing.value = true
    }

    fun endPreview() {
        val saved = original ?: return
        original = null
        publish(saved)
        _previewing.value = false
        refreshDay()
    }

    fun discard() {
        endPreview()
        _draft.value = null
    }

    fun applyAppearance(onSaved: () -> Unit = {}) {
        endPreview()
        val look = draft.value ?: return
        scope.launch {
            writes.withLock {
                try {
                    looks.apply(look)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    _failures.emit(SaveFailure.Appearance)
                    return@withLock
                }
                _appearance.value = look
                _draft.compareAndSet(look, null)
                onSaved()
            }
        }
    }
}
