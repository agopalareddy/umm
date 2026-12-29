package io.github.agopalareddy.umm.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.agopalareddy.umm.core.data.ModelMode
import io.github.agopalareddy.umm.core.data.UmmSettings
import io.github.agopalareddy.umm.core.openrouter.GeminiRoute
import io.github.agopalareddy.umm.core.openrouter.ModelInfo
import io.github.agopalareddy.umm.core.policy.DataPolicy
import io.github.agopalareddy.umm.core.policy.ModelPlan
import io.github.agopalareddy.umm.core.policy.Recommendation
import io.github.agopalareddy.umm.ui.LocalUmm
import kotlinx.coroutines.launch

@Composable
fun ModelsScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val umm = LocalUmm.current
    val scope = rememberCoroutineScope()
    val settings by umm.settings.settings.collectAsStateWithLifecycle(UmmSettings())
    val zdr by remember { umm.dataPolicy.observe() }.collectAsStateWithLifecycle(null)
    var plan by remember { mutableStateOf<ModelPlan?>(null) }
    var policy by remember { mutableStateOf<DataPolicy?>(null) }
    var rec by remember { mutableStateOf<Recommendation?>(null) }
    var sttModels by remember { mutableStateOf<List<ModelInfo>>(emptyList()) }
    var chatModels by remember { mutableStateOf<List<ModelInfo>>(emptyList()) }
    var warning by remember { mutableStateOf<ZdrWarning?>(null) }
    LaunchedEffect(settings, zdr) {
        plan = runCatching { umm.modelPlan() }.getOrNull()
        policy = runCatching { umm.dataPolicy.current() }.getOrNull()
        rec = runCatching { umm.recommendations.current() }.getOrNull()
        sttModels = umm.modelCatalog.sttModels().orEmpty()
        chatModels = umm.modelCatalog.chatModels().orEmpty()
    }
    val account = policy
    val p = account?.withAppChoice(settings.zdrOnly)
    var checking by remember { mutableStateOf(false) }
    var zdrDialog by remember { mutableStateOf<ZdrCheck?>(null) }
    /** Turning ZDR off re-checks the account, since OpenRouter may still require it. */
    fun turnZdrOff() {
        checking = true
        scope.launch {
            val stillRequired = rec?.let { umm.dataPolicy.recheck(it) }
            umm.settings.update { it.copy(zdrOnly = false) }
            checking = false
            zdrDialog = when (stillRequired) {
                true -> ZdrCheck.STILL_REQUIRED
                null -> ZdrCheck.UNREACHABLE
                false -> null
            }
        }
    }
    /** The model that stops [mode] from working with the data policy, if any. */
    fun blockedModel(mode: ModelMode): String? = if (p == null || !p.enforced) null else when (mode) {
        ModelMode.RECOMMENDED -> rec?.let { r -> listOf(r.stt.primary, r.cleanup.primary).firstOrNull { !p.allows(it) } }
        ModelMode.NEWEST_STT -> sttModels.maxByOrNull { it.createdEpochSec }?.id?.takeIf { !p.allows(it) }
        ModelMode.MANUAL -> null
    }
    val speechNames = listOf(GeminiRoute.MODEL) + sttModels

    Page("Models", onBack) {
        val modes = listOf(
            ModelMode.RECOMMENDED to "Recommended",
            ModelMode.NEWEST_STT to "Newest",
            ModelMode.MANUAL to "My own",
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            modes.forEachIndexed { i, (mode, label) ->
                val blocked = blockedModel(mode)
                val choose = { scope.launch { umm.settings.update { it.copy(modelMode = mode) } }; Unit }
                SegmentedButton(
                    selected = settings.modelMode == mode,
                    onClick = {
                        if (blocked != null) warning = ZdrWarning(modelNamed(blocked, speechNames + chatModels).shortName(), choose) else choose()
                    },
                    shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                    // Equal thirds cut off "Recommended" on a phone.
                    modifier = Modifier.weight(if (mode == ModelMode.RECOMMENDED) 1.5f else 1f),
                    icon = {},
                ) { Text(label, maxLines = 1, modifier = Modifier.alpha(if (blocked != null) 0.45f else 1f)) }
            }
        }
        Text(
            if (blockedModel(settings.modelMode) != null) {
                "Not available with zero data retention, so Umm uses other models."
            } else {
                when (settings.modelMode) {
                    ModelMode.RECOMMENDED -> "Umm picks the models and keeps them up to date."
                    ModelMode.NEWEST_STT -> "Speech always uses the newest model on OpenRouter. Cleanup uses the recommended one."
                    ModelMode.MANUAL -> "You choose the model for each step."
                }
            },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        val manual = settings.modelMode == ModelMode.MANUAL
        /** Says why the user's own pick isn't the one in use. */
        fun replaced(pick: String?, models: List<ModelInfo>): String? =
            pick?.takeIf { manual && p?.allows(it) == false }
                ?.let { "${modelNamed(it, models).shortName()} isn't available with zero data retention." }
        val googleKey by umm.geminiKeyStore.key.collectAsStateWithLifecycle()
        StepCard(
            title = "Speech to text",
            models = plan?.stt?.map { modelNamed(it, speechNames) },
            note = replaced(settings.manualSttModel, speechNames),
            onChange = if (manual) ({ onOpen(Routes.MODELS_SPEECH) }) else null,
            onAddKey = if (plan?.stt?.firstOrNull() == GeminiRoute.MODEL.id && googleKey == null) ({ onOpen(Routes.KEYS) }) else null,
        )
        StepCard(
            title = "Cleanup",
            models = plan?.cleanup?.map { modelNamed(it, chatModels) },
            note = replaced(settings.manualCleanupModel, chatModels),
            onChange = if (manual) ({ onOpen(Routes.MODELS_CLEANUP) }) else null,
        )
        Section("Privacy") {
            val accountRequires = account?.enforced == true
            SwitchRow(
                checked = settings.zdrOnly || accountRequires,
                enabled = !checking,
                onCheckedChange = { on ->
                    if (on) scope.launch { umm.settings.update { it.copy(zdrOnly = true) } } else turnZdrOff()
                },
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Zero data retention only")
                    val note = when {
                        checking -> "Checking your OpenRouter account…"
                        accountRequires -> "Required by your OpenRouter account. Changes there take a few minutes to reach Umm."
                        else -> "Only use models whose providers don't keep your data"
                    }
                    Text(note, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    zdrDialog?.let { check -> ZdrStillRequired(check) { zdrDialog = null } }
    warning?.let { ZdrWarningDialog(it) { warning = null } }
}

/** The model one step uses, and the one it falls back to. [onChange] and [onAddKey] add their buttons. */
@Composable
private fun StepCard(
    title: String,
    models: List<ModelInfo>?,
    note: String?,
    onChange: (() -> Unit)?,
    onAddKey: (() -> Unit)? = null,
) {
    Section(title) {
        Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Column(Modifier.padding(16.dp)) {
                val main = models?.firstOrNull()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(main?.shortName() ?: "Loading…", style = MaterialTheme.typography.titleMedium)
                        if (main != null) {
                            val route = if (main.id == GeminiRoute.MODEL.id) "uses your Google key" else "through OpenRouter"
                            Text("${main.company()} · $route", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (onChange != null) OutlinedButton(onClick = onChange) { Text("Change") }
                }
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                if (onAddKey != null) {
                    Text(
                        "You haven't added a Google key, so Umm uses the backup below.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    OutlinedButton(onClick = onAddKey) { Text("Add your Google key") }
                }
                models?.getOrNull(1)?.let { backup ->
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Text("If it fails: ${backup.shortName()} (${backup.company()})", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

internal class ZdrWarning(val model: String, val proceed: () -> Unit)

@Composable
internal fun ZdrWarningDialog(warning: ZdrWarning, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Not available with zero data retention") },
        text = {
            Text(
                "${warning.model} has no provider with zero data retention. If you pick it anyway, Umm keeps using " +
                    "ZDR models instead.",
            )
        },
        confirmButton = { TextButton(onClick = { onDismiss(); warning.proceed() }) { Text("Pick anyway") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private enum class ZdrCheck { STILL_REQUIRED, UNREACHABLE }

@Composable
private fun ZdrStillRequired(check: ZdrCheck, onDismiss: () -> Unit) {
    val platform = LocalUmm.current.platform
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (check == ZdrCheck.STILL_REQUIRED) "Zero data retention is still on" else "Couldn't check") },
        text = {
            if (check == ZdrCheck.UNREACHABLE) {
                Text("Couldn't reach OpenRouter to check your account. Try again in a moment.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Your OpenRouter account still requires zero data retention, so Umm has to keep using ZDR " +
                            "models. Turn it off in OpenRouter's privacy settings first, then try again.",
                    )
                    // OpenRouter takes a while to apply the change, which looks like this check being wrong.
                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium) {
                        Text(
                            "Just turned it off? OpenRouter can take a few minutes to apply the change. " +
                                "Wait a bit, then try again.",
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                platform.openUrl(OPENROUTER_PRIVACY_URL)
            }) { Text("Open OpenRouter settings") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}
