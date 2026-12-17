package xyz.crazyh.kscale3.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import xyz.crazyh.kscale3.domain.Measurement
import xyz.crazyh.kscale3.domain.UserProfile
import xyz.crazyh.kscale3.ui.components.BackHandler
import xyz.crazyh.kscale3.ui.components.ConfirmDialog
import xyz.crazyh.kscale3.ui.components.screenRoot
import xyz.crazyh.kscale3.ui.i18n.LocalAppLanguage
import xyz.crazyh.kscale3.ui.i18n.LocalStrings
import xyz.crazyh.kscale3.ui.i18n.formatDeviceTs
import xyz.crazyh.kscale3.ui.preview.previewMeasurements
import xyz.crazyh.kscale3.ui.preview.previewResult
import xyz.crazyh.kscale3.ui.preview.previewUsers
import xyz.crazyh.kscale3.ui.theme.KScaleTheme
import xyz.crazyh.kscale3.ui.vm.PendingMeasurement
import xyz.crazyh.kscale3.ui.vm.SessionViewModel

@Composable
fun ResultScreen(
    vm: SessionViewModel,
    onDone: () -> Unit,
) {
    val pending by vm.pendingResult.collectAsState()
    val users by vm.users.collectAsState()
    val latestByUser by vm.latestByUser.collectAsState()
    val saving by vm.saving.collectAsState()
    val saveError by vm.saveError.collectAsState()

    val p = pending
    if (p == null) {
        LaunchedEffect(Unit) { onDone() }
        Box(Modifier.screenRoot())
        return
    }

    val user = users.firstOrNull { it.id == p.userId }
    ResultContent(
        pending = p,
        user = user,
        previous = latestByUser[p.userId],
        saving = saving,
        saveError = saveError,
        onSave = vm::savePendingMeasurement,
        onDiscard = vm::discardPendingMeasurement,
    )
}

@Composable
private fun ResultContent(
    pending: PendingMeasurement,
    user: UserProfile?,
    previous: Measurement?,
    saving: Boolean,
    saveError: Boolean,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
) {
    val strings = LocalStrings.current

    var discard by rememberSaveable { mutableStateOf(false) }
    BackHandler { if (!saving) discard = true }
    val r = pending.result
    Column(Modifier.screenRoot().padding(horizontal = 16.dp)) {
        Row(Modifier.heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!saving) IconButton({ discard = true }) {
                Icon(
                    Icons.Filled.Close,
                    strings.commonClose
                )
            }
            Text(strings.resultTitle, style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            MeasurementSummary(
                r.weightKg, r.fatPct, r.heartRate, r.estimates, user, previous,
                resultTime = formatDeviceTs(r.deviceTs, LocalAppLanguage.current)
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (saveError) Text(
                strings.resultSaveFailed, Modifier.padding(bottom = 10.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error
            )
            if (saving) CircularProgressIndicator(Modifier.padding(bottom = 8.dp).size(22.dp))
            Button(
                onSave,
                Modifier.fillMaxWidth().heightIn(min = 56.dp),
                enabled = !saving && user != null
            ) {
                if (!saving) Icon(Icons.Filled.Check, null, Modifier.padding(end = 8.dp))
                Text(
                    when {
                        saving -> strings.resultSaving
                        user == null -> strings.resultSaveDone
                        saveError -> strings.retryFor(user.name)
                        else -> strings.saveFor(user.name)
                    }, style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
    if (discard && !saving) ConfirmDialog(
        strings.resultDiscardTitle, strings.resultDiscardMessage, strings.resultDiscard,
        onConfirm = { discard = false; onDiscard() }, onDismiss = { discard = false },
        cancelLabel = strings.keepResult, icon = Icons.Filled.Close,
    )
}

@Preview
@Composable
private fun ResultScreenPreview() {
    KScaleTheme {
        ResultContent(
            pending = PendingMeasurement(userId = 1, result = previewResult),
            user = previewUsers.first(),
            previous = previewMeasurements.getOrNull(1),
            saving = false,
            saveError = false,
            onSave = {},
            onDiscard = {},
        )
    }
}
