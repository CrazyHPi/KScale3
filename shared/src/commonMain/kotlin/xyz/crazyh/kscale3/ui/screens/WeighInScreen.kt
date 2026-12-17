package xyz.crazyh.kscale3.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import xyz.crazyh.kscale3.domain.Measurement
import xyz.crazyh.kscale3.domain.PairedDevice
import xyz.crazyh.kscale3.domain.UserProfile
import xyz.crazyh.kscale3.session.SessionError
import xyz.crazyh.kscale3.session.SessionState
import xyz.crazyh.kscale3.ui.components.BackHandler
import xyz.crazyh.kscale3.ui.components.Guidance
import xyz.crazyh.kscale3.ui.components.InitialAvatar
import xyz.crazyh.kscale3.ui.components.PrimaryAction
import xyz.crazyh.kscale3.ui.components.ScaleGlyph
import xyz.crazyh.kscale3.ui.components.ScaleState
import xyz.crazyh.kscale3.ui.components.rounded
import xyz.crazyh.kscale3.ui.components.screenRoot
import xyz.crazyh.kscale3.ui.i18n.LocalAppLanguage
import xyz.crazyh.kscale3.ui.i18n.LocalStrings
import xyz.crazyh.kscale3.ui.i18n.errorText
import xyz.crazyh.kscale3.ui.i18n.formatMonthDay
import xyz.crazyh.kscale3.ui.i18n.sessionGuide
import xyz.crazyh.kscale3.ui.preview.previewDevice
import xyz.crazyh.kscale3.ui.preview.previewMeasurements
import xyz.crazyh.kscale3.ui.preview.previewUsers
import xyz.crazyh.kscale3.ui.theme.KScaleTheme
import xyz.crazyh.kscale3.ui.vm.SessionViewModel

internal fun selectedMember(users: List<UserProfile>, id: Long?, mac: String?): UserProfile? =
    users.firstOrNull { it.id == id } ?: users.firstOrNull { it.isRegisteredOn(mac) }
    ?: users.firstOrNull()

@Composable
fun WeighInScreen(
    vm: SessionViewModel,
    onResultReady: () -> Unit,
    onGoRegister: () -> Unit,
    onGoDevice: () -> Unit,
    onAddMember: () -> Unit,
) {
    val users by vm.users.collectAsState()
    val device by vm.device.collectAsState()
    val id by vm.selectedId.collectAsState()
    val state by vm.sessionState.collectAsState()
    val busy by vm.busy.collectAsState()
    val blocked by vm.busyOrUnit.collectAsState()
    val registration by vm.registering.collectAsState()
    val pending by vm.pendingResult.collectAsState()
    val latest by vm.latestByUser.collectAsState()
    BackHandler(busy && registration == null, vm::cancelSession)
    LaunchedEffect(pending) { if (pending != null) onResultReady() }
    WeighInContent(
        users,
        device,
        id,
        if (registration == null) state else SessionState.Idle,
        busy && registration == null,
        blocked || pending != null,
        latest,
        vm::selectMember,
        vm::startWeighIn,
        vm::startRegistration,
        vm::cancelSession,
        onGoRegister,
        onGoDevice,
        onAddMember
    )
}

