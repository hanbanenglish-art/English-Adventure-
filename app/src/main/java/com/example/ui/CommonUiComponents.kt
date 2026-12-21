package com.example.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.englishadventure.domain.model.SkillState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DemoHeaderBanner() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.path_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.demo_pack_banner),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
fun MetricChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StatusBadge(status: String) {
    val label = when (status) {
        "MASTERED" -> stringResource(R.string.state_mastered)
        "MASTERED_PARTIAL" -> stringResource(R.string.status_mastered_partial)
        "NEEDS_REINFORCEMENT" -> stringResource(R.string.state_needs_reinforcement)
        "IN_PROGRESS" -> stringResource(R.string.state_in_progress)
        "REVIEWING" -> stringResource(R.string.status_reviewing)
        else -> stringResource(R.string.status_new)
    }
    val container = when (status) {
        "MASTERED", "MASTERED_PARTIAL" -> MaterialTheme.colorScheme.tertiaryContainer
        "NEEDS_REINFORCEMENT" -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val content = when (status) {
        "MASTERED", "MASTERED_PARTIAL" -> MaterialTheme.colorScheme.onTertiaryContainer
        "NEEDS_REINFORCEMENT" -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        color = container,
        shape = RoundedCornerShape(50.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun localizeSkillState(state: String): String = when (state) {
    SkillState.NOT_AVAILABLE.name -> stringResource(R.string.state_not_available)
    SkillState.NOT_ASSESSED.name -> stringResource(R.string.state_not_assessed)
    SkillState.IN_PROGRESS.name -> stringResource(R.string.state_in_progress)
    SkillState.MASTERED.name -> stringResource(R.string.state_mastered)
    SkillState.NEEDS_REINFORCEMENT.name -> stringResource(R.string.state_needs_reinforcement)
    else -> state
}

fun formatNextDue(epochMs: Long?): String {
    if (epochMs == null) return "—"
    return SimpleDateFormat("MM/dd HH:mm", Locale.US).format(Date(epochMs))
}

@DrawableRes
fun resolveDemoDrawable(resName: String?): Int? = when (resName) {
    "img_demo_bank_finance_1797827356374" -> R.drawable.img_demo_bank_finance_1797827356374
    "img_demo_bank_river_1797827356872" -> R.drawable.img_demo_bank_river_1797827356872
    "img_demo_water_glass_1797827358396" -> R.drawable.img_demo_water_glass_1797827358396
    else -> null
}
