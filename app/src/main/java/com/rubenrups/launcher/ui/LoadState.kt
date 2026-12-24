package com.rubenrups.launcher.ui

import com.rubenrups.launcher.data.GlucoseState

/**
 * What a network-backed card is doing, so it can tell "still loading" from "offline / broken" instead of
 * showing a placeholder forever or vanishing. [Error] may carry the last good [stale] data.
 */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Error<T>(val message: String, val stale: T? = null) : Load<T>
    data class Data<T>(val value: T) : Load<T>
}

/** Glucose card state: [GlucoseState] mapped onto [Load]; "not configured" is decided by the caller. */
internal fun glucoseLoad(state: GlucoseState): Load<com.rubenrups.launcher.data.GlucoseSnapshot> {
    val snapshot = state.snapshot
    return when {
        state.error != null -> Load.Error(state.error, snapshot)
        snapshot != null -> Load.Data(snapshot)
        else -> Load.Loading
    }
}

/** Weather: a non-empty fetch is data; a failed fetch is an error (keeping the last hours); no answer yet is loading. */
internal fun <T> fetchLoad(previous: Load<List<T>>, fresh: List<T>?, failMessage: String): Load<List<T>> = when {
    !fresh.isNullOrEmpty() -> Load.Data(fresh)
    previous is Load.Data -> Load.Error(failMessage, previous.value)
    previous is Load.Error -> Load.Error(failMessage, previous.stale)
    else -> Load.Error(failMessage)
}

/** Agenda: without READ_CALENDAR the card asks for access rather than hiding. */
internal enum class AgendaMode { NEEDS_PERMISSION, EMPTY, EVENTS }

internal fun agendaMode(hasPermission: Boolean, eventCount: Int): AgendaMode = when {
    !hasPermission -> AgendaMode.NEEDS_PERMISSION
    eventCount == 0 -> AgendaMode.EMPTY
    else -> AgendaMode.EVENTS
}

/** Whether the weather card is shown at all: loading hides it (nothing to show yet); errors keep it with a retry hint. */
internal fun <T> weatherVisible(load: Load<List<T>>): Boolean = load !is Load.Loading