@Composable
private fun WeighInContent(
    users: List<UserProfile>, device: PairedDevice?, id: Long?, state: SessionState,
    busy: Boolean, blocked: Boolean, latest: Map<Long, Measurement>,
    select: (Long?) -> Unit, start: (UserProfile) -> Unit, register: (UserProfile) -> Unit,
    cancel: () -> Unit, manage: () -> Unit, pair: () -> Unit, add: () -> Unit,
) {
    val t = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val user = selectedMember(users, id, device?.mac)
    val registered = user?.isRegisteredOn(device?.mac) == true
    val error = (state as? SessionState.Failed)?.error
    val mismatch = error == SessionError.UserNotRecognised || error == SessionError.MissingTare
    val connecting =
        busy && (state == SessionState.Idle || state == SessionState.Connecting || state == SessionState.Handshaking)
    val showMembers = device != null && user != null && !busy && error == null
    val status = when {
        device == null -> t.weighDeviceUnpaired
        connecting -> t.weighDeviceConnecting
        busy -> t.settingsConnected
        else -> t.weighDevicePaired
    }
    val (title, hint) = when {
        device == null -> t.weighDeviceUnpaired to t.profileNoDeviceBanner
        user == null -> t.weighFirst to t.weighFirstHint
        connecting -> t.weighStateConnecting to t.weighConnectHint
        busy -> when (state) {
            SessionState.AwaitingMeasurement -> t.weighGuideTitle to t.weighGuideSubtitle
            SessionState.Committing, is SessionState.Done -> t.weighStateSaving to t.weighKeepConnected
            else -> t.weighStateSyncing to t.sessionGuide(state)
        }

        mismatch -> t.weighMismatch to t.weighVerify
        error != null -> t.weighStateFailed to if (error == SessionError.Disconnected) t.weighDisconnected else ""
        !registered -> t.weighRegisterFirst to t.weighRegisterHint
        else -> t.weighReady to t.weighReadyHint
    }
    Column(Modifier.screenRoot().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                t.weighTitle,
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(Modifier.width(12.dp))
            Row(
                Modifier.weight(1f).clickable(enabled = !blocked, onClick = pair)
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Bluetooth, null, Modifier.size(21.dp), tint = colors.primary)
                Text(
                    listOfNotNull(device?.name, status).joinToString(" · "),
                    Modifier.padding(start = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val artSize = (maxHeight * .47f).coerceIn(134.dp, 256.dp)
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (showMembers) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            t.weighMembers,
                            Modifier.weight(1f).padding(start = 8.dp),
                            style = MaterialTheme.typography.titleSmall
                        )
                        TextButton(manage, enabled = !blocked) { Text(t.weighManage) }
                    }
                    val listState = rememberLazyListState()
                    LaunchedEffect(user?.id, users.size) {
                        val index = users.indexOfFirst { it.id == user?.id }
                        val layout = listState.layoutInfo
                        val visible = layout.visibleItemsInfo.any {
                            it.index == index && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
                        }
                        if (index >= 0 && !visible) {
                            listState.scrollToItem(index)
                        }
                    }
                    LazyRow(
                        Modifier.fillMaxWidth(),
                        state = listState,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(users, key = { it.id }) { member ->
                            val selected = member.id == user?.id
                            val locked = !member.isRegisteredOn(device?.mac)
                            Surface(
                                selected = selected,
                                onClick = { select(member.id) },
                                enabled = !blocked,
                                shape = CircleShape,
                                color = if (selected) colors.secondaryContainer else colors.surfaceContainerLow,
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) colors.primary else colors.outlineVariant
                                ),
                            ) {
                                Row(
                                    Modifier.widthIn(136.dp, 216.dp).heightIn(min = 54.dp)
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(
                                        10.dp,
                                        Alignment.CenterHorizontally
                                    )
                                ) {
                                    InitialAvatar(
                                        member.name, 36.dp,
                                        containerColor = if (locked) colors.surfaceContainer else colors.primaryContainer,
                                        contentColor = if (locked) colors.onSurfaceVariant else colors.onPrimaryContainer,
                                    )
                                    Text(
                                        member.name,
                                        Modifier.weight(1f, fill = false),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    if (locked) Icon(
                                        Icons.Filled.Lock,
                                        t.usersUnregistered,
                                        Modifier.size(18.dp)
                                    )
                                    else if (selected) Icon(
                                        Icons.Filled.Check,
                                        null,
                                        Modifier.size(20.dp),
                                        colors.primary
                                    )
                                }
                            }
                        }
                        item {
                            OutlinedIconButton(add, Modifier.size(54.dp), enabled = !blocked) {
                                Icon(Icons.Filled.Add, t.usersAdd)
                            }
                        }
                    }
                } else if (user != null && device != null) {
                    Surface(
                        Modifier.fillMaxWidth().padding(top = 30.dp),
                        shape = CircleShape,
                        color = colors.secondaryContainer
                    ) {
                        Row(
                            Modifier.heightIn(min = 54.dp).padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Lock, null, Modifier.size(18.dp))
                            Text(
                                "${t.weighLocked} · ${user.name}",
                                Modifier.padding(start = 8.dp),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                ScaleGlyph(
                    Modifier.size(artSize), state = when {
                        connecting -> ScaleState.Searching
                        busy && state == SessionState.AwaitingMeasurement -> ScaleState.Measuring
                        error == SessionError.Disconnected -> ScaleState.Disconnected
                        else -> ScaleState.Ready
                    }
                )
                Guidance(title, hint)
                if (busy) CircularProgressIndicator(
                    Modifier.padding(12.dp).size(26.dp),
                    strokeWidth = 3.dp
                )
                if (error != null) Surface(
                    color = colors.errorContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        t.errorText(error),
                        Modifier.fillMaxWidth().padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(10.dp))
        when {
            busy -> OutlinedButton(
                cancel,
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) { Text(t.weighCancelOperation) }

            device == null || error == SessionError.MacInvalid -> PrimaryAction(
                if (device == null) t.weighGoPair else t.weighRecoveryEditMac, !blocked, pair
            )

            user == null -> PrimaryAction(t.usersAdd, !blocked, add)
            !registered || mismatch -> PrimaryAction(
                if (mismatch) t.reRegisterFor(user.name) else t.registerFor(user.name), !blocked,
            ) { register(user) }

            else -> PrimaryAction(
                when (error) {
                    null -> t.weighFor(user.name)
                    SessionError.Disconnected -> t.weighReconnect
                    else -> t.commonRetry
                }, !blocked
            ) { start(user) }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 54.dp), contentAlignment = Alignment.Center) {
            if (!blocked && error != null && error != SessionError.MacInvalid) {
                TextButton({ if (mismatch) select(null) else pair() }) {
                    Text(if (mismatch) t.weighRecoveryChangeUser else t.weighCheck)
                }
            } else if (!busy && user != null && registered) {
                latest[user.id]?.let { last ->
                    Text(
                        user.name + " · " + t.weighLastWeigh(
                            formatMonthDay(last.measuredAt, LocalAppLanguage.current),
                            "${last.weightKg.rounded(1)} kg"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun WeighInPreview() {
    KScaleTheme {
        WeighInContent(
            previewUsers, previewDevice, null, SessionState.Idle, false, false,
            mapOf(1L to previewMeasurements[1]), {}, {}, {}, {}, {}, {}, {})
    }
}
