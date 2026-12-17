package xyz.crazyh.kscale3.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import xyz.crazyh.kscale3.di.AppContainer
import xyz.crazyh.kscale3.domain.PairedDevice
import xyz.crazyh.kscale3.domain.Sex
import xyz.crazyh.kscale3.domain.UserProfile
import xyz.crazyh.kscale3.domain.UserProfileDraft
import xyz.crazyh.kscale3.ui.components.BackHandler
import xyz.crazyh.kscale3.ui.components.Guidance
import xyz.crazyh.kscale3.ui.components.InfoBanner
import xyz.crazyh.kscale3.ui.components.InitialAvatar
import xyz.crazyh.kscale3.ui.components.PrimaryAction
import xyz.crazyh.kscale3.ui.components.ScreenTitle
import xyz.crazyh.kscale3.ui.components.rounded
import xyz.crazyh.kscale3.ui.components.screenRoot
import xyz.crazyh.kscale3.ui.i18n.LocalStrings
import xyz.crazyh.kscale3.ui.preview.previewDevice
import xyz.crazyh.kscale3.ui.preview.previewUsers
import xyz.crazyh.kscale3.ui.theme.KScaleTheme
import xyz.crazyh.kscale3.ui.vm.SessionViewModel

@Composable
fun UserEditScreen(
    container: AppContainer,
    vm: SessionViewModel,
    userId: Long?,
    onBack: () -> Unit,
) {
    val t = LocalStrings.current
    val device by vm.device.collectAsState()
    val users by vm.users.collectAsState()
    val busy by vm.busyOrUnit.collectAsState()
    val scope = rememberCoroutineScope()
    var createdId by rememberSaveable { mutableStateOf<Long?>(null) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val member = users.firstOrNull { it.id == (createdId ?: userId) }
    if ((createdId ?: userId) != null && member == null) {
        Box(
            Modifier.screenRoot(),
            contentAlignment = Alignment.Center
        ) { CircularProgressIndicator() }
        return
    }
    if (createdId != null && member != null) {
        Column(Modifier.screenRoot().padding(horizontal = 16.dp)) {
            ScreenTitle(t.registerTitle, onBack)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(top = 100.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                InitialAvatar(member.name, 96.dp)
                Spacer(Modifier.height(36.dp))
                Guidance(
                    t.profileSaved(member.name),
                    device?.let { t.registerOn(it.name) } ?: t.profileNoDeviceBanner)
                if (device != null) Text(
                    t.registerVerify(member.name),
                    textAlign = TextAlign.Center
                )
            }
            if (device != null) PrimaryAction(t.registerContinue, !busy) {
                vm.startRegistration(member)
                onBack()
            }
            TextButton(
                onBack,
                Modifier.fillMaxWidth().padding(vertical = 16.dp)
            ) { Text(t.registerLater) }
        }
        return
    }
    BackHandler(saving) {}
    UserEditForm(member, device, busy || saving, failed, onBack) { draft, register ->
        if (!saving) {
            saving = true
            failed = false
            scope.launch {
                try {
                    if (member == null) {
                        val id = container.userRepository.insert(draft)
                        vm.selectMember(id)
                        if (device != null) createdId = id else onBack()
                    } else {
                        val updated = member.copy(
                            name = draft.name, sex = draft.sex, age = draft.age,
                            heightCm = draft.heightCm, goalWeightKg = draft.goalWeightKg
                        )
                        container.userRepository.update(updated)
                        if (register) vm.startRegistration(updated)
                        onBack()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed = true
                } finally {
                    saving = false
                }
            }
        }
    }
}

@Composable
private fun UserEditForm(
    member: UserProfile?, device: PairedDevice?, busy: Boolean, failed: Boolean,
    back: () -> Unit, save: (UserProfileDraft, Boolean) -> Unit,
) {
    val t = LocalStrings.current
    val registered = member?.isRegisteredOn(device?.mac) == true
    var name by rememberSaveable { mutableStateOf(member?.name.orEmpty()) }
    var male by rememberSaveable { mutableStateOf(member?.sex != Sex.Female) }
    var age by rememberSaveable { mutableStateOf(member?.age?.toString() ?: "30") }
    var height by rememberSaveable { mutableStateOf(member?.heightCm?.toString() ?: "170") }
    var goal by rememberSaveable { mutableStateOf(member?.goalWeightKg?.rounded(1).orEmpty()) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val ageValue = age.toIntOrNull()
    val heightValue = height.toIntOrNull()
    val goalValue = goal.trim().replace(',', '.').toDoubleOrNull()
    val invalidGoal =
        goal.isNotBlank() && (goalValue == null || !goalValue.isFinite() || goalValue <= 0.0)

    fun submit(register: Boolean) {
        attempted = true
        if (name.isBlank() || ageValue == null || ageValue !in 10..120 ||
            heightValue == null || heightValue !in 80..230 || invalidGoal
        ) return
        save(
            UserProfileDraft(
                name.trim(),
                if (male) Sex.Male else Sex.Female,
                ageValue,
                heightValue,
                goalValue
            ), register
        )
    }
    Column(Modifier.screenRoot().imePadding().padding(horizontal = 16.dp)) {
        ScreenTitle(if (member == null) t.editNewTitle else t.editTitle, if (busy) null else back)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            ProfileField(
                name,
                { name = it },
                t.editName,
                error = t.editErrorNameRequired.takeIf { attempted && name.isBlank() })
            Column {
                Text(t.editSex, style = MaterialTheme.typography.bodyMedium)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(t.editMale, t.editFemale).forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = male == (i == 0), onClick = { male = i == 0 },
                            shape = SegmentedButtonDefaults.itemShape(i, 2)
                        ) { Text(label) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ProfileField(
                    age,
                    { age = it },
                    t.editAge,
                    Modifier.weight(1f),
                    t.editYears,
                    KeyboardType.Number,
                    t.editErrorAgeRange.takeIf { attempted && (ageValue == null || ageValue !in 10..120) })
                ProfileField(
                    height,
                    { height = it },
                    t.editHeightShort,
                    Modifier.weight(1f),
                    "cm",
                    KeyboardType.Number,
                    t.editErrorHeightRange.takeIf { attempted && (heightValue == null || heightValue !in 80..230) })
            }
            ProfileField(
                goal, { goal = it }, t.editGoalShort, unit = "kg", type = KeyboardType.Decimal,
                error = t.editErrorGoalFormat.takeIf { attempted && invalidGoal })
            if (device == null) InfoBanner(t.profileNoDeviceBanner)
            else if (member == null) InfoBanner(t.editSaveHint, icon = Icons.Outlined.Info)
            else if (registered) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                    Text(t.registeredOn(device.name), Modifier.padding(start = 8.dp))
                }
                Text(t.editSyncHint, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (failed) Text(t.saveProblem, color = MaterialTheme.colorScheme.error)
        if (member != null && device != null) TextButton(
            { submit(true) },
            Modifier.fillMaxWidth(),
            enabled = !busy
        ) {
            Text(if (registered) t.editSaveReRegister else t.editSaveRegister)
        }
        PrimaryAction(if (member == null) t.editSaveProfile else t.editSaveChange, !busy) {
            submit(
                false
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProfileField(
    value: String, change: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    unit: String? = null, type: KeyboardType = KeyboardType.Text, error: String? = null,
) {
    OutlinedTextField(
        value,
        change,
        modifier.fillMaxWidth(),
        label = { Text(label) },
        suffix = unit?.let { { Text(it) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = type)
    )
}

@Preview
@Composable
private fun EditPreview() {
    KScaleTheme { UserEditForm(previewUsers.first(), previewDevice, false, false, {}) { _, _ -> } }
}
