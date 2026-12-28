package com.example.phonerepair.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.phonerepair.model.RepairSummary
import com.example.phonerepair.ui.theme.TextSecondary

@Composable
fun RepairSummaryCard(summary: RepairSummary, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = "Сводка", fontWeight = FontWeight.SemiBold)
            Text(
                text = "В работе: ${summary.activeCount}",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Готовы к выдаче: ${summary.readyCount}",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Смета в работе: ${summary.activeEstimateRub} руб.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
