package com.example.rafiqalquran.data

import kotlin.coroutines.cancellation.CancellationException

/** Result of a local data operation. Failures carry a classified [DataError]. */
sealed interface DataResult<out T> {

    data class Success<out T>(val value: T) : DataResult<T>

    data class Failure(val error: DataError) : DataResult<Nothing>
}

sealed class DataError(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** The underlying storage layer (Room, DataStore, file IO) failed. */
    class Storage(cause: Throwable) : DataError("Local storage operation failed", cause)

    /** Caller supplied invalid input, or stored data failed validation. */
    class Validation(reason: String) : DataError(reason)

    /** The operation would duplicate an existing unique record. */
    class Conflict(reason: String) : DataError(reason)

    /** Decryption or authentication of a backup failed. */
    class Crypto(reason: String, cause: Throwable? = null) : DataError(reason, cause)

    /** The input is a backup this app version cannot read. */
    class Unsupported(reason: String) : DataError(reason)

    /** A destructive operation was rejected because the caller did not confirm it. */
    class ConfirmationRequired(reason: String) : DataError(reason)

    /**
     * The internal restore journal exists but cannot be read or decrypted.
     *
     * Startup must not continue on possibly inconsistent data, and the journal must be kept so the
     * situation stays visible instead of being silently discarded.
     */
    class JournalUnreadable(reason: String, cause: Throwable? = null) : DataError(reason, cause)
}

internal inline fun <T> runDataCatching(block: () -> T): DataResult<T> =
    try {
        DataResult.Success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        DataResult.Failure(DataError.Storage(error))
    }

/** Like [runDataCatching] for blocks that already decide their own [DataResult]. */
internal inline fun <T> dataResultOf(block: () -> DataResult<T>): DataResult<T> =
    try {
        block()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        DataResult.Failure(DataError.Storage(error))
    }
