package com.kdstudios.foodscanai

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import java.io.ByteArrayOutputStream
import android.util.Log
import androidx.annotation.OptIn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.kdstudios.foodscanai.network.AiAnalysisHelper
import com.kdstudios.foodscanai.network.FoodAnalysis
import com.kdstudios.foodscanai.network.AlternativeProduct
import com.kdstudios.foodscanai.network.NetworkModule
import com.kdstudios.foodscanai.network.Product
import com.kdstudios.foodscanai.ui.components.AppBackground
import com.kdstudios.foodscanai.ui.theme.AccentGreen
import com.kdstudios.foodscanai.ui.theme.CardBackground
import com.kdstudios.foodscanai.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )
    
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    var scannedProduct by remember { mutableStateOf<Product?>(null) }
    var aiAnalysisResult by remember { mutableStateOf<FoodAnalysis?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var isFlashOn by remember { mutableStateOf(false) }
    
    val api = NetworkModule.openFoodFactsApi

    if (aiAnalysisResult != null) {
        val capturedBase64 = capturedBitmap?.let { 
            val out = ByteArrayOutputStream()
            it.compress(Bitmap.CompressFormat.JPEG, 80, out)
            android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
        }
        AiResultScreen(
            analysis = aiAnalysisResult!!,
            remoteImageUrl = scannedProduct?.image_url,
            capturedImageBase64 = capturedBase64,
            onAlternativeClick = { alt ->
                val altName = alt.name
                aiAnalysisResult = null
                scannedProduct = null
                capturedBitmap = null
                
                AiAnalysisHelper.performAiAnalysis(
                    context = context,
                    scope = scope,
                    textPrompt = "Product: $altName",
                    onLoading = { isLoading = it },
                    onError = { aiError = it },
                    onSuccess = { aiAnalysisResult = it }
                )
            },
            onClose = {
                aiAnalysisResult = null
                scannedProduct = null
            }
        )
        return
    }

    AppBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            if (hasCameraPermission && capturedBitmap == null) {
                CameraPreview(
                    modifier = Modifier.fillMaxSize(),
                    onBarcodeScanned = { barcode, bitmap ->
                        if (!isLoading && scannedProduct == null) {
                            isFlashOn = false // Auto-off flash immediately after capture
                            isLoading = true
                            capturedBitmap = bitmap
                            scope.launch {
                                try {
                                    val response = withContext(Dispatchers.IO) {
                                        api.getProduct(barcode)
                                    }
                                    
                                    // Start AI analysis immediately with both text and image context

                                    if (response.status == 1 && response.product != null) {
                                        scannedProduct = response.product
                                        val product = response.product
                                        
                                        // Capture original image for DB saving
                                        val originalImageBase64 = capturedBitmap?.let { 
                                            val out = ByteArrayOutputStream()
                                            it.compress(Bitmap.CompressFormat.JPEG, 80, out)
                                            android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
                                        }

                                        // Gemini analysis for EVERYTHING (ingredients safety, health impact, etc.)
                                        triggerAiAnalysis(context, scope, product, originalImageBase64,
                                            onLoading = { isLoading = it },
                                            onError = { aiError = it },
                                            onSuccess = { fullResult ->
                                                aiAnalysisResult = fullResult
                                            }
                                        )
                                    } else {
                                        // Product not in OFF, use AI analysis only
                                        Log.d("Scanner", "Product not found in Open Food Facts, using AI analysis.")
                                        val originalImageBase64 = capturedBitmap?.let { 
                                            val out = ByteArrayOutputStream()
                                            it.compress(Bitmap.CompressFormat.JPEG, 80, out)
                                            android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
                                        }

                                        triggerAiAnalysis(context, scope, null, originalImageBase64,
                                            onLoading = { isLoading = it },
                                            onError = { aiError = it },
                                            onSuccess = { aiAnalysisResult = it }
                                        )
                                    }

                                    // Show Ad in parallel/after trigger
                                    if (activity != null) {
                                        AdManager.showInterstitialAd(activity) {
                                            // Ad dismissed
                                        }
                                    }
                                } catch (e: Exception) {
                                    Log.e("Scanner", "Error fetching product", e)
                                    
                                    // Even on network error with OFF, try AI as long as we have the image
                                    val imageBase64 = capturedBitmap?.let { 
                                        val out = ByteArrayOutputStream()
                                        it.compress(Bitmap.CompressFormat.JPEG, 60, out)
                                        android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
                                    }
                                    
                                    if (imageBase64 != null) {
                                        triggerAiAnalysis(context, scope, null, imageBase64,
                                            onLoading = { isLoading = it },
                                            onError = { aiError = it },
                                            onSuccess = { aiAnalysisResult = it }
                                        )
                                    } else {
                                        isLoading = false
                                        aiError = "Network error. Please try again."
                                    }
                                }
                            }
                        }
                    },
                    isFlashOn = isFlashOn
                )
            }

            if (capturedBitmap != null) {
                Image(
                    bitmap = capturedBitmap!!.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                
                if (isLoading) {
                    LaserScanOverlay()
                }
            }

            // Overlay Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .statusBarsPadding(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(Icons.Default.Close, null, tint = Color.White)
                }
                
                IconButton(
                    onClick = { isFlashOn = !isFlashOn },
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        if (isFlashOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        null,
                        tint = if (isFlashOn) AccentGreen else Color.White
                    )
                }
            }

            // Scanner Frame
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .align(Alignment.Center)
                    .border(2.dp, AccentGreen.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
            )

            // Loading Indicator
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = AccentGreen)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (scannedProduct != null) "AI Analyzing Product..." else "Searching Product...",
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 32.dp)
                        )
                    }
                }
            }

            // Error Overlay
            if (aiError != null) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.padding(32.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                    ) {
                        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.ErrorOutline, null, tint = Color.Red, modifier = Modifier.size(56.dp))
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Oops! Something went sideways.",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = aiError!!, 
                                color = Color.White.copy(alpha = 0.7f), 
                                textAlign = TextAlign.Center,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = { 
                                    aiError = null
                                    capturedBitmap = null // FREE THE CAMERA for another shot
                                    isLoading = false
                                }, 
                                colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Let's try again! 🚀", fontWeight = FontWeight.Bold, color = Color.Black)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun triggerAiAnalysis(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    product: Product?,
    imageBase64: String? = null,
    onLoading: (Boolean) -> Unit,
    onError: (String) -> Unit,
    onSuccess: (FoodAnalysis) -> Unit
) {
    val contextPrompt = buildString {
        product?.product_name?.let { if (it.isNotBlank()) append("Product: $it, ") }
        product?.brands?.let { if (it.isNotBlank()) append("Brand: $it, ") }
        product?._id?.let { if (it.isNotBlank()) append("Barcode: $it, ") }
        product?.nutriscore_grade?.let { if (it.isNotBlank()) append("Nutri-Score: $it, ") }
        product?.nova_group?.let { append("NOVA Group: $it, ") }
        product?.ingredients_text?.let { if (it.isNotBlank()) append("Ingredients: $it") }
    }

    AiAnalysisHelper.performAiAnalysis(
        context = context,
        scope = scope,
        imagebase64 = imageBase64,
        textPrompt = contextPrompt,
        manualRemoteImageUrl = product?.image_url,
        onLoading = onLoading,
        onError = onError,
        onSuccess = onSuccess
    )
}

