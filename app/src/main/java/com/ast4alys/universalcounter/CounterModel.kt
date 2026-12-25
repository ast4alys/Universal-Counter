package com.ast4alys.universalcounter

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds

data class HistorySelection(
    val period: HistoryPeriod = HistoryPeriod.WEEK,
    val offset: Long = 0L,
    val metric: HistoryMetric = HistoryMetric.UNITS,
    val selectedDay: LocalDate = LocalDate.now(),
)

data class CounterUiState(
    val selection: HistorySelection,
    val periodStart: LocalDate,
    val periodTitle: String,
    val snapshot: LedgerSnapshot,
    val axisScale: AxisScale,
    val notificationsEnabled: Boolean,
    val isAddingCounter: Boolean,
    val addCounterError: String?,
    val isDeletingTapId: Long?,
    val isArchivingCounterId: Long?,
)

sealed interface UiEvent {
    data class TapRemoved(val tap: DeletedTap) : UiEvent
    data class EntryDeleted(val tap: DeletedTap) : UiEvent
    data class CounterArchived(val counter: ArchivedCounter) : UiEvent
    data class CounterAdded(val id: Long) : UiEvent
    data class Message(val text: String) : UiEvent
}

private data class MutationFlags(
    val isAddingCounter: Boolean = false,
    val addCounterError: String? = null,
    val isDeletingTapId: Long? = null,
    val isArchivingCounterId: Long? = null,
)

