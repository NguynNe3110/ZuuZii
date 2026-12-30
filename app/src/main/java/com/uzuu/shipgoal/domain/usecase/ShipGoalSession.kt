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
enum class SaveFailure { Ledger, Appearance }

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
    private var original: ShipGoalPersistedData? = null

    init { reload() }

    fun reload() {
        _status.value = SessionStatus.Loading
        scope.launch {
            try {
                val settings = looks.load()
                val loaded = load()
                _appearance.value = settings
                publish(loaded)
                _status.value = SessionStatus.Ready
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

    fun update(change: (ShipGoalPersistedData) -> ShipGoalPersistedData) {
        if (status.value != SessionStatus.Ready) return
        val next = change(data.value)
        if (next == data.value) return
        publish(next)
        if (!previewing.value) persist(next)
    }

    private fun persist(snapshot: ShipGoalPersistedData) {
        scope.launch {
            try {
                writes.withLock { save(snapshot) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                _failures.emit(SaveFailure.Ledger)
            }
        }
    }

    fun retrySave() = persist(original ?: data.value)
    fun refreshDay() {
        _today.value = LocalDate.now()
        update { it.forDay(today.value) }
    }
    fun changeAppearance(look: Appearance) { _draft.value = look }

    fun startPreview() {
        if (previewing.value) return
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

    fun applyAppearance() {
        endPreview()
        val look = draft.value ?: return
        val old = appearance.value
        _appearance.value = look
        _draft.value = null
        scope.launch {
            try {
                writes.withLock { looks.apply(look) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (appearance.value == look) _appearance.value = old
                _failures.emit(SaveFailure.Appearance)
            }
        }
    }
}
