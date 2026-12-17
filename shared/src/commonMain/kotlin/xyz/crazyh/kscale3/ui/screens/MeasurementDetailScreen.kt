package xyz.crazyh.kscale3.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import xyz.crazyh.kscale3.di.AppContainer
import xyz.crazyh.kscale3.domain.Measurement
import xyz.crazyh.kscale3.domain.UserProfile
import xyz.crazyh.kscale3.domain.toEstimates
import xyz.crazyh.kscale3.ui.components.ConfirmDialog
import xyz.crazyh.kscale3.ui.components.KCard
import xyz.crazyh.kscale3.ui.components.screenRoot
import xyz.crazyh.kscale3.ui.i18n.LocalAppLanguage
import xyz.crazyh.kscale3.ui.i18n.LocalStrings
import xyz.crazyh.kscale3.ui.i18n.formatDateLong
import xyz.crazyh.kscale3.ui.i18n.formatTime

/**
 * 单次测量详情（设计稿 02）：整页替换原历史弹窗。
 * 真值 = 体重/体脂/心率；体成分为估算值，统一标注。
 */
@Composable
fun MeasurementDetailScreen(
    container: AppContainer,
    measurementId: Long,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val language = LocalAppLanguage.current
    val scope = rememberCoroutineScope()

    val measurementFlow = remember(measurementId) {
        container.measurementRepository.byId(measurementId)
    }
    val measurementState by measurementFlow.collectAsState(initial = null)
    var deleteConfirm by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var rawExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(measurementFlow) {
        if (measurementFlow.first() == null) onBack()
    }

    val measurement = measurementState ?: run {
        Box(Modifier.screenRoot())
        return
    }

    val user by produceState<UserProfile?>(initialValue = null, key1 = measurement.userId) {
        value = container.userRepository.byId(measurement.userId).first()
    }
    val history by produceState<List<Measurement>>(
        initialValue = emptyList(),
        key1 = measurement.userId,
    ) {
        value = container.measurementRepository.forUser(measurement.userId)
            .first()
            .sortedByDescending { it.measuredAt }
    }
    val previous = history.firstOrNull { it.measuredAt < measurement.measuredAt }
    Column(Modifier.screenRoot()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = strings.commonBack,
                )
            }
            Text(
                strings.detailTitle,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = strings.detailMore)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                strings.detailDelete,
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            deleteConfirm = true
                        },
                    )
                }
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
                Text(
                    formatDateLong(measurement.measuredAt, language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    formatTime(measurement.measuredAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            MeasurementSummary(
                measurement.weightKg, measurement.fatPct, measurement.heartRate,
                measurement.toEstimates(), user, previous,
            )

            // 原始数据
            KCard(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                onClick = { rawExpanded = !rawExpanded },
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.BugReport,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                strings.detailRawData,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                strings.detailRawDataHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            if (rawExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (rawExpanded) {
                        Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            RawRow(strings.detailDeviceTime, measurement.deviceTs)
                            RawRow(
                                strings.detailFeetImp,
                                measurement.feetImp.joinToString(" · "),
                            )
                            RawRow(
                                strings.detailHandsImp,
                                measurement.handsImp.joinToString(" · ").ifEmpty { "—" },
                            )
                            RawRow(
                                strings.metricHeartRate,
                                if (measurement.heartRate == 0) strings.noReading else "${measurement.heartRate} bpm",
                            )
                        }
                    }
                }
            }

            Text(
                strings.detailFootnote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            )
        }
    }

    if (deleteConfirm) {
        ConfirmDialog(
            title = strings.detailDeleteTitle,
            message = strings.detailDeleteMessage,
            confirmLabel = strings.commonDelete,
            onConfirm = {
                deleteConfirm = false
                scope.launch {
                    container.measurementRepository.delete(measurement.id)
                    onBack()
                }
            },
            onDismiss = { deleteConfirm = false },
        )
    }
}

@Composable
private fun RawRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(84.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
