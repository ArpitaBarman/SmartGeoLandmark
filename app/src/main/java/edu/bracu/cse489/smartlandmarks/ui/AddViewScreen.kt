package edu.bracu.cse489.smartlandmarks.ui

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AddViewScreen(
    viewModel: MainViewModel,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val working by viewModel.isWorking.collectAsStateWithLifecycle()
    val landmarkCount by viewModel.landmarks.collectAsStateWithLifecycle()

    var title by rememberSaveable { mutableStateOf("") }
    var latText by rememberSaveable { mutableStateOf("") }
    var lonText by rememberSaveable { mutableStateOf("") }
    var selectedImage by remember { mutableStateOf<Uri?>(null) }
    var manageIdText by rememberSaveable { mutableStateOf("") }
    var pendingGpsRequest by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> selectedImage = uri }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.any { it }
        if (granted && pendingGpsRequest) {
            viewModel.getCurrentLocation { point ->
                latText = point.lat.toString()
                lonText = point.lon.toString()
            }
        } else if (!granted) {
            viewModel.showMessage("Location permission is required to auto-fill GPS")
        }
        pendingGpsRequest = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Add landmark",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "The faculty API requires multipart/form-data for image upload (JPEG/PNG/WebP, max 2 MB).",
            style = MaterialTheme.typography.bodySmall,
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = latText,
                onValueChange = { latText = it },
                label = { Text("Latitude") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = lonText,
                onValueChange = { lonText = it },
                label = { Text("Longitude") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        OutlinedButton(
            onClick = {
                if (hasLocationPermission(context)) {
                    viewModel.getCurrentLocation { point ->
                        latText = point.lat.toString()
                        lonText = point.lon.toString()
                    }
                } else {
                    pendingGpsRequest = true
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        )
                    )
                }
            },
            enabled = !working,
            modifier = Modifier.fillMaxWidth(),
        ) {
            androidx.compose.material3.Icon(Icons.Default.LocationSearching, contentDescription = null)
            Text(" Use current GPS")
        }

        OutlinedButton(
            onClick = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            enabled = !working,
            modifier = Modifier.fillMaxWidth(),
        ) {
            androidx.compose.material3.Icon(Icons.Default.PhotoLibrary, contentDescription = null)
            Text(" Choose image")
        }

        selectedImage?.let { uri ->
            AsyncImage(
                model = uri,
                contentDescription = "Selected landmark image",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
            )
        }

        Button(
            onClick = {
                val lat = latText.toDoubleOrNull()
                val lon = lonText.toDoubleOrNull()
                val uri = selectedImage

                when {
                    title.isBlank() -> viewModel.showMessage("Enter a landmark title")
                    lat == null || lat !in -90.0..90.0 -> viewModel.showMessage("Enter a valid latitude (-90 to 90)")
                    lon == null || lon !in -180.0..180.0 -> viewModel.showMessage("Enter a valid longitude (-180 to 180)")
                    uri == null -> viewModel.showMessage("Choose an image")
                    else -> {
                        scope.launch {
                            val upload = runCatching {
                                withContext(Dispatchers.IO) {
                                    readUploadImage(context.contentResolver, uri)
                                }
                            }.getOrElse { error ->
                                viewModel.showMessage(error.message ?: "Could not read selected image")
                                return@launch
                            }

                            viewModel.createLandmark(
                                title = title.trim(),
                                lat = lat,
                                lon = lon,
                                image = upload,
                                onSuccess = {
                                    title = ""
                                    latText = ""
                                    lonText = ""
                                    selectedImage = null
                                },
                            )
                        }
                    }
                }
            },
            enabled = !working,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (working) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(20.dp))
                Text("  Working…")
            } else {
                Text("Create landmark")
            }
        }

        Spacer(Modifier.height(8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
        ) {
            Column(
                Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Delete / restore by ID",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Active cached landmarks: ${landmarkCount.size}. Restore is useful because soft-deleted landmarks no longer appear in get_landmarks.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = manageIdText,
                    onValueChange = { if (it.isEmpty() || it.all(Char::isDigit)) manageIdText = it },
                    label = { Text("Landmark ID") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = {
                            manageIdText.toIntOrNull()?.let(viewModel::deleteLandmark)
                                ?: viewModel.showMessage("Enter a valid landmark ID")
                        },
                        enabled = !working,
                        modifier = Modifier.weight(1f),
                    ) { Text("Soft delete") }
                    Button(
                        onClick = {
                            manageIdText.toIntOrNull()?.let(viewModel::restoreLandmark)
                                ?: viewModel.showMessage("Enter a valid landmark ID")
                        },
                        enabled = !working,
                        modifier = Modifier.weight(1f),
                    ) { Text("Restore") }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}
