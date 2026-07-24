package com.kdstudios.foodscanai

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kdstudios.foodscanai.network.Product
import com.kdstudios.foodscanai.ui.components.AppBackground
import com.kdstudios.foodscanai.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(product: Product, onDismiss: () -> Unit) {
    val scrollState = rememberScrollState()

    AppBackground {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Scan Result", fontWeight = FontWeight.Bold, color = Color.White) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                    },
                    actions = {
                        IconButton(onClick = { /* TODO */ }) {
                            Icon(Icons.Outlined.FavoriteBorder, contentDescription = "Favorite", tint = Color.White)
                        }
                        IconButton(onClick = { /* TODO */ }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share", tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            containerColor = Color.Transparent,
            bottomBar = {
                Surface(
                    color = BottomNavBackground,
                    modifier = Modifier.fillMaxWidth(),
                    tonalElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .navigationBarsPadding(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan Again", color = Color.White)
                        }
                        Button(
                            onClick = { /* TODO */ },
                            modifier = Modifier
                                .weight(1.5f)
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
                        ) {
                            Icon(Icons.Default.Favorite, null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add to Favorites")
                        }
                    }
                }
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = product.image_url,
                        contentDescription = null,
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(CardBackground),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            product.product_name ?: "Unknown Product",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                            color = Color.White
                        )
                        Text(
                            product.brands ?: "Unknown Brand",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Badge(
                                containerColor = AccentGreen.copy(alpha = 0.15f),
                                contentColor = AccentGreen
                            ) {
                                Text(product.categories?.split(",")?.firstOrNull() ?: "Dairy", modifier = Modifier.padding(4.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                product.brands ?: "Epigamia",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Barcode: ${product._id ?: "N/A"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                // 2. Health Score Gauge
                HealthScoreSection(score = product.nutriscore_score ?: 82)

                Spacer(modifier = Modifier.height(24.dp))

                // 3. Nutrition Summary
                Text("Nutrition Summary", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
                Text("Per 100g", color = TextSecondary, fontSize = 12.sp, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NutritionItem(Modifier.weight(1f), "120", "kcal", "Calories", Icons.Default.LocalFireDepartment, Color(0xFFFF5722))
                    NutritionItem(Modifier.weight(1f), "${product.nutriments?.proteins_100g ?: 0.0}g", "", "Protein", Icons.Default.FitnessCenter, Color(0xFF8D6E63))
                    NutritionItem(Modifier.weight(1f), "${product.nutriments?.fat_100g ?: 0.0}g", "", "Total Fat", Icons.Default.Opacity, Color(0xFFFFC107))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NutritionItem(Modifier.weight(1f), "${product.nutriments?.sugar_100g ?: 0.0}g", "", "Sugar", Icons.Default.Icecream, Color(0xFF03A9F4))
                    NutritionItem(Modifier.weight(1f), "${product.nutriments?.fiber_100g ?: 0.0}g", "", "Fiber", Icons.Default.Eco, Color(0xFF4CAF50))
                    NutritionItem(Modifier.weight(1f), "${product.nutriments?.sodium_100g?.times(1000)?.toInt() ?: 0}mg", "", "Sodium", Icons.Default.Kitchen, Color(0xFF9E9E9E))
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 4. AI Analysis & Ingredients Grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        AnalysisCard(
                            title = "AI Analysis",
                            icon = Icons.Default.AutoAwesome,
                            content = {
                                AnalysisList("What's good", listOf("High in protein", "Low in sugar", "Probiotics for gut health"), true)
                                Spacer(modifier = Modifier.height(12.dp))
                                AnalysisList("What to watch", listOf("Contains added flavors", "Sodium is moderate"), false)
                            }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        AnalysisCard(
                            title = "Ingredients",
                            icon = Icons.Default.Eco,
                            content = {
                                IngredientList(listOf("Pasteurized Milk", "Milk Solids", "Active Cultures"), 0)
                                IngredientList(listOf("Natural Flavour"), 1)
                                IngredientList(listOf("Stabilizer (INS 440)"), 2)
                            }
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        AnalysisCard(
                            title = "Additives",
                            icon = Icons.Default.Science,
                            content = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Warning, null, tint = Color(0xFFFFC107), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Contains 1 Additive", color = Color.White, fontSize = 12.sp)
                                }
                                Text("INS 440 (Stabilizer)", color = TextSecondary, fontSize = 10.sp, modifier = Modifier.padding(start = 24.dp))
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 5. Diet Compatibility
                Text("Diet Compatibility", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Vegetarian", "Keto Friendly", "High Protein", "Gluten Free")) { label ->
                        DietBadge(label, true)
                    }
                    item { DietBadge("Vegan", false) }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 6. Better Alternatives
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Better Alternatives", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
                    Text("View all", color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { AlternativeCard("Amul Greek Yogurt", "Excellent", 91) }
                    item { AlternativeCard("Epigamia Plain", "Very Good", 89) }
                }

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
fun HealthScoreSection(score: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(80.dp)) {
                val animatedScore by animateFloatAsState(targetValue = score / 100f, animationSpec = tween(1500))
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(Color.DarkGray, 0f, 360f, false, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Color.Red, Color.Yellow, AccentGreen)),
                        startAngle = -90f,
                        sweepAngle = 360f * animatedScore,
                        useCenter = false,
                        style = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(score.toString(), fontWeight = FontWeight.Black, fontSize = 24.sp, color = Color.White)
                    Text("/100", fontSize = 10.sp, color = TextSecondary)
                }
            }
            Spacer(modifier = Modifier.width(20.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Health Score", fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Outlined.Info, null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.weight(1f))
                    repeat(4) { Icon(Icons.Default.Star, null, tint = Color(0xFFFFC107), modifier = Modifier.size(16.dp)) }
                    Icon(Icons.Default.StarBorder, null, tint = Color.DarkGray, modifier = Modifier.size(16.dp))
                }
                Text("Good Choice", fontWeight = FontWeight.Black, color = AccentGreen, fontSize = 18.sp)
                Text("This is a healthy choice with good nutritional value.", color = TextSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun NutritionItem(modifier: Modifier, value: String, unit: String, label: String, icon: ImageVector, iconColor: Color) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = iconColor, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, fontWeight = FontWeight.Black, color = Color.White, fontSize = 16.sp)
                if (unit.isNotEmpty()) Text(unit, fontSize = 10.sp, color = TextSecondary, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp))
            }
            Text(label, fontSize = 10.sp, color = TextSecondary)
        }
    }
}

@Composable
fun AnalysisCard(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.1f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = AccentGreen, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                Spacer(modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.Info, null, tint = TextSecondary, modifier = Modifier.size(14.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun AnalysisList(title: String, items: List<String>, isPositive: Boolean) {
    Text(title, fontWeight = FontWeight.Bold, color = if (isPositive) AccentGreen else Color(0xFFFFC107), fontSize = 12.sp)
    Spacer(modifier = Modifier.height(4.dp))
    items.forEach { item ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
            Icon(
                if (isPositive) Icons.Default.CheckCircle else Icons.Default.Error,
                null,
                tint = if (isPositive) AccentGreen else Color(0xFFFFC107),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(item, color = Color.White, fontSize = 11.sp)
        }
    }
}

@Composable
fun IngredientList(items: List<String>, safetyLevel: Int) { // 0: Safe, 1: Moderate, 2: Avoid
    val color = when(safetyLevel) {
        0 -> Color(0xFF4CAF50)
        1 -> Color(0xFFFFC107)
        else -> Color(0xFFF44336)
    }
    items.forEach { item ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
            Spacer(modifier = Modifier.width(8.dp))
            Text(item, color = Color.White, fontSize = 11.sp)
        }
    }
}

@Composable
fun DietBadge(label: String, isCompatible: Boolean) {
    Surface(
        color = if (isCompatible) AccentGreen.copy(alpha = 0.1f) else Color.Red.copy(alpha = 0.1f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isCompatible) AccentGreen.copy(alpha = 0.3f) else Color.Red.copy(alpha = 0.3f))
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (isCompatible) Icons.Default.Check else Icons.Default.Close,
                null,
                tint = if (isCompatible) AccentGreen else Color.Red,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, color = if (isCompatible) Color.White else Color.Red.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AlternativeCard(name: String, status: String, score: Int) {
    Card(
        modifier = Modifier.width(180.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.1f))
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Color.DarkGray))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(name, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 12.sp, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(score.toString(), color = AccentGreen, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Text("/100 • $status", color = TextSecondary, fontSize = 8.sp)
                }
            }
        }
    }
}
