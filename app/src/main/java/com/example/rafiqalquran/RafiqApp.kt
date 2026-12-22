package com.example.rafiqalquran

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.rafiqalquran.startup.StartupRecoveryCoordinator
import com.example.rafiqalquran.ui.startup.RafiqStartupGate
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme

/**
 * Application root.
 *
 * Startup recovery runs behind [RafiqStartupGate], so nothing reads user data until a pending
 * restore from a previous session has been completed or explicitly blocked.
 */
@Composable
fun RafiqApp(
    startupCoordinator: StartupRecoveryCoordinator,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        RafiqStartupGate(coordinator = startupCoordinator, modifier = modifier) {
            Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                FoundationScreen(modifier = Modifier.padding(innerPadding))
            }
        }
    }
}

/**
 * Application root without startup recovery, used by previews and by tests that host the UI
 * directly. Production entry points must use the coordinator overload.
 */
@Composable
fun RafiqApp(modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
            FoundationScreen(modifier = Modifier.padding(innerPadding))
        }
    }
}

@Composable
private fun FoundationScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.foundation_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(showBackground = true, locale = "ar")
@Composable
private fun RafiqAppPreview() {
    RafiqAlQuranTheme {
        RafiqApp()
    }
}
