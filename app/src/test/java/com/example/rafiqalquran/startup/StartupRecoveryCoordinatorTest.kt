package com.example.rafiqalquran.startup

import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.backup.PendingRecovery
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupRecoveryCoordinatorTest {

    @Test
    fun normalStartupWithoutAJournalBecomesReady() = runBlocking {
        val recovery = FakeRecovery(pending = false)
        val coordinator = StartupRecoveryCoordinator(recovery)

        assertEquals(StartupState.Checking, coordinator.state.value)
        assertFalse(coordinator.dataAccessAllowed)

        coordinator.start()

        assertEquals(StartupState.Ready, coordinator.state.value)
        assertTrue(coordinator.dataAccessAllowed)
        assertEquals("no journal means nothing to recover", 0, recovery.recoverCalls)
    }

    @Test
    fun pendingRestoreIsRecoveredAutomaticallyAtStartup() = runBlocking {
        val recovery = FakeRecovery(pending = true, result = DataResult.Success(true))
        val coordinator = StartupRecoveryCoordinator(recovery)

        coordinator.start()

        assertEquals(1, recovery.recoverCalls)
        assertEquals(StartupState.Ready, coordinator.state.value)
        assertTrue(coordinator.dataAccessAllowed)
    }

    @Test
    fun userDataIsNotExposedWhileRecoveryIsRunning() = runBlocking {
        val recovery = FakeRecovery(pending = true, blockRecovery = true)
        val coordinator = StartupRecoveryCoordinator(recovery)

        val job = launch(Dispatchers.Default) { coordinator.start() }
        withTimeout(5_000) {
            while (coordinator.state.value != StartupState.Recovering) yield()
        }

        assertEquals(StartupState.Recovering, coordinator.state.value)
        assertFalse(coordinator.state.value.exposesUserData)
        assertFalse(coordinator.dataAccessAllowed)

        recovery.finishRecovery()
        withTimeout(5_000) { job.join() }

        assertEquals(StartupState.Ready, coordinator.state.value)
        assertTrue(coordinator.dataAccessAllowed)
    }

    @Test
    fun failedRecoveryBlocksAccessAndKeepsRetryAvailable() = runBlocking {
        val recovery = FakeRecovery(
            pending = true,
            result = DataResult.Failure(DataError.Storage(IOException("simulated failure"))),
        )
        val coordinator = StartupRecoveryCoordinator(recovery)

        coordinator.start()

        val blocked = coordinator.state.value as StartupState.Blocked
        assertEquals(StartupBlockReason.RecoveryFailed, blocked.reason)
        assertFalse(coordinator.dataAccessAllowed)

        recovery.result = DataResult.Success(true)
        coordinator.start()

        assertEquals(StartupState.Ready, coordinator.state.value)
        assertEquals("a retry must run recovery again", 2, recovery.recoverCalls)
        assertTrue(coordinator.dataAccessAllowed)
    }

    @Test
    fun unreadableJournalBlocksWithItsOwnReason() = runBlocking {
        val recovery = FakeRecovery(
            pending = true,
            result = DataResult.Failure(
                DataError.JournalUnreadable("journal cannot be read"),
            ),
        )
        val coordinator = StartupRecoveryCoordinator(recovery)

        coordinator.start()

        val blocked = coordinator.state.value as StartupState.Blocked
        assertEquals(StartupBlockReason.JournalUnreadable, blocked.reason)
        assertFalse(coordinator.dataAccessAllowed)
    }

    @Test
    fun unexpectedRecoveryExceptionBlocksInsteadOfBecomingReady() = runBlocking {
        val recovery = FakeRecovery(
            pending = true,
            throwOnRecover = IllegalStateException("unexpected recovery failure"),
        )
        val coordinator = StartupRecoveryCoordinator(recovery)

        coordinator.start()

        val blocked = coordinator.state.value as StartupState.Blocked
        assertEquals(StartupBlockReason.RecoveryFailed, blocked.reason)
        assertEquals("unexpected recovery failure", blocked.detail)
        assertFalse(coordinator.dataAccessAllowed)
        assertNotEquals(StartupState.Ready, coordinator.state.value)
    }

    @Test
    fun retrySucceedsAfterAnUnexpectedExceptionIsResolved() = runBlocking {
        val recovery = FakeRecovery(
            pending = true,
            throwOnRecover = IllegalStateException("transient failure"),
        )
        val coordinator = StartupRecoveryCoordinator(recovery)

        coordinator.start()
        assertTrue(coordinator.state.value is StartupState.Blocked)

        recovery.throwOnRecover = null
        recovery.result = DataResult.Success(true)
        coordinator.start()

        assertEquals(StartupState.Ready, coordinator.state.value)
        assertTrue(coordinator.dataAccessAllowed)
        assertEquals(2, recovery.recoverCalls)
    }

    @Test
    fun cancellationIsPropagatedAndNeverExposesData() = runBlocking {
        val recovery = FakeRecovery(pending = true, blockRecovery = true)
        val coordinator = StartupRecoveryCoordinator(recovery)

        val job = launch(Dispatchers.Default) { coordinator.start() }
        withTimeout(5_000) {
            while (coordinator.state.value != StartupState.Recovering) yield()
        }

        job.cancel()
        job.join()

        assertTrue("cancellation must not be swallowed", job.isCancelled)
        assertEquals(
            "a cancelled start must not advance the state",
            StartupState.Recovering,
            coordinator.state.value,
        )
        assertFalse(coordinator.dataAccessAllowed)
        assertNotEquals(StartupState.Ready, coordinator.state.value)
    }

    @Test
    fun aCancelledStartDoesNotPoisonTheNextAttempt() = runBlocking {
        val recovery = FakeRecovery(pending = true, blockRecovery = true)
        val coordinator = StartupRecoveryCoordinator(recovery)

        val job = launch(Dispatchers.Default) { coordinator.start() }
        withTimeout(5_000) {
            while (coordinator.state.value != StartupState.Recovering) yield()
        }
        job.cancel()
        job.join()

        recovery.finishRecovery()
        coordinator.start()

        assertEquals(StartupState.Ready, coordinator.state.value)
        assertTrue(coordinator.dataAccessAllowed)
    }

    @Test
    fun failedPendingCheckBlocksStartup() = runBlocking {
        val recovery = FakeRecovery(pending = true, checkError = IOException("storage gone"))
        val coordinator = StartupRecoveryCoordinator(recovery)

        coordinator.start()

        val blocked = coordinator.state.value as StartupState.Blocked
        assertEquals(StartupBlockReason.Unexpected, blocked.reason)
        assertFalse(coordinator.dataAccessAllowed)
        assertEquals(0, recovery.recoverCalls)
    }

    @Test
    fun startIsANoOpOnceReady() = runBlocking {
        val recovery = FakeRecovery(pending = true, result = DataResult.Success(true))
        val coordinator = StartupRecoveryCoordinator(recovery)

        coordinator.start()
        coordinator.start()

        assertEquals("recovery must not run twice", 1, recovery.recoverCalls)
    }

    @Test
    fun onlyReadyExposesUserData() {
        assertFalse(StartupState.Checking.exposesUserData)
        assertFalse(StartupState.Recovering.exposesUserData)
        assertFalse(StartupState.Blocked(StartupBlockReason.RecoveryFailed).exposesUserData)
        assertTrue(StartupState.Ready.exposesUserData)
    }

    private class FakeRecovery(
        var pending: Boolean = false,
        var result: DataResult<Boolean> = DataResult.Success(true),
        var checkError: Exception? = null,
        var throwOnRecover: Exception? = null,
        private val blockRecovery: Boolean = false,
    ) : PendingRecovery {

        var recoverCalls = 0
        private val gate = CompletableDeferred<Unit>()

        override suspend fun hasPendingRecovery(): Boolean {
            checkError?.let { throw it }
            return pending
        }

        override suspend fun recoverIfNeeded(): DataResult<Boolean> {
            recoverCalls += 1
            if (blockRecovery) gate.await()
            throwOnRecover?.let { throw it }
            return result
        }

        fun finishRecovery() {
            gate.complete(Unit)
        }
    }
}
