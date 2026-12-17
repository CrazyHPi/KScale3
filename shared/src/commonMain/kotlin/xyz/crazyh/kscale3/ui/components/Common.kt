package xyz.crazyh.kscale3.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import xyz.crazyh.kscale3.domain.UserProfile
import xyz.crazyh.kscale3.session.SessionState
import xyz.crazyh.kscale3.ui.i18n.LocalStrings
import xyz.crazyh.kscale3.ui.i18n.errorText
import xyz.crazyh.kscale3.ui.i18n.sessionGuide
import xyz.crazyh.kscale3.ui.vm.SessionViewModel
import kotlin.math.pow
import kotlin.math.roundToInt

/** 数值格式化（KMP 无 String.format）：四舍五入到 [decimals] 位。 */
fun Double.rounded(decimals: Int): String {
    val factor = 10.0.pow(decimals)
    val v = (this * factor).roundToInt() / factor
    return if (decimals <= 0) v.toInt().toString() else v.toString()
}

@Composable
fun RegistrationDialog(vm: SessionViewModel, user: UserProfile) {
    val t = LocalStrings.current
    val state by vm.sessionState.collectAsState()
    val busy by vm.busy.collectAsState()
    val confirmed by vm.registrationConfirmed.collectAsState()
    val device by vm.device.collectAsState()
    val failed = state as? SessionState.Failed
    var hidden by remember(state, confirmed) { mutableStateOf(false) }
    if (!busy && failed == null && state !is SessionState.Paired) {
        LaunchedEffect(Unit) { vm.dismissRegistration() }
        return
    }
    if (hidden && busy) return
    fun dismiss() {
        if (busy) vm.cancelSession() else vm.dismissRegistration()
    }
    AlertDialog(
        onDismissRequest = { if (busy) hidden = true else dismiss() },
        title = {
            Text(
                listOfNotNull(user.name, device?.name).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val art = when {
                    failed != null -> ScaleState.Disconnected
                    confirmed -> ScaleState.Saved
                    state == SessionState.AwaitingTare -> ScaleState.Measuring
                    else -> ScaleState.Searching
                }
                ScaleGlyph(Modifier.size(124.dp), state = art)
                Text(
                    when {
                        failed != null -> t.registerFailed
                        confirmed -> t.weighStatePaired
                        state == SessionState.AwaitingTare -> t.weighStateAwaitingTare
                        else -> t.usersRegister
                    }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center
                )
                Text(
                    when {
                        failed != null -> t.errorText(failed.error)
                        confirmed && busy -> t.registerRemaining
                        confirmed -> t.registeredOn(device?.name.orEmpty())
                        state == SessionState.Idle -> t.sessionConnecting
                        else -> t.sessionGuide(state)
                    }, Modifier.padding(vertical = 10.dp), textAlign = TextAlign.Center
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            if (failed != null && !busy) {
                TextButton({ vm.startRegistration(user) }) { Text(t.weighRecoveryReRegister) }
            } else TextButton(::dismiss) {
                Text(if (!busy) t.commonClose else if (confirmed) t.registerEnd else t.registerCancel)
            }
        },
        dismissButton = {
            if (busy) TextButton({ hidden = true }) { Text(t.commonHide) }
            else if (failed != null) TextButton(::dismiss) { Text(t.commonCancel) }
        },
    )
}
