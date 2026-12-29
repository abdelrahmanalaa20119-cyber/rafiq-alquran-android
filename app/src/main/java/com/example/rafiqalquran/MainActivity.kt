package com.example.rafiqalquran

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.rafiqalquran.data.RafiqContainerProvider
import com.example.rafiqalquran.data.backup.BackupRestorer
import com.example.rafiqalquran.data.backup.RestoreJournalFactory
import com.example.rafiqalquran.data.local.RafiqDatabaseProvider
import com.example.rafiqalquran.data.preferences.AppSettings
import com.example.rafiqalquran.data.preferences.SettingsDataStoreProvider
import com.example.rafiqalquran.data.preferences.ThemeMode
import com.example.rafiqalquran.startup.StartupRecoveryCoordinator
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Startup recovery must exist before any screen can read user data.
        val startupCoordinator = StartupRecoveryCoordinator(
            BackupRestorer(
                database = RafiqDatabaseProvider.get(this),
                settingsRepository = SettingsDataStoreProvider.settingsRepository(this),
                journal = RestoreJournalFactory.create(this),
            ),
        )

        val container = RafiqContainerProvider.get(this)

        setContent {
            val settings by container.settings.settings.collectAsState(initial = AppSettings())
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.AMOLED -> true
            }
            RafiqAlQuranTheme(
                darkTheme = darkTheme,
                amoled = settings.themeMode == ThemeMode.AMOLED,
            ) {
                RafiqApp(startupCoordinator = startupCoordinator, container = container)
            }
        }
    }
}
