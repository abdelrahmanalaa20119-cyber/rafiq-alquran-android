package com.example.rafiqalquran.startup

import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.backup.PendingRecovery
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Runs the restore recovery that must happen before any feature reads user data.
 *
 * The coordinator owns the startup state and never advances to [StartupState.Ready] while a journal
 * is still pending: a failed recovery leaves the app [StartupState.Blocked], keeps the journal and
 * offers a retry, so the next attempt (or the next launch) can finish the job.
 */
class StartupRecoveryCoordinator(
    private val recovery: PendingRecovery,
) {

    private val _state = MutableStateFlow<StartupState>(StartupState.Checking)
    val state: StateFlow<StartupState> = _state.asStateFlow()

    private val gate = Mutex()

    /** True only after startup recovery has completed successfully. */
    val dataAccessAllowed: Boolean
        get() = _state.value.exposesUserData

    /**
     * Checks for and completes a pending restore.
     *
     * Safe to call again: it is a no-op once [StartupState.Ready] and is the retry entry point after
     * a block.
     */
    suspend fun start() {
        gate.withLock {
            if (_state.value is StartupState.Ready) return

            _state.value = StartupState.Checking

            val pending = try {
                recovery.hasPendingRecovery()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _state.value = StartupState.Blocked(StartupBlockReason.Unexpected, error.message)
                return
            }

            if (!pending) {
                _state.value = StartupState.Ready
                return
            }

            _state.value = StartupState.Recovering

            val result = try {
                recovery.recoverIfNeeded()
            } catch (cancellation: CancellationException) {
                // Cancellation is the caller giving up, not a recovery failure: let it propagate.
                // The state stays Recovering, so no user data becomes readable.
                throw cancellation
            } catch (error: Exception) {
                // A recovery that throws must never be treated as done. Fatal JVM errors are not
                // caught here on purpose: they are not recoverable application states.
                _state.value = StartupState.Blocked(
                    reason = StartupBlockReason.RecoveryFailed,
                    detail = error.message,
                )
                return
            }

            _state.value = when (result) {
                is DataResult.Success -> StartupState.Ready
                is DataResult.Failure -> StartupState.Blocked(
                    reason = result.error.toBlockReason(),
                    detail = result.error.message,
                )
            }
        }
    }

    private fun DataError.toBlockReason(): StartupBlockReason = when (this) {
        is DataError.JournalUnreadable -> StartupBlockReason.JournalUnreadable
        else -> StartupBlockReason.RecoveryFailed
    }
}
