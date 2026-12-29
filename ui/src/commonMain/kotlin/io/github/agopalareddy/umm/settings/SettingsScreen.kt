package io.github.agopalareddy.umm.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.agopalareddy.umm.core.cleanup.CleanupLevel
import io.github.agopalareddy.umm.core.cleanup.Dictionary
import io.github.agopalareddy.umm.ui.LocalUmm
import io.github.agopalareddy.umm.core.data.ThemeMode
import io.github.agopalareddy.umm.core.data.UmmSettings

@Composable
fun SettingsHome(
    settings: UmmSettings,
    extraSettings: List<SettingsEntry>,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val umm = LocalUmm.current
    val platform = umm.platform
    Page("Settings", onBack) {
        Section("Voice typing") {
            val silence = settings.silenceTimeoutSec?.let { "stop after $it s of silence" } ?: "tap to stop"
            NavRow(Icons.Default.Mic, "Dictation", "${settings.defaultLevel.title()} by default · $silence") { onOpen(Routes.DICTATION) }
            extraSettings.forEach { entry -> NavRow(entry.icon, entry.title, entry.subtitle) { onOpen(entry.route) } }
            val languages = settings.keyboardLanguages.joinToString { LANGUAGES[it] ?: it }
            NavRow(Icons.Default.Translate, "Languages", languages) { onOpen(Routes.LANGUAGES) }
            val words = when (val n = settings.dictionary.size) {
                0 -> "Names and words Umm should spell your way"
                1 -> "1 word"
                else -> "$n words"
            }
            NavRow(Icons.AutoMirrored.Filled.MenuBook, "Dictionary", words) { onOpen(Routes.DICTIONARY) }
            NavRow(Icons.Default.Category, "App categories", "Cleanup level and script per app") { onOpen(Routes.CATEGORIES) }
        }
        Section("Models and keys") {
            NavRow(Icons.Default.AutoAwesome, "Models", settings.modelMode.label() + if (settings.zdrOnly) " · zero data retention" else "") { onOpen(Routes.MODELS) }
            val openRouterKey by umm.apiKeyStore.key.collectAsStateWithLifecycle()
            val googleKey by umm.geminiKeyStore.key.collectAsStateWithLifecycle()
            val keys = when {
                openRouterKey == null -> "OpenRouter not connected"
                googleKey == null -> "OpenRouter"
                else -> "OpenRouter and Google"
            }
            NavRow(Icons.Default.Key, "API keys", keys) { onOpen(Routes.KEYS) }
        }
        Section("App") {
            NavRow(Icons.Default.Palette, "Appearance", settings.themeMode.label() + if (settings.dynamicColor) " · dynamic theme" else "") { onOpen(Routes.APPEARANCE) }
            NavRow(Icons.Default.BarChart, "Stats", settings.statsSummary()) { onOpen(Routes.STATS) }
            if (platform.systemAppearance() == null) {
                val syncStatus by umm.sync?.status?.collectAsStateWithLifecycle(null) ?: remember { mutableStateOf(null) }
                val syncSubtitle = when (syncStatus) {
                    null, is io.github.agopalareddy.umm.sync.SyncStatus.NotPaired -> "Not paired"
                    is io.github.agopalareddy.umm.sync.SyncStatus.Syncing -> "Syncing…"
                    is io.github.agopalareddy.umm.sync.SyncStatus.Error -> "Sync failed"
                    is io.github.agopalareddy.umm.sync.SyncStatus.Idle -> "Paired"
                }
                NavRow(Icons.Default.Sync, "Sync", syncSubtitle) { onOpen(Routes.SYNC) }
            }
        }
        Section("About") {
            NavRow(Icons.Default.NewReleases, "What's new", null) { onOpen(Routes.WHATS_NEW) }
            NavRow(Icons.Default.Info, "About", "Version ${platform.appVersion()} · source on GitHub") {
                platform.openUrl("https://github.com/agopalareddy/umm")
            }
            NavRow(Icons.Default.Lock, "Privacy policy", null) {
                platform.openUrl(PRIVACY_POLICY_URL)
            }
        }
        Section("Support Umm") {
            NavRow(Icons.Default.Favorite, "Buy Me a Coffee", "One-off support") { platform.openUrl(BUY_ME_A_COFFEE_URL) }
            NavRow(Icons.Default.Favorite, "Ko-fi", "0% fee tips & monthly support") { platform.openUrl(KO_FI_URL) }
            NavRow(Icons.Default.Favorite, "Patreon", "Monthly membership") { platform.openUrl(PATREON_URL) }
        }
    }
}

const val PRIVACY_POLICY_URL = "https://agopalareddy.github.io/umm/privacy/"

