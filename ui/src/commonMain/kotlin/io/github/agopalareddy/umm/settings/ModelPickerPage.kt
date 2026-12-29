package io.github.agopalareddy.umm.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.agopalareddy.umm.core.data.UmmSettings
import io.github.agopalareddy.umm.core.openrouter.GeminiRoute
import io.github.agopalareddy.umm.core.openrouter.ModelInfo
import io.github.agopalareddy.umm.core.policy.DataPolicy
import io.github.agopalareddy.umm.ui.LocalUmm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Every model for one step. Picking one saves it and goes back to Models. */
@Composable
fun ModelPickerPage(speech: Boolean, onBack: () -> Unit) {
    val umm = LocalUmm.current
    val scope = rememberCoroutineScope()
    var models by remember { mutableStateOf<List<ModelInfo>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    var recommended by remember { mutableStateOf<String?>(null) }
    var policy by remember { mutableStateOf<DataPolicy?>(null) }
    var query by remember { mutableStateOf("") }
    var company by remember { mutableStateOf<String?>(null) }
    var warning by remember { mutableStateOf<ZdrWarning?>(null) }
    LaunchedEffect(attempt) {
        failed = false
        val settings = umm.settings.settings.first()
        policy = runCatching { umm.dataPolicy.current() }.getOrNull()?.withAppChoice(settings.zdrOnly)
        val pair = runCatching { umm.recommendations.current() }.getOrNull()?.let { if (speech) it.stt else it.cleanup }
        recommended = pair?.primary
        selected = (if (speech) settings.manualSttModel else settings.manualCleanupModel) ?: recommended
        val loaded = if (speech) umm.modelCatalog.sttModels()?.let { listOf(GeminiRoute.MODEL) + it } else umm.modelCatalog.chatModels()
        // The model in use and the recommended one first, so they don't have to be searched for.
        models = loaded?.sortedByDescending { if (it.id == selected) 2 else if (it.id == recommended) 1 else 0 }
        failed = loaded == null
    }
    fun save(id: String) {
        scope.launch {
            umm.settings.update { s: UmmSettings -> if (speech) s.copy(manualSttModel = id) else s.copy(manualCleanupModel = id) }
            onBack()
        }
    }
    // The desktop sidebar has no row for this page, so it needs its own way back.
    CompositionLocalProvider(LocalShowBack provides true) {
        Page(if (speech) "Speech to text" else "Cleanup", onBack, scrollable = false) {
            val all = models
            when {
                failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Couldn't load models")
                    TextButton(onClick = { attempt++ }) { Text("Retry") }
                }
                all == null -> Text("Loading…")
                else -> {
                    OutlinedTextField(query, { query = it }, label = { Text("Search models") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    val companies = remember(all) { topCompanies(all, 8) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        FilterChip(selected = company == null, onClick = { company = null }, label = { Text("All") })
                        companies.forEach { name ->
                            FilterChip(selected = company == name, onClick = { company = if (company == name) null else name }, label = { Text(name) })
                        }
                    }
                    val shown = all.filter {
                        (company == null || it.company() == company) && (it.id.contains(query, true) || it.name.contains(query, true))
                    }
                    if (shown.isEmpty()) Text("No models match.")
                    LazyColumn(Modifier.weight(1f)) {
                        items(shown, key = { it.id }) { m ->
                            val ok = policy?.allows(m.id) ?: true
                            RadioRow(
                                selected = m.id == selected,
                                dimmed = !ok,
                                onClick = { if (ok) save(m.id) else warning = ZdrWarning(m.shortName()) { save(m.id) } },
                            ) {
                                Column(Modifier.padding(vertical = 6.dp)) {
                                    Text(m.shortName(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    val price = if (m.id == GeminiRoute.MODEL.id) "uses your Google key" else m.price(speech)
                                    Text(listOfNotNull(m.company(), price).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                                    if (m.id == recommended) {
                                        Text("Recommended", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (!ok) Text("Not available with zero data retention", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    warning?.let { ZdrWarningDialog(it) { warning = null } }
}
