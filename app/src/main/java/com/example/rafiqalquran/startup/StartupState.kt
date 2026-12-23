package com.example.rafiqalquran.startup

/**
 * What the app is allowed to do while it starts.
 *
 * The app only opens user data in [Ready]. Everything else is a gate: either the startup check is
 * still running, or a previous restore is unfinished and must not be papered over.
 */
sealed interface StartupState {

    /** Looking for an unfinished restore. No user data has been read yet. */
    data object Checking : StartupState

    /** A pending restore is being completed. No user data is shown. */
    data object Recovering : StartupState

    /** Startup finished; user data is consistent and may be read. */
    data object Ready : StartupState

    /** Startup cannot continue safely. The journal, if any, is preserved. */
    data class Blocked(
        val reason: StartupBlockReason,
        val detail: String? = null,
    ) : StartupState
}

enum class StartupBlockReason {

    /** The pending restore could not be completed; retrying is meaningful. */
    RecoveryFailed,

    /** The journal exists but cannot be read or decrypted; it is never discarded silently. */
    JournalUnreadable,

    /** The startup check itself failed unexpectedly. */
    Unexpected,
}

/** Single source of truth for whether the UI may read user data. */
val StartupState.exposesUserData: Boolean
    get() = this is StartupState.Ready
