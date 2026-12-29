package io.github.agopalareddy.umm.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.agopalareddy.umm.core.auth.ApiKeyStore
import io.github.agopalareddy.umm.core.auth.KeySource
import io.github.agopalareddy.umm.ui.LocalUmm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val OPENROUTER_KEYS_URL = "https://openrouter.ai/settings/keys"
private const val GOOGLE_KEYS_URL = "https://aistudio.google.com/apikey"

/** Every key Umm holds: what it is for, whether it works, and how to add, replace or remove it. */
@Composable
fun KeysPage(onBack: () -> Unit, onConnect: () -> Unit) {
    Page("API keys", onBack) {
        OpenRouterKeyCard(onConnect)
        Spacer(Modifier.height(16.dp))
        GoogleKeyCard()
    }
}

@Composable
private fun OpenRouterKeyCard(onConnect: () -> Unit) {
    val umm = LocalUmm.current
    val key by umm.apiKeyStore.key.collectAsStateWithLifecycle()
    val source by umm.apiKeyStore.source.collectAsStateWithLifecycle()
    val zdr by umm.dataPolicy.observe().collectAsStateWithLifecycle(null)
    val check = rememberKeyCheck(key)
    KeyCard(
        name = "OpenRouter",
        purpose = "Transcribes and cleans up what you say. Umm needs this key.",
        store = umm.apiKeyStore,
        required = true,
        rejected = check == KeyCheck.Rejected,
        keysUrl = OPENROUTER_KEYS_URL,
        // Every OpenRouter sign-in creates a new key, so only offer it when the current one can't be used.
        signIn = {
            when {
                key == null -> Button(onClick = onConnect) { Text("Connect with OpenRouter") }
                check == KeyCheck.Rejected -> Button(onClick = onConnect) { Text("Sign in again") }
            }
        },
    ) {
        InfoRow("Added by", source?.label() ?: "—")
        when (check) {
            KeyCheck.Checking -> InfoRow("Status", "Checking…")
            KeyCheck.Rejected -> InfoRow("Status", "Rejected by OpenRouter")
            KeyCheck.Unreachable -> InfoRow("Status", "Couldn't reach OpenRouter")
            is KeyCheck.Ok -> {
                InfoRow("Status", "Working")
                if (zdr?.enforced == true) InfoRow("Data policy", "Zero data retention required")
                if (check.info.label.isNotBlank() && !check.info.label.startsWith("sk-")) InfoRow("Name", check.info.label)
                check.info.usageMonthlyUsd?.let { InfoRow("Spent this month", usd(it)) }
                InfoRow("Spent in total", usd(check.info.usageUsd))
                InfoRow(
                    "Credit limit",
                    check.info.limitUsd?.let { limit ->
                        val left = check.info.limitRemainingUsd?.let { " · ${usd(it)} left" }.orEmpty()
                        val reset = check.info.limitReset?.let { ", resets $it" }.orEmpty()
                        usd(limit) + left + reset
                    } ?: "None",
                )
            }
        }
    }
}

@Composable
private fun GoogleKeyCard() {
    val umm = LocalUmm.current
    val key by umm.geminiKeyStore.key.collectAsStateWithLifecycle()
    val rejectedByGoogle = "Rejected by Google"
    val status by produceState("Checking…", key) {
        value = "Checking…"
        key?.let {
            value = when (umm.gemini.accepts(it)) {
                true -> "Working"
                false -> rejectedByGoogle
                null -> "Couldn't reach Google"
            }
        }
    }
    KeyCard(
        name = "Google",
        purpose = "Optional. Only for Gemini Transcribe 1, which sends your audio straight to Google. On Google's free tier, " +
            "Google may use it to improve its products. Add this key on each device you use.",
        store = umm.geminiKeyStore,
        required = false,
        rejected = key != null && status == rejectedByGoogle,
        keysUrl = GOOGLE_KEYS_URL,
    ) {
        InfoRow("Status", status)
    }
}

/** One provider's key. [details] shows below the masked key once there is one. */
@Composable
private fun KeyCard(
    name: String,
    purpose: String,
    store: ApiKeyStore,
    required: Boolean,
    rejected: Boolean,
    keysUrl: String,
    signIn: @Composable () -> Unit = {},
    details: @Composable ColumnScope.() -> Unit,
) {
    val umm = LocalUmm.current
    val scope = rememberCoroutineScope()
    val key by store.key.collectAsStateWithLifecycle()
    var pasting by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    val bad = rejected || (required && key == null)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when {
                bad -> MaterialTheme.colorScheme.errorContainer
                key == null -> MaterialTheme.colorScheme.surfaceVariant
                else -> MaterialTheme.colorScheme.primaryContainer
            },
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = when {
                    bad -> Icons.Default.Warning
                    key == null -> Icons.Default.Key
                    else -> Icons.Default.CheckCircle
                }
                Icon(icon, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(name, style = MaterialTheme.typography.titleMedium)
            }
            Text(purpose, style = MaterialTheme.typography.bodySmall)
            InfoRow("Key", key?.let(ApiKeyStore::mask) ?: "None saved")
            if (key != null) details()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                signIn()
                OutlinedButton(onClick = { pasting = !pasting }) {
                    Text(if (pasting) "Cancel" else if (key == null) "Paste a key" else "Replace key")
                }
                if (key == null) {
                    TextButton(onClick = { umm.platform.openUrl(keysUrl) }) { Text("Get a key") }
                } else {
                    TextButton(onClick = { confirmRemove = true }) { Text("Remove") }
                }
            }
            if (pasting) {
                PasteKeyField("$name key") {
                    pasting = false
                    // The desktop keyring may show an unlock prompt; keep that off the UI thread.
                    scope.launch(Dispatchers.IO) { store.set(it) }
                }
            }
        }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove your $name key?") },
            text = {
                Column {
                    Text("Umm will forget this key. The key itself stays in your $name account until you delete it there.")
                    TextButton(onClick = { umm.platform.openUrl(keysUrl) }) { Text("Manage keys on $name") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    scope.launch(Dispatchers.IO) { store.clear() }
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(128.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

private fun KeySource.label() = when (this) {
    KeySource.SIGNED_IN -> "Signed in with OpenRouter"
    KeySource.PASTED -> "API key you pasted"
    KeySource.DEVELOPER -> "Developer key (.env)"
}
