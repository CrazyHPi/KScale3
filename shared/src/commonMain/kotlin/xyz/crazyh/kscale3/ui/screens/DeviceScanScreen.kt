package xyz.crazyh.kscale3.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xyz.crazyh.kscale3.ble.BleAdvertisement
import xyz.crazyh.kscale3.isIosPlatform
import xyz.crazyh.kscale3.platform.rememberBluetoothPermission
import xyz.crazyh.kscale3.protocol.isValidMacAddress
import xyz.crazyh.kscale3.ui.components.BackHandler
import xyz.crazyh.kscale3.ui.components.Guidance
import xyz.crazyh.kscale3.ui.components.InfoBanner
import xyz.crazyh.kscale3.ui.components.KCard
import xyz.crazyh.kscale3.ui.components.MonoText
import xyz.crazyh.kscale3.ui.components.PrimaryAction
import xyz.crazyh.kscale3.ui.components.ScaleGlyph
import xyz.crazyh.kscale3.ui.components.ScaleState
import xyz.crazyh.kscale3.ui.components.ScreenTitle
import xyz.crazyh.kscale3.ui.components.screenRoot
import xyz.crazyh.kscale3.ui.i18n.LocalStrings
import xyz.crazyh.kscale3.ui.preview.previewDevice
import xyz.crazyh.kscale3.ui.theme.KScaleTheme
import xyz.crazyh.kscale3.ui.vm.SessionViewModel
import xyz.crazyh.kscale3.ui.vm.isLikelyScale

internal fun List<BleAdvertisement>.visibleDevices(onlyLikelyScales: Boolean): List<BleAdvertisement> =
    if (onlyLikelyScales) filter { it.isLikelyScale() } else this

/** 自动值随广播更新。开始编辑后保留用户输入，切换设备时清除上一台的覆盖值。 */
internal data class ScanSelection(val identifier: String? = null, val manualMac: String? = null) {
    fun select(id: String): ScanSelection =
        if (identifier == null || identifier == id) copy(identifier = id) else ScanSelection(id)

    fun macInput(selected: BleAdvertisement?): String =
        manualMac ?: selected?.suggestedMac.orEmpty()
}

private enum class Step { Saved, Prepare, Search, Confirm, Manual, Done }

