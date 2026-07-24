package com.kdstudios.foodscanai

import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kdstudios.foodscanai.database.FoodScanDatabase
import com.kdstudios.foodscanai.network.*
import com.kdstudios.foodscanai.ui.components.AppBackground
import com.kdstudios.foodscanai.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiResultScreen(
    analysis: FoodAnalysis,
    capturedImageBase64: String? = null,
    remoteImageUrl: String? = null,
    onAlternativeClick: (AlternativeProduct) -> Unit = {},
    onClose: () -> Unit
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    var isFavorite by remember { mutableStateOf(false) }

    AppBackground {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Scan Result", fontWeight = FontWeight.Bold, color = Color.White) },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                        }
                    },
                    actions = {
                        IconButton(onClick = { 
                            val newStatus = !isFavorite
                            isFavorite = newStatus
                            analysis.dbId?.let { id ->
                                scope.launch {
                                    FoodScanDatabase.getDatabase(context).foodScanDao().updateFavoriteStatus(id, newStatus)
                                }
                            }
                        }) {
                            Icon(
                                if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, 
                                "Favorite", 
                                tint = if (isFavorite) Color.Red else Color.White
                            )
                        }
                        IconButton(onClick = { 
                            val shareIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                type = "text/plain"
                                val shareText = "Food Analysis: ${analysis.productName} by Food Scan AI\n" +
                                        "Health Score: ${analysis.healthScore}/100 - ${analysis.healthStatus}\n" +
                                        analysis.healthSummary
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Analysis"))
                        }) {
                            Icon(Icons.Outlined.Share, "Share", tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            containerColor = Color.Transparent,
            bottomBar = {
                ResultBottomBar(
                    scannedDate = analysis.scannedDate ?: "Just now",
                    isFavorite = isFavorite,
                    onScanAgain = onClose,
                    onAddToFavorites = { 
                        val newStatus = !isFavorite
                        isFavorite = newStatus
                        analysis.dbId?.let { id ->
                            scope.launch {
                                FoodScanDatabase.getDatabase(context).foodScanDao().updateFavoriteStatus(id, newStatus)
                            }
                        }
                    }
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp)
            ) {
                // 1. Product Header
                ProductHeaderSection(analysis, remoteImageUrl ?: analysis.mainImageUrl, capturedImageBase64)
                
                Spacer(modifier = Modifier.height(20.dp))

                // 2. Health Score
                HealthScoreCard(analysis)

                Spacer(modifier = Modifier.height(16.dp))

                // NEW: Summary Badges (Nutri-Score & NOVA)
                SummaryBadgesRow(analysis)

                Spacer(modifier = Modifier.height(24.dp))
                
                // NEW: Allergens Section
                analysis.allergens?.takeIf { it.isNotEmpty() }?.let {
                    AllergensSection(it)
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Health Impact (Collapsible)
                analysis.healthImpact?.let {
                    HealthImpactCard(it, analysis.healthScore)
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // 3. Nutrition Summary (Collapsible)
                NutritionSummaryCard(analysis.nutrition)

                Spacer(modifier = Modifier.height(24.dp))

                // 4. AI Analysis & Ingredients (Collapsible)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AiAnalysisSection(
                        details = analysis.aiAnalysis, 
                        modifier = Modifier.weight(1.1f),
                        pros = analysis.pros,
                        cons = analysis.cons
                    )
                    Column(Modifier.weight(1f)) {
                        IngredientsSection(analysis.ingredients)
                        Spacer(modifier = Modifier.height(12.dp))
                        analysis.additives?.let { AdditivesCard(it) }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // NEW: Information Source
                analysis.source?.let {
                    SourceSection(it)
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // 5. Diet Compatibility
                Text("Diet Compatibility", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(analysis.dietCompatibility) { badge ->
                        DietBadge(badge)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 6. Alternatives
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Better Alternatives", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
                }
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(analysis.alternatives) { alt ->
                        AlternativeCardSmall(alt, onClick = { onAlternativeClick(alt) })
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
fun ProductHeaderSection(analysis: FoodAnalysis, imageUrl: String?, capturedImageBase64: String? = null) {
    val capturedBitmap = remember(capturedImageBase64) {
        capturedImageBase64?.let {
            try {
                val decodedString = android.util.Base64.decode(it, android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
            } catch (e: Exception) {
                null
            }
        }
    }

    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(130.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.05f))
        ) {
            when {
                capturedBitmap != null -> {
                    androidx.compose.foundation.Image(
                        bitmap = capturedBitmap.asImageBitmap(),
                        contentDescription = "Captured Scan",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                imageUrl != null -> {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = "Product Image",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                else -> {
                    Icon(Icons.Default.Fastfood, null, modifier = Modifier.align(Alignment.Center).size(48.dp), tint = Color.Gray)
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column {
            Text(
                text = analysis.productName ?: "Unknown Product",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(text = analysis.brand ?: "Unknown Brand", color = Color.White.copy(alpha = 0.6f))
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = Color(0xFF1E2A32),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        analysis.category ?: "Food",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = Color(0xFF64B5F6),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            analysis.barcode?.let {
                if (it.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Barcode: $it", color = Color.White.copy(alpha = 0.4f), fontSize = 11.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(14.dp), tint = Color.White.copy(alpha = 0.3f))
                    }
                }
            }
        }
    }
}

@Composable
fun HealthImpactCard(impact: String, healthScore: Int) {
    var isExpanded by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize().border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.03f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val scoreColor = when {
                    healthScore >= 80 -> AccentGreen
                    healthScore >= 50 -> Color(0xFFFECB02)
                    else -> Color.Red
                }
                Icon(Icons.Default.HealthAndSafety, null, tint = scoreColor, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Health Impact", fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                impact,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(
                onClick = { isExpanded = !isExpanded },
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(if (isExpanded) "Show Less" else "View More Details", color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun HealthScoreCard(analysis: FoodAnalysis) {
    val scoreColor = when {
        analysis.healthScore >= 80 -> AccentGreen
        analysis.healthScore >= 50 -> Color(0xFFFECB02) // Yellow/Intermediate
        else -> Color.Red
    }

    Card(
        modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.03f))
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .border(4.dp, scoreColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(analysis.healthScore.toString(), fontSize = 32.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Text("/100", fontSize = 12.sp, color = Color.White.copy(alpha = 0.5f))
                }
            }

            Spacer(modifier = Modifier.width(20.dp))

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Health Score", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Outlined.Info, null, modifier = Modifier.size(14.dp), tint = Color.White.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.weight(1f))
                    Row {
                        repeat(5) { i ->
                            Icon(Icons.Default.Star, null, modifier = Modifier.size(16.dp), tint = if(i < analysis.starRating.toInt()) Color(0xFFFFC107) else Color.White.copy(0.1f))
                        }
                    }
                }
                Text(analysis.healthStatus, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = scoreColor)
                Text(analysis.healthSummary, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
fun NutritionSummaryCard(nutrition: NutritionSummary) {
    var isExpanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.animateContentSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Nutrition Summary", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
            Text("Per 100g", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NutritionItem(Modifier.weight(1f), nutrition.calories, "", "Calories", Color(0xFFFF5252), Icons.Default.LocalFireDepartment)
            NutritionItem(Modifier.weight(1f), nutrition.protein, "", "Protein", Color(0xFFFFB74D), Icons.Default.FitnessCenter)
            NutritionItem(Modifier.weight(1f), nutrition.fat, "", "Total Fat", Color(0xFFFFD54F), Icons.Default.Opacity)
        }

        AnimatedVisibility(visible = isExpanded) {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NutritionItem(Modifier.weight(1f), nutrition.sugar, "", "Sugar", Color(0xFF64B5F6), Icons.Default.Icecream)
                    NutritionItem(Modifier.weight(1f), nutrition.fiber, "", "Fiber", Color(0xFF81C784), Icons.Default.Eco)
                    NutritionItem(Modifier.weight(1f), nutrition.sodium, "", "Sodium", Color(0xFF90A4AE), Icons.Default.Kitchen)
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        TextButton(
            onClick = { isExpanded = !isExpanded },
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(0.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isExpanded) "Show Less" else "View Full Nutrition", color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ChevronRight, null, modifier = Modifier.size(16.dp), tint = AccentGreen)
            }
        }
    }
}

@Composable
fun NutritionItem(modifier: Modifier, value: String, unit: String, label: String, color: Color, icon: ImageVector) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(value + unit, fontWeight = FontWeight.Black, color = Color.White, fontSize = 15.sp, maxLines = 1)
            Text(label, color = Color.White.copy(alpha = 0.4f), fontSize = 10.sp)
        }
    }
}

@Composable
fun SummaryBadgesRow(analysis: FoodAnalysis) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        analysis.nutriScore?.let {
            SummaryBadge(
                modifier = Modifier.weight(1f),
                label = "Nutri-Score",
                value = it,
                color = when (it.uppercase()) {
                    "A" -> Color(0xFF038141)
                    "B" -> Color(0xFF85BB2F)
                    "C" -> Color(0xFFFECB02)
                    "D" -> Color(0xFFEE8100)
                    "E" -> Color(0xFFE63E11)
                    else -> Color.Gray
                },
                icon = Icons.Default.Info
            )
        }
        analysis.novaGroup?.let {
            SummaryBadge(
                modifier = Modifier.weight(1f),
                label = "NOVA Group",
                value = it.toString(),
                color = when (it) {
                    1 -> Color(0xFF038141)
                    2 -> Color(0xFF85BB2F)
                    3 -> Color(0xFFEE8100)
                    4 -> Color(0xFFE63E11)
                    else -> Color.Gray
                },
                icon = Icons.Default.Kitchen
            )
        }
    }
}

@Composable
fun SummaryBadge(modifier: Modifier, label: String, value: String, color: Color, icon: ImageVector) {
    Card(
        modifier = modifier.border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.03f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(label, color = Color.White.copy(alpha = 0.4f), fontSize = 10.sp)
                Text(
                    text = if (label == "NOVA Group") "Group $value" else "Grade $value",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun AllergensSection(allergens: List<String>) {
    Card(
        modifier = Modifier.fillMaxWidth().border(1.dp, Color.Red.copy(alpha = 0.2f), RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Red.copy(alpha = 0.05f))
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, null, tint = Color.Red, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text("Allergens Detected", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                Text(
                    allergens.joinToString(", "),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun AiAnalysisSection(details: AiAnalysisDetails, modifier: Modifier, pros: List<String>? = null, cons: List<String>? = null) {
    var isExpanded by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.animateContentSize().border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.03f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF64B5F6), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("AI Analysis", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                Spacer(modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.Info, null, modifier = Modifier.size(14.dp), tint = Color.White.copy(alpha = 0.3f))
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text("What's good", color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            val goodItemsList = pros ?: details.whatsGood
            val goodItems = if (isExpanded) goodItemsList else goodItemsList.take(2)
            goodItems.forEach { 
                AnalysisItem(it, Icons.Default.CheckCircle, AccentGreen)
            }
            
            AnimatedVisibility(visible = isExpanded) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("What to watch", color = Color(0xFFFFB74D), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    val watchItemsList = cons ?: details.whatToWatch
                    watchItemsList.forEach { 
                        AnalysisItem(it, Icons.Default.Error, Color(0xFFFFB74D))
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = { isExpanded = !isExpanded },
                modifier = Modifier.fillMaxWidth().height(36.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.05f)),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(if (isExpanded) "Show Less" else "Read Full Analysis", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ChevronRight, null, modifier = Modifier.size(14.dp), tint = AccentGreen)
            }
        }
    }
}

@Composable
fun AnalysisItem(text: String, icon: ImageVector, color: Color) {
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, lineHeight = 14.sp)
    }
}

@Composable
fun IngredientsSection(ingredients: List<IngredientItem>) {
    Card(
        modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.03f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Eco, null, tint = AccentGreen, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ingredients", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
            ingredients.take(5).forEach { 
                IngredientRow(it)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LegendItem(AccentGreen, "Safe")
                Spacer(modifier = Modifier.width(8.dp))
                LegendItem(Color(0xFFFFB74D), "Moderate")
                Spacer(modifier = Modifier.width(8.dp))
                LegendItem(Color.Red, "Avoid")
            }
        }
    }
}

@Composable
fun IngredientRow(item: IngredientItem) {
    val color = when(item.safety) {
        "Safe" -> AccentGreen
        "Moderate" -> Color(0xFFFFB74D)
        "Avoid" -> Color.Red
        else -> Color.Gray
    }
    Row(modifier = Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.CheckCircle, null, tint = color, modifier = Modifier.size(12.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(item.name, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, color = Color.White.copy(alpha = 0.4f), fontSize = 9.sp)
    }
}

@Composable
fun AdditivesCard(additives: AdditiveDetails) {
    Card(
        modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.03f))
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.05f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Science, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text("Additives Detected", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 12.sp)
                Text("Contains ${additives.count} Additives", color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun DietBadge(badge: DietBadgeInfo) {
    val color = if (badge.isCompatible) AccentGreen else Color.Red
    Surface(
        color = color.copy(alpha = 0.1f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (badge.isCompatible) Icons.Default.Check else Icons.Default.Close, null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(badge.label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SourceSection(sources: List<String>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Source, null, tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.size(12.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            "Source: ${sources.joinToString(", ")}",
            color = Color.White.copy(alpha = 0.3f),
            fontSize = 10.sp,
            textAlign = TextAlign.End
        )
    }
}

@Composable
fun AlternativeCardSmall(alt: AlternativeProduct, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(220.dp)
            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.03f))
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(60.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f))) {
                if (alt.imageUrl != null) {
                    AsyncImage(model = alt.imageUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Default.Fastfood, null, modifier = Modifier.align(Alignment.Center).size(24.dp), tint = Color.Gray)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(alt.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Alternative", color = Color.White.copy(0.4f), fontSize = 10.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${alt.score}/100", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(alt.status, color = AccentGreen, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun ResultBottomBar(scannedDate: String, isFavorite: Boolean, onScanAgain: () -> Unit, onAddToFavorites: () -> Unit) {
    Surface(color = Color(0xFF0F0F0F), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp).navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Date Section
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarToday, null, tint = Color.White.copy(0.4f), modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Scanned on", color = Color.White.copy(0.4f), fontSize = 10.sp)
                    }
                    Text(scannedDate, color = Color.White.copy(0.6f), fontSize = 11.sp, maxLines = 1)
                }
                
                Spacer(modifier = Modifier.width(12.dp))

                // Scan Again Button
                OutlinedButton(
                    onClick = onScanAgain,
                    modifier = Modifier.height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Default.QrCodeScanner, null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Again", color = Color.White, fontSize = 13.sp)
                }
                
                Spacer(modifier = Modifier.width(8.dp))

                // Add to Favorites Button
                Button(
                    onClick = onAddToFavorites,
                    modifier = Modifier.height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(
                        if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, 
                        null, 
                        modifier = Modifier.size(16.dp),
                        tint = if (isFavorite) Color.Red else Color.Black
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (isFavorite) "Saved" else "Add to Favorites", 
                        color = Color.Black, 
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
