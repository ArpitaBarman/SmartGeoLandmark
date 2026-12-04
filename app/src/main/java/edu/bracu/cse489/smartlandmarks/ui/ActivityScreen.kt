package edu.bracu.cse489.smartlandmarks.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.bracu.cse489.smartlandmarks.MainViewModel
import edu.bracu.cse489.smartlandmarks.data.VisitEntity
import edu.bracu.cse489.smartlandmarks.data.VisitStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ActivityScreen(
    viewModel: MainViewModel,
    contentPadding: PaddingValues,
) {
    val visits by viewModel.visits.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            "Visit history",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Queued and pending visits are persisted locally and synced by WorkManager.",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(12.dp))

        if (visits.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No visits yet")
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(visits, key = { it.localId }) { visit ->
                    VisitCard(visit)
                }
            }
        }
    }
}

@Composable
private fun VisitCard(visit: VisitEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    visit.landmarkTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    visit.status,
                    color = when (visit.status) {
                        VisitStatus.DONE -> MaterialTheme.colorScheme.secondary
                        VisitStatus.FAILED -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.primary
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(formatTime(visit.createdAt), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(5.dp))
            val distance = when (visit.status) {
                VisitStatus.DONE -> visit.distanceMeters?.let { "%.2f m".format(it) } ?: "Unavailable"
                VisitStatus.FAILED -> "Unavailable"
                else -> "Waiting for server"
            }
            Text("Distance: $distance")
            Text(
                "GPS: ${"%.5f".format(visit.userLat)}, ${"%.5f".format(visit.userLon)}",
                style = MaterialTheme.typography.bodySmall,
            )
            visit.error?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(5.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun formatTime(epochMillis: Long): String =
    DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm:ss a")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(epochMillis))
