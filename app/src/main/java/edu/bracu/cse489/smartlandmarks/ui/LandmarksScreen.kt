package edu.bracu.cse489.smartlandmarks.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import edu.bracu.cse489.smartlandmarks.MainViewModel
import edu.bracu.cse489.smartlandmarks.data.LandmarkEntity
import edu.bracu.cse489.smartlandmarks.shared.SmartLandmarksApi

@Composable
fun LandmarksScreen(
    viewModel: MainViewModel,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val landmarks by viewModel.landmarks.collectAsStateWithLifecycle()
    val refreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val working by viewModel.isWorking.collectAsStateWithLifecycle()

    var minScoreText by rememberSaveable { mutableStateOf("") }
    var descending by rememberSaveable { mutableStateOf(true) }
    var pendingVisit by remember { mutableStateOf<LandmarkEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<LandmarkEntity?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.any { it }
        val landmark = pendingVisit
        pendingVisit = null
        if (granted && landmark != null) {
            viewModel.visitLandmark(landmark)
        } else if (!granted) {
            viewModel.showMessage("Location permission is required to visit a landmark")
        }
    }

    val minScore = minScoreText.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
    val visible = remember(landmarks, minScore, descending) {
        landmarks
            .filter { minScore == null || it.score >= minScore }
            .let { list -> if (descending) list.sortedByDescending { it.score } else list.sortedBy { it.score } }
    }

    deleteCandidate?.let { landmark ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete landmark?") },
            text = { Text("${landmark.title} will be soft-deleted on the faculty server.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteCandidate = null
                        viewModel.deleteLandmark(landmark.id)
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = minScoreText,
                onValueChange = { minScoreText = it },
                isError = minScoreText.isNotBlank() && minScore == null,
                label = { Text("Minimum score") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { descending = !descending },
            ) {
                Icon(Icons.Default.Sort, contentDescription = "Toggle score sort order")
            }
            IconButton(
                onClick = { viewModel.refreshLandmarks() },
                enabled = !refreshing,
            ) {
                if (refreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh landmarks")
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "${visible.size} of ${landmarks.size} landmarks • score ${if (descending) "high → low" else "low → high"}",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(10.dp))

        if (landmarks.isEmpty() && refreshing) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (landmarks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No cached landmarks yet. Connect to the internet and tap Refresh.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(visible, key = { it.id }) { landmark ->
                    LandmarkCard(
                        landmark = landmark,
                        working = working,
                        onVisit = {
                            if (hasLocationPermission(context)) {
                                viewModel.visitLandmark(landmark)
                            } else {
                                pendingVisit = landmark
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    )
                                )
                            }
                        },
                        onDelete = { deleteCandidate = landmark },
                    )
                }
            }
        }
    }
}

@Composable
private fun LandmarkCard(
    landmark: LandmarkEntity,
    working: Boolean,
    onVisit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            AsyncImage(
                model = SmartLandmarksApi.resolveImageUrl(landmark.image),
                contentDescription = landmark.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        landmark.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "${"%.5f".format(landmark.lat)}, ${"%.5f".format(landmark.lon)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                FilterChip(
                    selected = true,
                    onClick = {},
                    label = { Text("Score ${"%.1f".format(landmark.score)}") },
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                "Visits: ${landmark.visitCount} • Avg distance: ${landmark.avgDistance?.let { "%.1f m".format(it) } ?: "—"}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onVisit,
                    enabled = !working,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Visit")
                }
                OutlinedButton(
                    onClick = onDelete,
                    enabled = !working,
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                    Text(" Delete")
                }
            }
        }
    }
}