class CounterModel(
    app: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(app) {

    private val ledger = (app as CounterApp).ledger
    private val prefs = app.getSharedPreferences(Controls.PREFS_NAME, Context.MODE_PRIVATE)

    private val periodFlow = MutableStateFlow(
        if (savedState.get<Boolean>(KEY_PERIOD_MONTH) == true) HistoryPeriod.MONTH else HistoryPeriod.WEEK,
    )
    private val offsetFlow = MutableStateFlow(
        (savedState.get<Long>(KEY_PERIOD_OFFSET) ?: 0L).coerceAtMost(0L),
    )
    private val metricFlow = MutableStateFlow(
        if (savedState.get<Boolean>(KEY_METRIC_SPENDING) == true) HistoryMetric.SPENDING else HistoryMetric.UNITS,
    )
    private val selectedDayFlow = MutableStateFlow(
        savedState.get<String>(KEY_SELECTED_DAY)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: LocalDate.now(),
    )

    private val notificationsEnabledFlow = MutableStateFlow(
        prefs.getBoolean(Controls.KEY_ENABLED, false),
    )
    private val mutationFlagsFlow = MutableStateFlow(MutationFlags())

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val dates = flow {
        var lastDate = LocalDate.now()
        emit(lastDate)
        while (true) {
            delay(1.seconds)
            val now = LocalDate.now()
            if (now != lastDate) {
                lastDate = now
                emit(now)
                Controls.refresh(getApplication())
            }
        }
    }.distinctUntilChanged()

    private val selectionFlow = combine(
        periodFlow,
        offsetFlow,
        metricFlow,
        selectedDayFlow,
    ) { period, offset, metric, selectedDay ->
        HistorySelection(
            period = period,
            offset = offset,
            metric = metric,
            selectedDay = selectedDay,
        )
    }

    private val dataFlow = combine(
        ledger.revision,
        dates,
        selectionFlow,
    ) { _, today, selection ->
        val start = periodStart(today, selection.period, selection.offset)
        val length = periodLength(start, selection.period)
        val activeSelectedDay = clampSelectedDay(selection.selectedDay, start, length, today)
        val snapshot = ledger.read(today, start, length, activeSelectedDay)
        val scale = when (selection.metric) {
            HistoryMetric.UNITS -> computeUnitsAxisScale(snapshot.days)
            HistoryMetric.SPENDING -> computeSpendingAxisScale(snapshot.days)
        }
        Triple(selection.copy(selectedDay = activeSelectedDay), start to snapshot, scale)
    }

    val uiState: StateFlow<CounterUiState?> = combine(
        dataFlow,
        notificationsEnabledFlow,
        mutationFlagsFlow,
    ) { (selection, startAndSnapshot, scale), notificationsEnabled, flags ->
        val (start, snapshot) = startAndSnapshot
        CounterUiState(
            selection = selection,
            periodStart = start,
            periodTitle = formatPeriodTitle(start, selection.period),
            snapshot = snapshot,
            axisScale = scale,
            notificationsEnabled = notificationsEnabled,
            isAddingCounter = flags.isAddingCounter,
            addCounterError = flags.addCounterError,
            isDeletingTapId = flags.isDeletingTapId,
            isArchivingCounterId = flags.isArchivingCounterId,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val notificationPreference: StateFlow<Boolean> = notificationsEnabledFlow.asStateFlow()

    fun setPeriod(period: HistoryPeriod) {
        val today = LocalDate.now()
        periodFlow.value = period
        offsetFlow.value = 0L
        savedState[KEY_PERIOD_MONTH] = (period == HistoryPeriod.MONTH)
        savedState[KEY_PERIOD_OFFSET] = 0L
        val start = periodStart(today, period, 0L)
        val length = periodLength(start, period)
        val nextSelected = clampSelectedDay(selectedDayFlow.value, start, length, today)
        selectedDayFlow.value = nextSelected
        savedState[KEY_SELECTED_DAY] = nextSelected.toString()
        // Intentionally keeps metricFlow unchanged when switching between Week and Month.
    }

    fun shiftPeriod(step: Long) {
        val today = LocalDate.now()
        val nextOffset = (offsetFlow.value + step).coerceAtMost(0L)
        offsetFlow.value = nextOffset
        savedState[KEY_PERIOD_OFFSET] = nextOffset
        val start = periodStart(today, periodFlow.value, nextOffset)
        val length = periodLength(start, periodFlow.value)
        val nextSelected = clampSelectedDay(selectedDayFlow.value, start, length, today)
        selectedDayFlow.value = nextSelected
        savedState[KEY_SELECTED_DAY] = nextSelected.toString()
    }

    fun setMetric(metric: HistoryMetric) {
        metricFlow.value = metric
        savedState[KEY_METRIC_SPENDING] = (metric == HistoryMetric.SPENDING)
    }

    fun selectDay(date: LocalDate) {
        selectedDayFlow.value = date
        savedState[KEY_SELECTED_DAY] = date.toString()
    }

    fun increment(counterId: Long) {
        val day = LocalDate.now()
        viewModelScope.launch {
            if (ledger.increment(counterId, day) != null) {
                Controls.refresh(getApplication())
            }
        }
    }

    fun decrement(counterId: Long) {
        val day = LocalDate.now()
        viewModelScope.launch {
            val removed = ledger.decrementLatest(counterId, day)
            if (removed != null) {
                Controls.refresh(getApplication())
                _events.send(UiEvent.TapRemoved(removed))
            }
        }
    }

    fun deleteEntry(tapId: Long) {
        if (mutationFlagsFlow.value.isDeletingTapId != null) return
        mutationFlagsFlow.value = mutationFlagsFlow.value.copy(isDeletingTapId = tapId)
        viewModelScope.launch {
            try {
                val deleted = ledger.deleteTap(tapId)
                if (deleted != null) {
                    Controls.refresh(getApplication())
                    _events.send(UiEvent.EntryDeleted(deleted))
                } else {
                    _events.send(UiEvent.Message("Entry was already removed."))
                }
            } finally {
                mutationFlagsFlow.value = mutationFlagsFlow.value.copy(isDeletingTapId = null)
            }
        }
    }

    fun undoDeleteTap(tapId: Long) {
        viewModelScope.launch {
            if (ledger.restoreTap(tapId)) {
                Controls.refresh(getApplication())
            }
        }
    }

    fun clearAddCounterError() {
        if (mutationFlagsFlow.value.addCounterError != null) {
            mutationFlagsFlow.value = mutationFlagsFlow.value.copy(addCounterError = null)
        }
    }

    fun addCounter(name: String, price: Long) {
        if (mutationFlagsFlow.value.isAddingCounter) return
        mutationFlagsFlow.value = mutationFlagsFlow.value.copy(
            isAddingCounter = true,
            addCounterError = null,
        )
        viewModelScope.launch {
            try {
                val id = ledger.add(name, price)
                Controls.refresh(getApplication())
                mutationFlagsFlow.value = mutationFlagsFlow.value.copy(isAddingCounter = false)
                _events.send(UiEvent.CounterAdded(id))
            } catch (e: Exception) {
                mutationFlagsFlow.value = mutationFlagsFlow.value.copy(
                    isAddingCounter = false,
                    addCounterError = e.message ?: "Could not save counter. Please try again.",
                )
            }
        }
    }

    fun archiveCounter(counterId: Long) {
        if (mutationFlagsFlow.value.isArchivingCounterId != null) return
        mutationFlagsFlow.value = mutationFlagsFlow.value.copy(isArchivingCounterId = counterId)
        viewModelScope.launch {
            try {
                val archived = ledger.archiveCounter(counterId)
                if (archived != null) {
                    Controls.refresh(getApplication())
                    _events.send(UiEvent.CounterArchived(archived))
                }
            } finally {
                mutationFlagsFlow.value = mutationFlagsFlow.value.copy(isArchivingCounterId = null)
            }
        }
    }

    fun undoArchiveCounter(counterId: Long) {
        viewModelScope.launch {
            if (ledger.restoreCounter(counterId)) {
                Controls.refresh(getApplication())
            }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(Controls.KEY_ENABLED, enabled).apply()
        notificationsEnabledFlow.value = enabled
        viewModelScope.launch {
            if (enabled) {
                Controls.refresh(getApplication())
            } else {
                Controls.cancelNotification(getApplication())
            }
        }
    }

    fun refreshExternalControls() {
        viewModelScope.launch {
            Controls.refresh(getApplication())
        }
    }

    companion object {
        private const val KEY_PERIOD_MONTH = "period_month"
        private const val KEY_PERIOD_OFFSET = "period_offset"
        private const val KEY_METRIC_SPENDING = "metric_spending"
        private const val KEY_SELECTED_DAY = "selected_day"
    }
}
