package com.gabagool.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gabagool.app.R
import com.gabagool.app.data.db.FoodItemEntity
import com.gabagool.app.domain.MathExpressionParser
import com.gabagool.app.ui.BarcodeUiState
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun BarcodeScannerDialog(
    state: BarcodeUiState,
    onLookupBarcode: (String) -> Unit,
    onSaveAndLog: (FoodItemEntity, Double) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    var manualBarcode by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = {
            onReset()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.scanner_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = {
                        onReset()
                        onDismiss()
                    }) {
                        Text(stringResource(R.string.action_close))
                    }
                }

                when (state) {
                    BarcodeUiState.Idle -> {
                        Text(
                            text = stringResource(R.string.scanner_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (hasCameraPermission) {
                            CameraBarcodePreview(
                                onBarcodeDetected = { code -> onLookupBarcode(code) }
                            )
                        } else {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(stringResource(R.string.scanner_camera_permission))
                                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                                        Text(stringResource(R.string.scanner_grant_permission))
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualBarcode,
                                onValueChange = { manualBarcode = it },
                                label = { Text(stringResource(R.string.scanner_manual_ean)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onLookupBarcode(manualBarcode) },
                                enabled = manualBarcode.trim().length >= 6
                            ) {
                                Text(stringResource(R.string.scanner_lookup))
                            }
                        }
                    }

                    is BarcodeUiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text("Looking up ${state.barcode}…")
                            }
                        }
                    }

                    is BarcodeUiState.Found -> {
                        ScannedFoodReviewForm(
                            initialFood = state.food,
                            badgeText = if (state.fromLocalDb) "Local DB Match" else "Found via Open Food Facts",
                            onSaveAndLog = onSaveAndLog,
                            onScanAgain = onReset
                        )
                    }

                    is BarcodeUiState.NotFound -> {
                        Text(
                            text = "Barcode ${state.barcode} wasn't found in local DB or Open Food Facts. Add it once and it will be cached locally:",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        ScannedFoodReviewForm(
                            initialFood = FoodItemEntity(
                                nameEn = "",
                                barcode = state.barcode,
                                kcalPer100g = 0.0,
                                proteinPer100g = 0.0,
                                carbsPer100g = 0.0,
                                fatPer100g = 0.0,
                                fiberPer100g = 0.0,
                                source = "USER"
                            ),
                            badgeText = "New Local Barcode Item",
                            onSaveAndLog = onSaveAndLog,
                            onScanAgain = onReset
                        )
                    }

                    is BarcodeUiState.Error -> {
                        Text(
                            text = "Lookup failed (${state.message}). You can still add barcode ${state.barcode} locally:",
                            color = MaterialTheme.colorScheme.error
                        )
                        ScannedFoodReviewForm(
                            initialFood = FoodItemEntity(
                                nameEn = "",
                                barcode = state.barcode,
                                kcalPer100g = 0.0,
                                proteinPer100g = 0.0,
                                carbsPer100g = 0.0,
                                fatPer100g = 0.0,
                                fiberPer100g = 0.0,
                                source = "USER"
                            ),
                            badgeText = "Offline Local Entry",
                            onSaveAndLog = onSaveAndLog,
                            onScanAgain = onReset
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannedFoodReviewForm(
    initialFood: FoodItemEntity,
    badgeText: String,
    onSaveAndLog: (FoodItemEntity, Double) -> Unit,
    onScanAgain: () -> Unit
) {
    var name by remember(initialFood) { mutableStateOf(initialFood.nameEn) }
    var brand by remember(initialFood) { mutableStateOf(initialFood.brand.orEmpty()) }
    var aliases by remember(initialFood) { mutableStateOf(initialFood.aliasesCsv) }
    var kcal by remember(initialFood) { mutableStateOf(initialFood.kcalPer100g.toString()) }
    var protein by remember(initialFood) { mutableStateOf(initialFood.proteinPer100g.toString()) }
    var carbs by remember(initialFood) { mutableStateOf(initialFood.carbsPer100g.toString()) }
    var fat by remember(initialFood) { mutableStateOf(initialFood.fatPer100g.toString()) }
    var fiber by remember(initialFood) { mutableStateOf(initialFood.fiberPer100g.toString()) }
    var gramsToLog by remember(initialFood) {
        mutableStateOf((initialFood.defaultPortionGrams ?: 100.0).toInt().toString())
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = badgeText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.food_name_en)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = brand,
                onValueChange = { brand = it },
                label = { Text(stringResource(R.string.food_brand)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = aliases,
                onValueChange = { aliases = it },
                label = { Text("Alias") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Text(stringResource(R.string.food_per_100g), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = kcal,
                onValueChange = { kcal = it },
                label = { Text("kcal") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = protein,
                onValueChange = { protein = it },
                label = { Text("Prot") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = fiber,
                onValueChange = { fiber = it },
                label = { Text("Fiber") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = carbs,
                onValueChange = { carbs = it },
                label = { Text("Carbs") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = fat,
                onValueChange = { fat = it },
                label = { Text("Fat") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = gramsToLog,
                onValueChange = { gramsToLog = it },
                label = { Text("Log (g)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onScanAgain,
                modifier = Modifier.weight(1f)
            ) {
                Text("Scan Again")
            }
            Button(
                onClick = {
                    val updated = initialFood.copy(
                        nameEn = name.trim().ifBlank { "Product ${initialFood.barcode.orEmpty()}" },
                        brand = brand.trim().takeIf { it.isNotBlank() },
                        aliasesCsv = aliases.trim(),
                        kcalPer100g = MathExpressionParser.evaluate(kcal) ?: 0.0,
                        proteinPer100g = MathExpressionParser.evaluate(protein) ?: 0.0,
                        carbsPer100g = MathExpressionParser.evaluate(carbs) ?: 0.0,
                        fatPer100g = MathExpressionParser.evaluate(fat) ?: 0.0,
                        fiberPer100g = MathExpressionParser.evaluate(fiber) ?: 0.0
                    )
                    val g = MathExpressionParser.evaluate(gramsToLog) ?: 100.0
                    onSaveAndLog(updated, g)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Save & Log")
            }
        }
    }
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraBarcodePreview(
    onBarcodeDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val detectedOnce = remember { AtomicBoolean(false) }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
            .clip(RoundedCornerShape(14.dp))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val scanner = BarcodeScanning.getClient()
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    analysis.setAnalyzer(executor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage != null && !detectedOnce.get()) {
                            val input = InputImage.fromMediaImage(
                                mediaImage,
                                imageProxy.imageInfo.rotationDegrees
                            )
                            scanner.process(input)
                                .addOnSuccessListener { barcodes ->
                                    val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                    if (raw != null && detectedOnce.compareAndSet(false, true)) {
                                        ContextCompat.getMainExecutor(ctx).execute {
                                            onBarcodeDetected(raw)
                                        }
                                    }
                                }
                                .addOnCompleteListener { imageProxy.close() }
                        } else {
                            imageProxy.close()
                        }
                    }

                    runCatching {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )
                    }
                }, ContextCompat.getMainExecutor(context))
                previewView
            }
        )
    }
}
