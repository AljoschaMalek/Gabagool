package com.gabagool.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gabagool.app.R
import com.gabagool.app.data.db.FoodItemEntity
import com.gabagool.app.domain.EnergyUnit
import com.gabagool.app.domain.MathExpressionParser
import com.gabagool.app.domain.NutritionCalculator
import com.gabagool.app.domain.UnitConverter
import com.gabagool.app.ui.BarcodeUiState
import com.gabagool.app.ui.components.FactRow
import com.gabagool.app.ui.components.InkButton
import com.gabagool.app.ui.components.InkOutlineButton
import com.gabagool.app.ui.components.OutlineWidth
import com.gabagool.app.ui.components.Rule
import com.gabagool.app.ui.theme.Ink
import com.gabagool.app.ui.theme.LabelPaper
import com.gabagool.app.ui.theme.Paper
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

@Composable
fun BarcodeScannerDialog(
    state: BarcodeUiState,
    energyUnit: EnergyUnit,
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
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
            @Suppress("DEPRECATION")
            dialogWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    onReset()
                    onDismiss()
                }
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RectangleShape,
                border = BorderStroke(OutlineWidth, Ink),
                color = LabelPaper
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onReset()
                            onDismiss()
                        }) {
                            Text(stringResource(R.string.action_close))
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (state) {
                            BarcodeUiState.Idle -> {
                                if (hasCameraPermission) {
                                    CameraBarcodePreview(
                                        onBarcodeDetected = { code -> onLookupBarcode(code) }
                                    )
                                } else {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = Paper),
                                        border = BorderStroke(1.dp, Ink)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(stringResource(R.string.scanner_camera_permission))
                                            InkButton(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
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
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = ImeAction.Search
                                        ),
                                        keyboardActions = KeyboardActions(onSearch = {
                                            if (manualBarcode.trim().length >= 6) {
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                                onLookupBarcode(manualBarcode)
                                            }
                                        }),
                                        modifier = Modifier.weight(1f)
                                    )
                                    InkButton(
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
                                    energyUnit = energyUnit,
                                    badgeText = if (state.fromLocalDb) "Already in your foods" else "From Open Food Facts",
                                    onSaveAndLog = onSaveAndLog,
                                    onScanAgain = onReset
                                )
                            }

                            is BarcodeUiState.NotFound -> {
                                Text(
                                    text = "${state.barcode} not found. Add manually:",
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
                                    energyUnit = energyUnit,
                                    badgeText = "New food",
                                    onSaveAndLog = onSaveAndLog,
                                    onScanAgain = onReset
                                )
                            }

                            is BarcodeUiState.Error -> {
                                Text(
                                    text = "Lookup failed (${state.message}). Add manually:",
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
                                    energyUnit = energyUnit,
                                    badgeText = "New food",
                                    onSaveAndLog = onSaveAndLog,
                                    onScanAgain = onReset
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannedFoodReviewForm(
    initialFood: FoodItemEntity,
    energyUnit: EnergyUnit,
    badgeText: String,
    onSaveAndLog: (FoodItemEntity, Double) -> Unit,
    onScanAgain: () -> Unit
) {
    var name by remember(initialFood) { mutableStateOf(initialFood.nameEn) }
    var brand by remember(initialFood) { mutableStateOf(initialFood.brand.orEmpty()) }
    var aliases by remember(initialFood) { mutableStateOf(initialFood.aliasesCsv) }
    var kcal by remember(initialFood) { mutableStateOf(formatNutrient(initialFood.kcalPer100g)) }
    var protein by remember(initialFood) { mutableStateOf(formatNutrient(initialFood.proteinPer100g)) }
    var carbs by remember(initialFood) { mutableStateOf(formatNutrient(initialFood.carbsPer100g)) }
    var fat by remember(initialFood) { mutableStateOf(formatNutrient(initialFood.fatPer100g)) }
    var fiber by remember(initialFood) { mutableStateOf(formatNutrient(initialFood.fiberPer100g)) }
    var gramsToLog by remember(initialFood) {
        mutableStateOf(formatNutrient(initialFood.defaultPortionGrams ?: 100.0))
    }

    val kcal100 = parseNutrient(kcal)
    val prot100 = parseNutrient(protein)
    val carbs100 = parseNutrient(carbs)
    val fat100 = parseNutrient(fat)
    val fiber100 = parseNutrient(fiber)
    val logGrams = parseNutrient(gramsToLog)
    val logMacros = NutritionCalculator.macrosForGrams(
        grams = (logGrams ?: 0.0).coerceAtLeast(0.0),
        kcalPer100g = kcal100 ?: 0.0,
        proteinPer100g = prot100 ?: 0.0,
        carbsPer100g = carbs100 ?: 0.0,
        fatPer100g = fat100 ?: 0.0,
        fiberPer100g = fiber100 ?: 0.0
    )

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = badgeText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        if (initialFood.source == "OPEN_FOOD_FACTS" && initialFood.kcalPer100g <= 0.0) {
            Text(
                text = "Missing calories — check pack.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.food_name_en)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = brand,
                onValueChange = { brand = it },
                label = { Text(stringResource(R.string.food_brand)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = aliases,
                onValueChange = { aliases = it },
                label = { Text("Alias") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Text(stringResource(R.string.food_per_100g), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = kcal,
                onValueChange = { kcal = it },
                isError = kcal100 == null,
                label = { Text("kcal") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = protein,
                onValueChange = { protein = it },
                isError = prot100 == null,
                label = { Text("Prot") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = fiber,
                onValueChange = { fiber = it },
                isError = fiber100 == null,
                label = { Text("Fiber") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = carbs,
                onValueChange = { carbs = it },
                isError = carbs100 == null,
                label = { Text("Carbs") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = fat,
                onValueChange = { fat = it },
                isError = fat100 == null,
                label = { Text("Fat") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = gramsToLog,
            onValueChange = { gramsToLog = it },
            isError = logGrams == null,
            label = { Text("Log amount (g)") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
                keyboardController?.hide()
            }),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (logGrams != null && logGrams > 0.0) {
            Column {
                Rule(5.dp)
                FactRow(
                    name = "Log (${formatNutrient(logGrams)} g)",
                    amount = UnitConverter.formatEnergy(logMacros.kcal, energyUnit),
                    strong = true
                )
                FactRow("Protein", "${logMacros.proteinG.roundToInt()}g")
                FactRow("Carbs", "${logMacros.carbsG.roundToInt()}g")
                FactRow("Fat", "${logMacros.fatG.roundToInt()}g")
                FactRow("Fiber", "${logMacros.fiberG.roundToInt()}g", rule = false)
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InkOutlineButton(
                onClick = onScanAgain,
                modifier = Modifier.weight(1f)
            ) {
                Text("Scan Again")
            }
            InkButton(
                onClick = {
                    val updated = initialFood.copy(
                        nameEn = name.trim().ifBlank { "Product ${initialFood.barcode.orEmpty()}" },
                        brand = brand.trim().takeIf { it.isNotBlank() },
                        aliasesCsv = aliases.trim(),
                        kcalPer100g = kcal100 ?: 0.0,
                        proteinPer100g = prot100 ?: 0.0,
                        carbsPer100g = carbs100 ?: 0.0,
                        fatPer100g = fat100 ?: 0.0,
                        fiberPer100g = fiber100 ?: 0.0
                    )
                    onSaveAndLog(updated, logGrams ?: return@InkButton)
                },
                enabled = name.isNotBlank() &&
                    listOf(kcal100, prot100, carbs100, fat100, fiber100, logGrams).none { it == null },
                modifier = Modifier.weight(1f)
            ) {
                Text(if ((logGrams ?: 0.0) > 0.0) "Save & Log" else "Save")
            }
        }
    }
}

/** Holds what has to be released when the preview goes away. The camera is bound to the activity, not to the dialog. */
private class CameraSession {
    val executor: ExecutorService = Executors.newSingleThreadExecutor()
    val scanner: BarcodeScanner = BarcodeScanning.getClient(
        // Product codes only: a QR code on the pack is never the barcode we want.
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E
            )
            .build()
    )
    val detectedOnce = AtomicBoolean(false)
    var provider: ProcessCameraProvider? = null
    var analysis: ImageAnalysis? = null
    var closed = false

    fun close() {
        closed = true
        analysis?.clearAnalyzer()
        provider?.unbindAll()
        scanner.close()
        executor.shutdown()
    }
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraBarcodePreview(
    onBarcodeDetected: (String) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val session = remember { CameraSession() }
    val currentOnDetected by rememberUpdatedState(onBarcodeDetected)

    DisposableEffect(Unit) {
        onDispose { session.close() }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
            .border(OutlineWidth, Ink)
            .padding(OutlineWidth)
            .clipToBounds()
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    // The dialog may already be gone by the time the camera is ready.
                    if (session.closed) return@addListener
                    val cameraProvider = cameraProviderFuture.get()
                    session.provider = cameraProvider
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    session.analysis = analysis

                    analysis.setAnalyzer(session.executor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage != null && !session.detectedOnce.get()) {
                            val input = InputImage.fromMediaImage(
                                mediaImage,
                                imageProxy.imageInfo.rotationDegrees
                            )
                            session.scanner.process(input)
                                .addOnSuccessListener { barcodes ->
                                    val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                    if (raw != null && session.detectedOnce.compareAndSet(false, true)) {
                                        ContextCompat.getMainExecutor(ctx).execute {
                                            if (!session.closed) currentOnDetected(raw)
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
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )
    }
}

private fun formatNutrient(value: Double): String =
    BigDecimal(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

/** Empty means zero. Null means the text isn't a usable number. */
private fun parseNutrient(text: String): Double? =
    if (text.isBlank()) 0.0 else MathExpressionParser.evaluate(text)?.takeIf { it >= 0.0 }
