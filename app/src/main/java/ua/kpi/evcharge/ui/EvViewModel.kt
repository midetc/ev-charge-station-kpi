package ua.kpi.evcharge.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ua.kpi.evcharge.EvApp
import ua.kpi.evcharge.data.ChargePort
import ua.kpi.evcharge.data.ChargingSession
import ua.kpi.evcharge.data.ChargingStation
import ua.kpi.evcharge.data.StationRepository
import ua.kpi.evcharge.domain.ChargeMath
import ua.kpi.evcharge.domain.SessionCsv
import ua.kpi.evcharge.domain.SessionState
import ua.kpi.evcharge.domain.StationStatus
import ua.kpi.evcharge.notify.ChargeNotifier

class EvViewModel(
    application: Application,
    private val repository: StationRepository
) : AndroidViewModel(application) {

    private val notifier = ChargeNotifier(application)
    private val gate = Mutex()

    val stations: StateFlow<List<ChargingStation>> = repository.observeStations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sessions: StateFlow<List<ChargingSession>> = repository.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val active: StateFlow<ChargingSession?> = repository.observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _powerHistory = MutableStateFlow<List<Float>>(emptyList())
    val powerHistory: StateFlow<List<Float>> = _powerHistory

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    init {
        viewModelScope.launch { repository.prepare() }
        viewModelScope.launch { tickLoop() }
    }

    fun stationFlow(id: Long) = repository.observeStation(id)
    fun portsFlow(stationId: Long) = repository.observePorts(stationId)
    fun allPortsFlow() = repository.observeAllPorts()

    fun clearMessage() {
        _message.value = null
    }

    fun saveStation(station: ChargingStation) {
        viewModelScope.launch {
            if (station.name.isBlank() || station.maxPowerKw <= 0.0 || station.pricePerKwh < 0.0) {
                _message.value = "Перевірте назву, потужність і ціну"
                return@launch
            }
            repository.saveStation(station)
        }
    }

    fun deleteStation(station: ChargingStation) {
        viewModelScope.launch {
            if (station.status == StationStatus.CHARGING) {
                _message.value = "Спочатку зупиніть зарядку"
                return@launch
            }
            repository.deleteStation(station)
        }
    }

    fun startCharge(station: ChargingStation, port: ChargePort, startSoc: Int, targetSoc: Int, batteryKwh: Double) {
        viewModelScope.launch {
            gate.withLock {
                if (repository.getActive() != null) {
                    _message.value = "Уже є активна сесія"
                    return@withLock
                }
                if (port.status != StationStatus.FREE) {
                    _message.value = "Порт недоступний: ${StationStatus.label(port.status)}"
                    return@withLock
                }
                if (batteryKwh <= 0.0 || targetSoc <= startSoc || startSoc !in 0..100 || targetSoc !in 1..100) {
                    _message.value = "Перевірте заряд батареї і межі SOC"
                    return@withLock
                }
                repository.startSession(station, port, startSoc, targetSoc, batteryKwh)
                _powerHistory.value = emptyList()
            }
        }
    }

    fun refreshCatalog() {
        viewModelScope.launch {
            try {
                val added = repository.refreshCatalog()
                val source = repository.catalogLabel()
                _message.value = if (added == 0) {
                    "Нових станцій у каталозі немає ($source)"
                } else {
                    "Додано станцій: $added · $source"
                }
            } catch (error: Exception) {
                _message.value = "Каталог не прочитано: ${error.message ?: "помилка мережі"}"
            }
        }
    }

    fun sessionsCsv(): String {
        val names = stations.value.associate { it.id to it.name }
        return SessionCsv.build(sessions.value, names)
    }

    fun stopCharge() {
        viewModelScope.launch {
            gate.withLock {
                val session = repository.getActive() ?: return@withLock
                repository.finishSession(
                    session.copy(
                        state = SessionState.STOPPED,
                        finishedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private suspend fun tickLoop() {
        while (true) {
            delay(1000)
            gate.withLock {
                val session = repository.getActive() ?: return@withLock
                val station = repository.getStation(session.stationId) ?: return@withLock
                val port = repository.getPort(session.portId)
                val cap = port?.maxPowerKw ?: station.maxPowerKw
                val next = ChargeMath.advance(session, cap, station.pricePerKwh, 1.0)
                _powerHistory.value = (_powerHistory.value + next.avgPowerKw.toFloat()).takeLast(60)
                if (ChargeMath.reachedTarget(next)) {
                    val done = next.copy(
                        state = SessionState.DONE,
                        finishedAt = System.currentTimeMillis()
                    )
                    repository.finishSession(done)
                    notifier.finished(station.name, done.energyKwh, done.costUah)
                } else {
                    repository.updateSession(next)
                }
            }
        }
    }

    companion object {
        fun factory(app: EvApp): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    @Suppress("UNCHECKED_CAST")
                    return EvViewModel(app, app.repository) as T
                }
            }
        }
    }
}