@Composable
fun DictationPage(settings: UmmSettings, onBack: () -> Unit, onChange: SettingsChange) {
    Page("Dictation", onBack) {
        Section("Default cleanup level") {
            Text("Used for apps in Other, and for categories set to use the default.", style = MaterialTheme.typography.bodySmall)
            CleanupLevel.entries.forEach { level ->
                RadioRow(selected = settings.defaultLevel == level, onClick = { onChange { it.copy(defaultLevel = level) } }) {
                    Column {
                        Text(level.title())
                        Text(level.description(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Section("Stop after silence") {
            val timeout = settings.silenceTimeoutSec
            SwitchRow(checked = timeout != null, onCheckedChange = { on -> onChange { it.copy(silenceTimeoutSec = if (on) 3 else null) } }) {
                Text(if (timeout == null) "Off: tap to stop" else "$timeout seconds", Modifier.weight(1f))
            }
            if (timeout != null) {
                Slider(
                    value = timeout.toFloat(),
                    onValueChange = { v -> onChange { it.copy(silenceTimeoutSec = v.toInt()) } },
                    valueRange = 1f..10f,
                    steps = 8,
                )
            }
            Text("Double-tap the mic on the keyboard to keep recording through pauses for one dictation.", style = MaterialTheme.typography.bodySmall)
        }
        Section("After inserting text") {
            SwitchRow(checked = settings.switchBackAfterInsert, onCheckedChange = { on -> onChange { it.copy(switchBackAfterInsert = on) } }) {
                Text("Switch back to my previous keyboard", Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun LanguagesPage(settings: UmmSettings, onBack: () -> Unit, onChange: SettingsChange) {
    Page("Languages", onBack) {
        Section("Default") {
            LANGUAGES.forEach { (code, name) ->
                RadioRow(selected = settings.defaultLanguage == code, onClick = { onChange { it.copy(defaultLanguage = code) } }) {
                    Text(name)
                }
            }
        }
        Section("In the keyboard's language switch") {
            LANGUAGES.forEach { (code, name) ->
                CheckRow(
                    checked = code in settings.keyboardLanguages,
                    onCheckedChange = { checked ->
                        onChange {
                            val next = if (checked) it.keyboardLanguages + code else it.keyboardLanguages - code
                            it.copy(keyboardLanguages = LANGUAGES.keys.filter { k -> k in next }.ifEmpty { listOf("auto") })
                        }
                    },
                ) {
                    Text(name)
                }
            }
        }
    }
}

@Composable
fun DictionaryPage(settings: UmmSettings, onBack: () -> Unit, onChange: SettingsChange) {
    var text by remember { mutableStateOf("") }
    val terms = settings.dictionary
    val full = terms.size >= Dictionary.MAX_TERMS
    Page("Dictionary", onBack) {
        Text("Add names, places and jargon that Umm gets wrong. They are sent to OpenRouter with each dictation as spelling hints.")
        // More than one line is fine: pasting a list adds every line.
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Word or phrase, one per line") },
            supportingText = {
                Text(if (full) "The dictionary is full. Remove a word to add another." else "${terms.size} of ${Dictionary.MAX_TERMS}")
            },
            enabled = !full,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
        Button(
            onClick = {
                val added = Dictionary.parse(text)
                onChange { it.copy(dictionary = Dictionary.add(it.dictionary, added)) }
                text = ""
            },
            enabled = !full && text.isNotBlank(),
        ) { Text("Add") }
        if (terms.isNotEmpty()) {
            Section("Your words") {
                terms.forEach { term ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(term, Modifier.weight(1f))
                        IconButton(onClick = { onChange { it.copy(dictionary = it.dictionary - term) } }) {
                            Icon(Icons.Default.Close, contentDescription = "Remove $term")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppearancePage(settings: UmmSettings, onBack: () -> Unit, onChange: SettingsChange) {
    Page("Appearance", onBack) {
        Section("Theme") {
            ThemeMode.entries.forEach { mode ->
                RadioRow(selected = settings.themeMode == mode, onClick = { onChange { it.copy(themeMode = mode) } }) {
                    Text(mode.label())
                }
            }
        }
        // Desktops pass their accent through systemAppearance(); with no accent set, Umm's own colors stay.
        val desktop = LocalUmm.current.platform.systemAppearance() != null
        Section("Colors") {
            val supported = desktop || LocalUmm.current.platform.dynamicColors(dark = false) != null
            SwitchRow(
                checked = settings.dynamicColor && supported,
                enabled = supported,
                onCheckedChange = { on -> onChange { it.copy(dynamicColor = on) } },
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (desktop) "Use system accent color" else "Use Dynamic Theme")
                    if (!supported) Text("Needs Android 12 or newer", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (!desktop) Text("Applies to the app and the Umm keyboard.", style = MaterialTheme.typography.bodySmall)
    }
}

fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> "System default"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}

fun io.github.agopalareddy.umm.core.data.ModelMode.label() = when (this) {
    io.github.agopalareddy.umm.core.data.ModelMode.RECOMMENDED -> "Recommended"
    io.github.agopalareddy.umm.core.data.ModelMode.NEWEST_STT -> "Newest speech-to-text"
    io.github.agopalareddy.umm.core.data.ModelMode.MANUAL -> "Chosen by you"
}
