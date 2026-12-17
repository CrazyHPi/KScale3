package xyz.crazyh.kscale3.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.crazyh.kscale3.domain.BodyCompositionEstimates
import xyz.crazyh.kscale3.ui.i18n.LocalStrings

/** 2 × 3 体成分估算网格（结果页 / 记录详情共用，统一"估算值"语义）。 */
@Composable
fun EstimateGrid(
    estimates: BodyCompositionEstimates,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val tiles = listOf(
        EstimateTileData(
            strings.metricMuscleMass,
            estimates.muscleKg.rounded(2),
            "kg",
            Icons.Outlined.FitnessCenter,
        ),
        EstimateTileData(
            strings.metricBodyWater,
            estimates.tbwKg.rounded(2),
            "kg",
            Icons.Outlined.WaterDrop,
        ),
        EstimateTileData(
            strings.metricFatMass,
            estimates.fatMassKg.rounded(2),
            "kg",
            Icons.Outlined.Opacity,
        ),
        EstimateTileData(
            strings.metricBoneMass,
            estimates.boneKg.rounded(2),
            "kg",
            Icons.Outlined.AccessibilityNew,
        ),
        EstimateTileData(
            strings.metricBmi,
            estimates.bmi.rounded(1),
            "",
            Icons.Outlined.Straighten,
        ),
        EstimateTileData(
            strings.metricBmr,
            estimates.bmr.rounded(0),
            "kcal",
            Icons.Outlined.LocalFireDepartment,
        ),
    )
    KCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            tiles.chunked(2).forEachIndexed { index, row ->
                if (index != 0) HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(
                        alpha = .5f
                    )
                )
                Row(Modifier.height(IntrinsicSize.Min)) {
                    EstimateTile(row.first(), Modifier.weight(1f))
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                    EstimateTile(row.last(), Modifier.weight(1f).padding(start = 16.dp))
                }
            }
        }
    }
}

private data class EstimateTileData(
    val label: String,
    val value: String,
    val unit: String,
    val icon: ImageVector,
)

@Composable
private fun EstimateTile(data: EstimateTileData, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                data.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                data.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
            Text(
                data.value,
                style = MaterialTheme.typography.titleMedium,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (data.unit.isNotEmpty()) {
                Text(
                    data.unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 3.dp, bottom = 1.dp),
                )
            }
        }
    }
}
