package com.etrisad.zenith.data.model.recap

sealed interface RecapAvailability {

    data class Ready(
        val stats: RecapStats,
        val periodProgress: Int
    ) : RecapAvailability

    data class NotYet(val reason: String) : RecapAvailability
}
