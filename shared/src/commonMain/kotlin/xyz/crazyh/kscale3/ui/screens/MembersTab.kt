package xyz.crazyh.kscale3.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.crazyh.kscale3.domain.Measurement
import xyz.crazyh.kscale3.domain.PairedDevice
import xyz.crazyh.kscale3.domain.Sex
import xyz.crazyh.kscale3.domain.UserProfile
import xyz.crazyh.kscale3.ui.components.ConfirmDialog
import xyz.crazyh.kscale3.ui.components.EmptyState
import xyz.crazyh.kscale3.ui.components.InfoBanner
import xyz.crazyh.kscale3.ui.components.InitialAvatar
import xyz.crazyh.kscale3.ui.components.KCard
import xyz.crazyh.kscale3.ui.components.rounded
import xyz.crazyh.kscale3.ui.i18n.LocalAppLanguage
import xyz.crazyh.kscale3.ui.i18n.LocalStrings
import xyz.crazyh.kscale3.ui.i18n.formatMonthDay
import xyz.crazyh.kscale3.ui.preview.previewDevice
import xyz.crazyh.kscale3.ui.preview.previewMeasurements
import xyz.crazyh.kscale3.ui.preview.previewUsers
import xyz.crazyh.kscale3.ui.theme.KScaleTheme

@Composable
internal fun MembersTab(
    users: List<UserProfile>,
    latestByUser: Map<Long, Measurement>,
    device: PairedDevice?,
    busy: Boolean,
    onAddMember: () -> Unit,
    onEditMember: (Long) -> Unit,
    onDeleteMember: (UserProfile) -> Unit,
    onRegister: (UserProfile) -> Unit,
) {
    val t = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    var pending by remember { mutableStateOf<UserProfile?>(null) }
    if (users.isEmpty()) {
        EmptyState(
            t.historyNoMembers, t.membersEmpty, Modifier.fillMaxSize(), t.usersAdd,
            onAddMember, Icons.Filled.PersonAdd
        )
        return
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 24.dp, 16.dp, 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        t.membersCount(users.size),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        t.membersRegisteredCount(users.count { it.isRegisteredOn(device?.mac) }),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
                    )
                }
            }
            item {
                InfoBanner(
                    if (device == null) t.profileNoDeviceBanner else t.membersRegisterHint,
                    icon = Icons.Outlined.Info
                )
            }
            items(users, key = { it.id }) { user ->
                val latest = latestByUser[user.id]
                val registered = user.isRegisteredOn(device?.mac)
                var menu by remember { mutableStateOf(false) }
                KCard(
                    Modifier.fillMaxWidth(),
                    onClick = if (busy) null else ({ onEditMember(user.id) })
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
                        Row(
                            Modifier.heightIn(min = 74.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            InitialAvatar(user.name, 52.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(
                                    user.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontSize = 18.sp
                                )
                                Text(
                                    t.membersProfileLine(
                                        user.sex == Sex.Male,
                                        user.age,
                                        user.heightCm
                                    ),
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Box {
                                IconButton({ menu = true }, enabled = !busy) {
                                    Icon(Icons.Outlined.MoreVert, t.detailMore)
                                }
                                DropdownMenu(menu, { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(t.editTitle) },
                                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                        onClick = { menu = false; onEditMember(user.id) })
                                    DropdownMenuItem(
                                        text = { Text(t.commonDelete, color = colors.error) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.Delete,
                                                null,
                                                tint = colors.error
                                            )
                                        },
                                        onClick = { menu = false; pending = user })
                                }
                            }
                        }
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = .5f))
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val value = latest?.let {
                                t.membersLastWeighLine(
                                    "${it.weightKg.rounded(1)} kg",
                                    formatMonthDay(it.measuredAt, LocalAppLanguage.current)
                                )
                            } ?: t.membersNoMeasurements
                            if (registered) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    null,
                                    Modifier.size(19.dp),
                                    colors.primary
                                )
                                Text(
                                    t.membersRegisteredOnScale,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primary
                                )
                                Text(
                                    value,
                                    Modifier.weight(1.1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.End,
                                    color = colors.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    value,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant
                                )
                                Button(
                                    { onRegister(user) },
                                    enabled = !busy && device != null
                                ) { Text(t.usersRegister) }
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onAddMember,
            icon = { Icon(Icons.Filled.PersonAdd, null) }, text = { Text(t.usersAdd) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        )
    }
    pending?.let { user ->
        ConfirmDialog(
            t.membersDeleteTitle(user.name), t.membersDeleteMessage, t.commonDelete,
            onConfirm = { pending = null; onDeleteMember(user) }, onDismiss = { pending = null })
    }
}

@Preview
@Composable
private fun MembersTabPreview() {
    KScaleTheme {
        MembersTab(
            users = previewUsers,
            latestByUser = mapOf(previewUsers.first().id to previewMeasurements.first()),
            device = previewDevice,
            busy = false,
            onAddMember = {},
            onEditMember = {},
            onDeleteMember = {},
            onRegister = {},
        )
    }
}
