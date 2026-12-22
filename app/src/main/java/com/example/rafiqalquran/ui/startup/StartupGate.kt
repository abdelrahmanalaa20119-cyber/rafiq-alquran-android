package com.example.rafiqalquran.ui.startup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import com.example.rafiqalquran.R
import com.example.rafiqalquran.startup.StartupBlockReason
import com.example.rafiqalquran.startup.StartupRecoveryCoordinator
import com.example.rafiqalquran.startup.StartupState
import kotlinx.coroutines.launch

/**
 * Blocks the UI until startup recovery has finished.
 *
 * [content] is composed only in [StartupState.Ready], so no feature can read user data while a
 * restore is pending, and a failed recovery shows an explicit error with a retry instead of
 * continuing on data that may be half-restored.
 */
@Composable
fun RafiqStartupGate(
    coordinator: StartupRecoveryCoordinator,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state by coordinator.state.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(coordinator) { coordinator.start() }

    when (val current = state) {
        is StartupState.Ready -> content()
        is StartupState.Blocked -> StartupBlockedScreen(
            state = current,
            onRetry = { scope.launch { coordinator.start() } },
            modifier = modifier,
        )
        StartupState.Checking -> StartupProgressScreen(
            message = stringResource(R.string.startup_checking),
            modifier = modifier,
        )
        StartupState.Recovering -> StartupProgressScreen(
            message = stringResource(R.string.startup_recovering),
            modifier = modifier,
        )
    }
}

@Composable
private fun StartupProgressScreen(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StartupBlockedScreen(
    state: StartupState.Blocked,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.startup_blocked_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = when (state.reason) {
                StartupBlockReason.JournalUnreadable -> stringResource(R.string.startup_blocked_journal)
                StartupBlockReason.RecoveryFailed, StartupBlockReason.Unexpected ->
                    stringResource(R.string.startup_blocked_recovery)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onRetry) {
            Text(text = stringResource(R.string.startup_retry))
        }
    }
}