@Composable
fun DeviceScanScreen(
    vm: SessionViewModel,
    onDone: () -> Unit,
    onAddMember: () -> Unit,
    onBack: (() -> Unit)?,
) {
    val t = LocalStrings.current
    val results by vm.scanResults.collectAsState()
    val scanning by vm.scanning.collectAsState()
    val error by vm.scanError.collectAsState()
    val debug by vm.debugEnabled.collectAsState()
    val count by vm.adCount.collectAsState()
    val device by vm.device.collectAsState()
    val users by vm.users.collectAsState()
    val permission = rememberBluetoothPermission()
    val ios = isIosPlatform()
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(if (device != null) Step.Saved else Step.Prepare) }
    var selection by remember { mutableStateOf(ScanSelection()) }
    var likelyOnly by rememberSaveable { mutableStateOf(true) }
    var editMac by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    val selected = results.find { it.identifier == selection.identifier }
    val mac = selection.macInput(selected)
    val visible = results.visibleDevices(likelyOnly)
    val colors = MaterialTheme.colorScheme

    DisposableEffect(vm) { onDispose { vm.stopScan() } }
    LaunchedEffect(step, scanning, visible.isEmpty()) {
        if (step == Step.Search && scanning && visible.isEmpty()) {
            delay(12_000)
            vm.stopScan()
        }
    }

    fun search() {
        selection = ScanSelection()
        saveFailed = false
        editMac = false
        step = Step.Search
        vm.startScan()
    }

    fun back() {
        if (saving) return
        saveFailed = false
        when (step) {
            Step.Saved -> onBack?.invoke()
            Step.Prepare -> if (device == null) onBack?.invoke() else step = Step.Saved
            Step.Search -> {
                vm.stopScan(); step = Step.Prepare
            }

            Step.Confirm, Step.Manual -> step = Step.Search
            Step.Done -> onDone()
        }
    }

    val canBack = when (step) {
        Step.Saved -> onBack != null
        Step.Prepare -> device != null || onBack != null
        else -> true
    }
    BackHandler(enabled = canBack || saving) { back() }
    Column(Modifier.screenRoot().imePadding().padding(horizontal = 16.dp)) {
        ScreenTitle(
            when (step) {
                Step.Manual -> t.scanManual
                Step.Saved -> t.settingsMyScale
                else -> t.scanTitle
            }, if (canBack && !saving && step != Step.Done) ::back else null
        )
        val index = when (step) {
            Step.Prepare -> 0
            Step.Search -> 1
            Step.Confirm, Step.Done -> 2
            else -> -1
        }
        if (index >= 0) ScanSteps(index)
        if (step == Step.Search && visible.isNotEmpty()) {
            LazyColumn(
                Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            t.scanChoose,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge
                        )
                        TextButton({ if (scanning) vm.stopScan() else search() }) {
                            Text(if (scanning) t.scanStop else t.scanRescan)
                        }
                    }
                    Text(
                        t.scanCheckLabel,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (error != null) Text(t.scanCheckBluetooth, color = colors.error)
                }
                items(visible, key = { it.identifier }) { adv ->
                    DeviceRow(adv, selection.identifier == adv.identifier) {
                        selection = selection.select(adv.identifier)
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().toggleable(
                            likelyOnly,
                            role = Role.Switch,
                            onValueChange = { likelyOnly = it }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(t.scanOnlyLikelyScales, Modifier.weight(1f))
                        Switch(likelyOnly, null)
                    }
                    if (debug) {
                        KCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(t.scanDebug, style = MaterialTheme.typography.titleMedium)
                                Text(t.scanBroadcastCount(count))
                                selected?.let { MonoText("BLE ${it.identifier} · ${it.rssi} dBm") }
                            }
                        }
                    }
                }
            }
            PrimaryAction(t.scanSelected, selected != null && selected in visible) {
                editMac = !mac.isValidMacAddress()
                step = Step.Confirm
            }
            Spacer(Modifier.height(24.dp))
            return@Column
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(if (step == Step.Prepare || step == Step.Search) 46.dp else 26.dp))
            if (step != Step.Manual) {
                val art = when (step) {
                    Step.Done, Step.Saved -> ScaleState.Saved
                    Step.Search -> if (scanning) ScaleState.Searching else ScaleState.Disconnected
                    Step.Prepare -> ScaleState.Searching
                    else -> ScaleState.Ready
                }
                ScaleGlyph(Modifier.size(if (index == 2) 174.dp else 220.dp), state = art)
                Spacer(Modifier.height(if (art == ScaleState.Searching) 54.dp else 32.dp))
            }
            when (step) {
                Step.Saved -> device?.let {
                    Guidance(it.name, t.scanSavedDevice)
                    MonoText("MAC  ${it.mac}")
                    Spacer(Modifier.height(28.dp))
                    InfoBanner(t.scanSavedHint)
                }

                Step.Prepare -> {
                    Guidance(t.scanWelcome, t.scanWake)
                    Text(
                        if (permission.granted) t.scanAllowed else t.scanPermissionRequired,
                        textAlign = TextAlign.Center,
                        color = colors.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Step.Search -> {
                    Guidance(
                        when {
                            error != null -> t.scanFailedTitle
                            scanning -> t.scanScanning
                            else -> t.scanNoResults
                        }, if (error != null) t.scanCheckBluetooth else t.scanWake
                    )
                    if (scanning) CircularProgressIndicator(Modifier.padding(12.dp))
                    if (debug) {
                        Text(t.scanBroadcastCount(count))
                        error?.detail?.let { MonoText(it) }
                    }
                }

                Step.Confirm, Step.Manual -> {
                    Guidance(
                        if (step == Step.Manual) t.scanMacSection else t.scanConfirmDevice,
                        selected?.name ?: t.scanCheckLabel
                    )
                    if (editMac || step == Step.Manual) {
                        OutlinedTextField(
                            mac, {
                            selection = selection.copy(manualMac = it)
                            saveFailed = false
                        }, label = { Text(t.scanMacSection) }, singleLine = true,
                            enabled = !saving, modifier = Modifier.fillMaxWidth(),
                            isError = mac.isNotBlank() && !mac.trim().isValidMacAddress(),
                            supportingText = {
                                Text(
                                    if (mac.isNotBlank() && !mac.trim().isValidMacAddress())
                                        t.scanSaveErrorInvalidMac else t.scanIosMacHint
                                )
                            })
                    } else {
                        KCard(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        t.scanMacSection,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    MonoText(mac)
                                }
                                TextButton(
                                    { editMac = true },
                                    enabled = !saving
                                ) { Text(t.commonEdit) }
                            }
                        }
                    }
                    if (saveFailed) Text(t.saveProblem, color = colors.error)
                }

                Step.Done -> Guidance(t.scanDone, device?.name.orEmpty())
            }
            if (step == Step.Done && users.isEmpty()) Text(
                t.scanDoneHint,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
        }
        when (step) {
            Step.Saved -> {
                PrimaryAction(t.scanUseSavedDevice, onClick = onDone)
                TextButton({ step = Step.Prepare }, Modifier.fillMaxWidth()) { Text(t.scanOther) }
            }

            Step.Prepare -> if (permission.granted) {
                PrimaryAction(t.scanStart) { search() }
            } else PrimaryAction(t.scanGrantPermission) { permission.request() }

            Step.Search -> {
                if (scanning) OutlinedButton(
                    vm::stopScan,
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text(t.scanStop) }
                else PrimaryAction(t.scanRescan) { search() }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    if (likelyOnly) TextButton({
                        likelyOnly = false
                        if (!scanning && results.isEmpty()) search()
                    }, Modifier.weight(1f)) { Text(t.scanShowAll) }
                    if (!ios) TextButton({
                        vm.stopScan()
                        selection = ScanSelection()
                        step = Step.Manual
                    }, Modifier.weight(1f)) { Text(t.scanManual) }
                }
            }

            Step.Confirm, Step.Manual -> {
                val valid = mac.trim()
                    .isValidMacAddress() || (!ios && mac.isBlank() && selected?.identifier?.isValidMacAddress() == true)
                PrimaryAction(
                    if (saving) t.resultSaving else if (device == null) t.scanFinish else t.scanSaveUpdate,
                    !saving && valid && (!ios || selected != null)
                ) {
                    saving = true
                    scope.launch {
                        try {
                            if (vm.saveDevice(selected?.name, selected?.identifier, mac)) step =
                                Step.Done
                            else saveFailed = true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            saveFailed = true
                        } finally {
                            saving = false
                        }
                    }
                }
            }

            Step.Done -> {
                if (users.isEmpty()) {
                    PrimaryAction(t.scanContinue, onClick = onAddMember)
                    TextButton(onDone, Modifier.fillMaxWidth()) { Text(t.registerLater) }
                } else PrimaryAction(t.scanUseSavedDevice, onClick = onDone)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ScanSteps(current: Int) {
    val t = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        listOf(t.scanPrepare, t.scanFind, t.scanConfirm).forEachIndexed { index, label ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (index > 0) HorizontalDivider(
                        Modifier.weight(1f),
                        color = if (index <= current) colors.primary else colors.outlineVariant
                    )
                    else Spacer(Modifier.weight(1f))
                    Surface(
                        Modifier.padding(horizontal = 6.dp).size(30.dp), shape = CircleShape,
                        color = if (index <= current) colors.primary else colors.surfaceContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (index < current) Icon(
                                Icons.Filled.Check,
                                null,
                                Modifier.size(18.dp)
                            )
                            else Text(
                                (index + 1).toString(),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    if (index < 2) HorizontalDivider(
                        Modifier.weight(1f),
                        color = if (index < current) colors.primary else colors.outlineVariant
                    )
                    else Spacer(Modifier.weight(1f))
                }
                Text(
                    label,
                    Modifier.padding(top = 6.dp),
                    color = if (index == current) colors.primary else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun DeviceRow(adv: BleAdvertisement, checked: Boolean, choose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val t = LocalStrings.current
    Surface(
        selected = checked, onClick = choose, modifier = Modifier.fillMaxWidth(),
        color = if (checked) colors.primaryContainer else colors.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large, border = BorderStroke(
            if (checked) 2.dp else 1.dp,
            if (checked) colors.primary else colors.outlineVariant
        )
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ScaleGlyph(Modifier.size(40.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(adv.name ?: t.scanUnknownDevice, style = MaterialTheme.typography.titleMedium)
                val mac = adv.suggestedMac
                if (mac == null) Text(t.scanUnknownMac, style = MaterialTheme.typography.bodySmall)
                else MonoText(mac)
            }
            Icon(
                if (checked) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                null, tint = if (checked) colors.primary else colors.outlineVariant
            )
        }
    }
}

@Preview
@Composable
private fun ScanPreview() {
    KScaleTheme { DeviceRow(BleAdvertisement(previewDevice.name, previewDevice.mac, -42), true) {} }
}
