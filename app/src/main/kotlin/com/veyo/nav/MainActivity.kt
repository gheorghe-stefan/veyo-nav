package com.veyo.nav

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.veyo.nav.nativecore.NativeCoreBridge

/**
 * Minimal M0 Compose shell. Contains no domain or navigation business logic.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val nativeStatus = NativeCoreBridge.healthCheck()
        setContent {
            MaterialTheme {
                VeyoPlaceholderScreen(
                    appVersion = BuildConfig.VERSION_NAME,
                    nativeStatus = nativeStatus,
                )
            }
        }
    }
}

@Composable
private fun VeyoPlaceholderScreen(
    appVersion: String,
    nativeStatus: String,
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Veyo Navigation",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = "Version $appVersion",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Milestone 0 — Skeleton & Contracts",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = "Native Core: $nativeStatus",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
