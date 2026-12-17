package xyz.crazyh.kscale3.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import xyz.crazyh.kscale3.domain.BodyCompositionEstimates
import xyz.crazyh.kscale3.domain.Measurement
import xyz.crazyh.kscale3.domain.Sex
import xyz.crazyh.kscale3.domain.UserProfile
import xyz.crazyh.kscale3.ui.components.EstimateGrid
import xyz.crazyh.kscale3.ui.components.FatHealthBand
import xyz.crazyh.kscale3.ui.components.KCard
import xyz.crazyh.kscale3.ui.components.ScaleGlyph
import xyz.crazyh.kscale3.ui.components.StatusPill
import xyz.crazyh.kscale3.ui.components.rounded
import xyz.crazyh.kscale3.ui.i18n.AppStrings
import xyz.crazyh.kscale3.ui.i18n.LocalStrings
import xyz.crazyh.kscale3.ui.theme.LocalKScaleExtraColors
import kotlin.math.abs

internal enum class ReadingStatus { Low, InRange, High, Missing }

internal fun heartStatus(bpm: Int) = when {
    bpm <= 0 -> ReadingStatus.Missing
    bpm < 60 -> ReadingStatus.Low
    bpm > 100 -> ReadingStatus.High
    else -> ReadingStatus.InRange
}

internal fun fatStatus(pct: Double, sex: Sex): ReadingStatus {
    val (low, high) = healthyFatRange(sex)
    return when {
        !pct.isFinite() || pct <= 0 -> ReadingStatus.Missing
        pct < low -> ReadingStatus.Low
        pct > high -> ReadingStatus.High
        else -> ReadingStatus.InRange
    }
}

internal fun ReadingStatus.label(t: AppStrings) = when (this) {
    ReadingStatus.Low -> t.statusLow
    ReadingStatus.High -> t.statusHigh
    ReadingStatus.InRange, ReadingStatus.Missing -> ""
}

internal fun measurementChange(delta: Double, unit: String = "kg"): String {
    val amount = abs(delta).rounded(1)
    val sign = when {
        amount.toDouble() == 0.0 -> ""
        delta < 0 -> "↓ "
        else -> "↑ "
    }
    return "$sign$amount $unit"
}

@Composable
internal fun MeasurementSummary(
    weight: Double, fat: Double, heart: Int, estimates: BodyCompositionEstimates,
    user: UserProfile?, previous: Measurement?, resultTime: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalKScaleExtraColors.current
    val t = LocalStrings.current
    val goal = user?.goalWeightKg
    val note = resultTime ?: goal?.let {
        val value = "${it.rounded(1)} kg"
        val gap = abs(weight - it)
        if (gap < .05) t.detailGoalReached(value)
        else t.detailGoalLine(value, "${gap.rounded(1)} kg")
    }
    Surface(
        Modifier.fillMaxWidth(),
        color = extra.heroSurface,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Box(Modifier.padding(20.dp)) {
            ScaleGlyph(Modifier.align(Alignment.CenterEnd).size(76.dp).alpha(.14f))
            Column(Modifier.fillMaxWidth()) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        if (resultTime != null) t.resultCompleted else t.detailThisWeight,
                        style = MaterialTheme.typography.titleSmall,
                        color = extra.onHeroSurfaceVariant
                    )
                    if (previous != null) Text(
                        t.detailComparedLast(measurementChange(weight - previous.weightKg)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = extra.onHeroSurfaceVariant
                    )
                }
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
                    Text(
                        weight.rounded(1),
                        style = MaterialTheme.typography.displayLarge,
                        color = extra.onHeroSurface
                    )
                    Text(
                        "kg",
                        Modifier.padding(start = 8.dp, bottom = 7.dp),
                        style = MaterialTheme.typography.titleLarge,
                        color = extra.onHeroSurfaceVariant
                    )
                }
                if (note != null) Text(
                    note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.onHeroSurfaceVariant
                )
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    val sex = user?.sex
    val fatState = sex?.let { fatStatus(fat, it) }
    val heartState = heartStatus(heart)
    val fatCard: @Composable (Modifier) -> Unit = { modifier ->
        ReadingCard(
            modifier, Icons.Filled.WaterDrop, t.metricFatPct,
            if (fatState == ReadingStatus.Missing) t.noReading else "${fat.rounded(1)}%",
            fatState?.label(t).orEmpty(), colors.tertiary
        ) {
            if (sex != null && fatState != ReadingStatus.Missing) {
                val (min, max) = healthyFatRange(sex)
                FatHealthBand(fat, min, max, colors.tertiary, Modifier.padding(vertical = 6.dp))
                Text(t.historyHealthyRange(min, max), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    val heartCard: @Composable (Modifier) -> Unit = { modifier ->
        ReadingCard(
            modifier, Icons.Filled.Favorite, t.currentHeartRate,
            if (heartState == ReadingStatus.Missing) t.noReading else "$heart bpm",
            heartState.label(t), colors.onSurfaceVariant
        ) {
            val hint = when {
                heartState == ReadingStatus.Missing -> t.missingHint
                previous != null && previous.heartRate > 0 -> t.heartDifference(abs(heart - previous.heartRate))
                else -> null
            }
            if (hint != null) Text(
                hint,
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 302.dp || LocalDensity.current.fontScale > 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                fatCard(Modifier.fillMaxWidth())
                heartCard(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                fatCard(Modifier.weight(1f).fillMaxHeight())
                heartCard(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            t.resultBodyComposition,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        StatusPill(t.estimateBadge, colors.tertiary, colors.tertiaryContainer)
        Spacer(Modifier.width(4.dp))
        Text(
            t.resultReferenceOnly,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )
    }
    EstimateGrid(estimates)
}

@Composable
private fun ReadingCard(
    modifier: Modifier, icon: ImageVector, label: String, value: String, status: String,
    color: Color, footer: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    KCard(modifier) {
        Column(Modifier.fillMaxSize().heightIn(min = 138.dp).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(18.dp), tint = color)
                Text(
                    label,
                    Modifier.padding(start = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    value,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (status.isNotEmpty()) Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.tertiary
                )
            }
            Spacer(Modifier.weight(1f))
            CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) { footer() }
        }
    }
}