@Composable
fun LaserScanOverlay() {
    val infiniteTransition = rememberInfiniteTransition(label = "laser")
    val yOffset by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "yOffset"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Darken overlay
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
        
        // Laser Line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.005f)
                .align(Alignment.TopCenter)
                .offset(y = (yOffset * 1000).dp) // Simplified for visual effect
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            AccentGreen,
                            Color.Transparent
                        )
                    )
                )
                .border(1.dp, AccentGreen.copy(alpha = 0.5f))
        )
        
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(color = AccentGreen, strokeWidth = 4.dp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Analyzing Scanned Product...",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun CameraPreview(
    modifier: Modifier,
    onBarcodeScanned: (String, Bitmap?) -> Unit,
    isFlashOn: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val cameraExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }
    
    var camera: Camera? by remember { mutableStateOf(null) }

    LaunchedEffect(isFlashOn) {
        camera?.cameraControl?.enableTorch(isFlashOn)
    }

    // Cleanup: Ensure torch is off when preview is disposed
    DisposableEffect(camera) {
        onDispose {
            camera?.cameraControl?.enableTorch(false)
        }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val executor = ContextCompat.getMainExecutor(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                val scanner = BarcodeScanning.getClient(
                    BarcodeScannerOptions.Builder()
                        .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
                        .build()
                )

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(cameraExecutor) { imageProxy ->
                            processImageProxy(scanner, imageProxy, onBarcodeScanned)
                        }
                    }

                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                try {
                    cameraProvider.unbindAll()
                    camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageAnalysis
                    )
                } catch (e: Exception) {
                    Log.e("Camera", "Use case binding failed", e)
                }
            }, executor)
            previewView
        },
        modifier = modifier
    )
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun processImageProxy(
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    imageProxy: ImageProxy,
    onBarcodeScanned: (String, Bitmap?) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage != null) {
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                for (barcode in barcodes) {
                    barcode.rawValue?.let { 
                        val bitmap = imageProxyToBitmap(imageProxy)
                        val rotatedBitmap = rotateBitmap(bitmap, imageProxy.imageInfo.rotationDegrees)
                        onBarcodeScanned(it, rotatedBitmap) 
                    }
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    } else {
        imageProxy.close()
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap {
    if (image.format == ImageFormat.JPEG) {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.rewind()
        buffer.get(bytes)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    val yBuffer = image.planes[0].buffer
    val uBuffer = image.planes[1].buffer
    val vBuffer = image.planes[2].buffer

    val ySize = yBuffer.remaining()
    val uSize = uBuffer.remaining()
    val vSize = vBuffer.remaining()

    val nv21 = ByteArray(ySize + uSize + vSize)

    yBuffer.get(nv21, 0, ySize)
    vBuffer.get(nv21, ySize, vSize)
    uBuffer.get(nv21, ySize + vSize, uSize)

    val yuvImage = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
    val out = ByteArrayOutputStream()
    yuvImage.compressToJpeg(Rect(0, 0, yuvImage.width, yuvImage.height), 70, out)
    val imageBytes = out.toByteArray()
    return BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
}

private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
    val matrix = Matrix()
    matrix.postRotate(degrees.toFloat())
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

@Composable
fun ProductResultSheet(product: Product, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f))
            .clickable { onDismiss() }
    ) {
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = CardBackground)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = product.image_url,
                        contentDescription = null,
                        modifier = Modifier
                            .size(100.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.DarkGray)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            product.product_name ?: "Unknown Product",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            product.brands ?: "Unknown Brand",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AccentGreen
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = Color.Gray)
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Text("Nutritional Info (per 100g)", color = TextSecondary, style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                
                NutrientRow("Energy", "${product.nutriments?.energy_100g ?: 0.0} kcal")
                NutrientRow("Proteins", "${product.nutriments?.proteins_100g ?: 0.0} g")
                NutrientRow("Fats", "${product.nutriments?.fat_100g ?: 0.0} g")
                NutrientRow("Sugar", "${product.nutriments?.sugar_100g ?: 0.0} g")
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("OK, Scanned!")
                }
            }
        }
    }
}

@Composable
fun NutrientRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextSecondary)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold)
    }
}
