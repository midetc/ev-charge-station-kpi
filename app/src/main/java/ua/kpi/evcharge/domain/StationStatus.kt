package ua.kpi.evcharge.domain

object StationStatus {
    const val FREE = "FREE"
    const val BUSY = "BUSY"
    const val FAULT = "FAULT"
    const val CHARGING = "CHARGING"

    fun label(status: String): String = when (status) {
        FREE -> "Вільна"
        BUSY -> "Зайнята"
        FAULT -> "Несправна"
        CHARGING -> "Заряджає"
        else -> status
    }
}

object SessionState {
    const val ACTIVE = "ACTIVE"
    const val DONE = "DONE"
    const val STOPPED = "STOPPED"

    fun label(state: String): String = when (state) {
        ACTIVE -> "Триває"
        DONE -> "Завершено"
        STOPPED -> "Зупинено"
        else -> state
    }
}
