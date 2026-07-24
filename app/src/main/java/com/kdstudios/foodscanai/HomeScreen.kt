package com.kdstudios.foodscanai

import android.content.Intent
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kdstudios.foodscanai.database.FoodScanDatabase
import com.kdstudios.foodscanai.database.FoodScanEntity
import com.kdstudios.foodscanai.network.AiAnalysisHelper
import com.kdstudios.foodscanai.network.FoodAnalysis
import com.kdstudios.foodscanai.network.AlternativeProduct
import com.kdstudios.foodscanai.ui.components.AppBackground
import com.kdstudios.foodscanai.ui.theme.*
import com.google.gson.Gson
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    // Core State for Screens - Navigation Stack
    val navigationStack = remember { mutableStateListOf<AppScreen>(AppScreen.Home) }
    val currentScreen = navigationStack.last()
    
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Home, 1: History, 2: Favorites
    
    // Function to navigate to new screen
    val navigateTo: (AppScreen) -> Unit = { screen ->
        if (navigationStack.last() != screen) {
            navigationStack.add(screen)
        }
    }
    
    // Function to go back
    val goBack: () -> Unit = {
        if (navigationStack.size > 1) {
            navigationStack.removeAt(navigationStack.size - 1)
        }
    }

    // Handle System Back Button
    BackHandler(enabled = navigationStack.size > 1) {
        goBack()
    }
    
    // AI Related State
    var aiResult by remember { mutableStateOf<FoodAnalysis?>(null) }
    var isAiLoading by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var capturedImageBase64 by remember { mutableStateOf<String?>(null) }
    
    // Legal Screen State
    var selectedLegalType by remember { mutableStateOf<LegalType?>(null) }
    
    // Menu State
    var showMenu by remember { mutableStateOf(false) }

    val db = remember { FoodScanDatabase.getDatabase(context) }
    val allHistory by db.foodScanDao().getAllScans().collectAsState(initial = emptyList())
    val favoriteHistory by db.foodScanDao().getFavoriteScans().collectAsState(initial = emptyList())

    val historyItems = when (selectedTab) {
        2 -> favoriteHistory
        else -> allHistory
    }

    // Navigation Switcher
    when (currentScreen) {
        AppScreen.Scanner -> {
            ScannerScreen(onClose = goBack)
        }
        AppScreen.QuickScanner -> {
            QuickScannerScreen(
                onImageCaptured = { base64 ->
                    capturedImageBase64 = base64
                    goBack() // Close camera
                    AiAnalysisHelper.performAiAnalysis(
                        context = context,
                        scope = scope,
                        imagebase64 = base64,
                        onLoading = { isAiLoading = it },
                        onError = { aiError = it },
                        onSuccess = { aiResult = it }
                    )
                },
                onClose = goBack
            )
        }
        AppScreen.Notifications -> {
            NotificationScreen(onBack = goBack)
        }
        AppScreen.Legal -> {
            LegalScreen(type = selectedLegalType ?: LegalType.ABOUT, onBack = goBack)
        }
        AppScreen.Home -> {
            if (aiResult != null) {
                // Handle system back when showing AI Result
                BackHandler {
                    aiResult = null
                    capturedImageBase64 = null
                }

                AiResultScreen(
                    analysis = aiResult!!,
                    capturedImageBase64 = capturedImageBase64,
                    onAlternativeClick = { alt ->
                        val altName = alt.name
                        aiResult = null
                        capturedImageBase64 = null
                        AiAnalysisHelper.performAiAnalysis(
                            context = context,
                            scope = scope,
                            textPrompt = "Product: $altName",
                            onLoading = { isAiLoading = it },
                            onError = { aiError = it },
                            onSuccess = { aiResult = it }
                        )
                    },
                    onClose = {
                        aiResult = null
                        capturedImageBase64 = null
                    }
                )
            } else {
                MainHomeScreenContent(
                    selectedTab = selectedTab,
                    onTabSelected = { 
                        selectedTab = it 
                    },
                    historyItems = historyItems,
                    isAiLoading = isAiLoading,
                    aiError = aiError,
                    onAiErrorDismiss = { aiError = null; isAiLoading = false },
                    onScannerClick = { navigateTo(AppScreen.Scanner) },
                    onQuickScannerClick = { navigateTo(AppScreen.QuickScanner) },
                    onNotificationClick = { navigateTo(AppScreen.Notifications) },
                    showMenu = showMenu,
                    onMenuToggle = { showMenu = it },
                    onLegalClick = { type ->
                        selectedLegalType = type
                        navigateTo(AppScreen.Legal)
                    },
                    capturedImageBase64 = capturedImageBase64,
                    onAlternativeClick = { alt ->
                        val altName = alt.name
                        aiResult = null
                        capturedImageBase64 = null
                        AiAnalysisHelper.performAiAnalysis(
                            context = context,
                            scope = scope,
                            textPrompt = "Product: $altName",
                            onLoading = { isAiLoading = it },
                            onError = { aiError = it },
                            onSuccess = { aiResult = it }
                        )
                    }
                )
            }
        }
    }
}

sealed class AppScreen {
    object Home : AppScreen()
    object Scanner : AppScreen()
    object QuickScanner : AppScreen()
    object Notifications : AppScreen()
    object Legal : AppScreen()
}

@Composable
fun MainHomeScreenContent(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    historyItems: List<FoodScanEntity>,
    isAiLoading: Boolean,
    aiError: String?,
    onAiErrorDismiss: () -> Unit,
    onScannerClick: () -> Unit,
    onQuickScannerClick: () -> Unit,
    onNotificationClick: () -> Unit,
    showMenu: Boolean,
    onMenuToggle: (Boolean) -> Unit,
    onLegalClick: (LegalType) -> Unit,
    capturedImageBase64: String?,
    onAlternativeClick: (AlternativeProduct) -> Unit
) {
    val context = LocalContext.current
    var selectedEntityForDetail by remember { mutableStateOf<FoodScanEntity?>(null) }

    if (selectedEntityForDetail != null) {
        val analysis = remember(selectedEntityForDetail) {
            Gson().fromJson(selectedEntityForDetail!!.analysisJson, FoodAnalysis::class.java)
        }
        BackHandler {
            selectedEntityForDetail = null
        }
        AiResultScreen(
            analysis = analysis,
            capturedImageBase64 = selectedEntityForDetail!!.imageBase64,
            onAlternativeClick = { alt ->
                selectedEntityForDetail = null
                onAlternativeClick(alt)
            },
            onClose = { selectedEntityForDetail = null }
        )
        return
    }

    AppBackground(resourceId = R.drawable.background) {
        Scaffold(
            bottomBar = { 
                BottomNavigationBar(
                    selectedTab = selectedTab,
                    onTabSelected = onTabSelected
                ) 
            },
            containerColor = Color.Transparent
        ) { paddingValues ->
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item {
                        HomeScreenHeader(
                            onMenuClick = { onMenuToggle(true) },
                            onNotificationClick = onNotificationClick
                        )
                    }

                    if (selectedTab == 0) {
                        item { HealthNewsCard(onClick = onNotificationClick) }
                        item { QuickScanBanner(onScanClick = onQuickScannerClick) }
                        item { BarcodeScanCard(onClick = onScannerClick) }
                    }

                    item {
                        RecentScansHeader(title = if (selectedTab == 2) "My Favorites" else "Recent Scans")
                    }

                    if (historyItems.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                Text(if (selectedTab == 2) "No favorites yet." else "No scans yet. Start scanning!", color = Color.White.copy(alpha = 0.5f))
                            }
                        }
                    } else {
                        val displayItems = if (selectedTab == 0) historyItems.take(5) else historyItems
                        items(displayItems) { entity ->
                            HistoryItemRow(entity) {
                                selectedEntityForDetail = entity
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        item { WhySection() }
                    }
                    
                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }

                // Popup Menu with custom background image and green theme
                if (showMenu) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onMenuToggle(false) }
                            .background(Color.Black.copy(alpha = 0.4f))
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 60.dp, start = 24.dp)
                                .width(260.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(enabled = false) { }
                        ) {
                            // Use the renamed menu_bg_3dot image as background
                            Image(
                                painter = painterResource(id = R.drawable.menu_bg_3dot),
                                contentDescription = null,
                                modifier = Modifier.matchParentSize(),
                                contentScale = ContentScale.FillBounds
                            )
                            
                            // Dark overlay to ensure text readability if the image is light
                            Box(modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.2f)))

                            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                                Text(
                                    "MENU",
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 2.sp
                                )
                                
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ProfessionalMenuItem(Icons.AutoMirrored.Filled.HelpOutline, "Help & Support", Color.White) { 
                                        onMenuToggle(false)
                                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                                            data = "mailto:rahulkd2112@gmail.com".toUri()
                                            putExtra(Intent.EXTRA_SUBJECT, "Food Scan AI - Support Request")
                                        }
                                        context.startActivity(intent)
                                    }
                                    ProfessionalMenuItem(Icons.Default.PrivacyTip, "Privacy Policy", Color.White) { 
                                        onMenuToggle(false)
                                        onLegalClick(LegalType.PRIVACY) 
                                    }
                                    ProfessionalMenuItem(Icons.Default.Gavel, "Terms & Conditions", Color.White) { 
                                        onMenuToggle(false)
                                        onLegalClick(LegalType.TERMS) 
                                    }
                                    
                                    ProfessionalMenuItem(Icons.Default.Info, "About Food Scan AI", AccentGreen) { 
                                        onMenuToggle(false)
                                        onLegalClick(LegalType.ABOUT)
                                    }
                                }

                                Spacer(modifier = Modifier.height(24.dp))
                                
                                Text(
                                    "Version 1.0.3",
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                    textAlign = TextAlign.Center,
                                    color = Color.White.copy(0.4f),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isAiLoading || aiError != null) {
            AIResultDialog(
                isLoading = isAiLoading,
                error = aiError,
                capturedImageBase64 = capturedImageBase64,
                onDismiss = onAiErrorDismiss
            )
        }
    }
}

@Composable
fun ProfessionalMenuItem(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, null, tint = Color.White.copy(alpha = 0.2f), modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun HealthNewsCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AccentGreen.copy(alpha = 0.1f)),
        border = BorderStroke(1.dp, AccentGreen.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.NotificationsActive, null, tint = AccentGreen, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    "Daily Health Tip",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = AccentGreen
                )
                Text(
                    "New food safety guidelines released for organic produce. Check how it affects you.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
fun HomeScreenHeader(onMenuClick: () -> Unit, onNotificationClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onMenuClick) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Menu",
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
        
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = buildAnnotatedString {
                    append("Food Scan ")
                    withStyle(style = SpanStyle(color = AccentGreen)) {
                        append("AI")
                    }
                },
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 24.sp
                ),
                color = Color.White
            )
            Text(
                text = "Smart food insights, healthier you",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f)
            )
        }

        IconButton(onClick = onNotificationClick) {
            Box {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = "Notifications",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(AccentGreen)
                        .align(Alignment.TopEnd)
                        .border(1.dp, Color.Black, CircleShape)
                )
            }
        }
    }
}

@Composable
fun QuickScanBanner(onScanClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .height(200.dp),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.homescreen),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Eat Smart,\nLive Healthy",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 32.sp
                        ),
                        color = Color.White
                    )
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clickable(onClick = onScanClick),
                    shape = RoundedCornerShape(28.dp),
                    color = Color.White
                ) {
                    Row(
                        modifier = Modifier.padding(start = 24.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Quick Scan (AI)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.Black
                        )
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = AccentGreen
                        ) {
                            Icon(Icons.Default.CameraAlt, null, tint = Color.White, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BarcodeScanCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .height(90.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(50.dp),
                shape = RoundedCornerShape(14.dp),
                color = AccentGreen.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, AccentGreen.copy(alpha = 0.4f))
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = null,
                    tint = AccentGreen,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Barcode Scan",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    text = "Get detailed product information",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }

            Icon(Icons.Default.ChevronRight, null, tint = Color.White.copy(alpha = 0.5f))
        }
    }
}

@Composable
fun RecentScansHeader(title: String = "Recent Scans") {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
    }
}

@Composable
fun HistoryItemRow(entity: FoodScanEntity, onClick: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showMenu by remember { mutableStateOf(false) }
    
    val statusColor = when {
        entity.healthScore >= 80 -> ScoreExcellent
        entity.healthScore >= 60 -> ScoreGood
        else -> Color.Red
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                if (entity.remoteImageUrl != null) {
                    AsyncImage(
                        model = entity.remoteImageUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(Icons.Default.Fastfood, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(32.dp))
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entity.productName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = "${entity.brand} • ${entity.date}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .background(statusColor.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = entity.healthScore.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = entity.healthStatus,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = statusColor
                    )
                    
                    if (entity.isFavorite) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.Default.Favorite, null, tint = Color.Red, modifier = Modifier.size(14.dp))
                    }
                }
            }
            
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, null, tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(20.dp))
                }
                
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier.background(Color(0xFF1A1A1A))
                ) {
                    DropdownMenuItem(
                        text = { Text(if (entity.isFavorite) "Remove Favorite" else "Add Favorite", color = Color.White) },
                        leadingIcon = { Icon(if (entity.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if (entity.isFavorite) Color.Red else Color.White) },
                        onClick = {
                            showMenu = false
                            scope.launch {
                                FoodScanDatabase.getDatabase(context).foodScanDao().updateFavoriteStatus(entity.id, !entity.isFavorite)
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = Color.Red) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color.Red) },
                        onClick = {
                            showMenu = false
                            scope.launch {
                                FoodScanDatabase.getDatabase(context).foodScanDao().deleteScan(entity)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun WhySection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
    ) {
        Text(
            text = "Why Food Scan AI?",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
        
        Spacer(modifier = Modifier.height(20.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            WhyItem(Icons.Default.AutoAwesome, "AI Analysis", "Smart insights", AccentGreen)
            WhyItem(Icons.Default.Spa, "Healthy", "Better choices", Color.Yellow)
            WhyItem(Icons.Default.VolunteerActivism, "Nutrition", "Know your food", Color.Red)
            WhyItem(Icons.Default.History, "History", "Track progress", Color.Cyan)
        }
    }
}

@Composable
fun WhyItem(icon: ImageVector, title: String, subtitle: String, iconColor: Color) {
    Column(
        modifier = Modifier.width(80.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color.White.copy(alpha = 0.05f)
        ) {
            Icon(icon, null, tint = iconColor, modifier = Modifier.padding(12.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = title, style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center)
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp), color = TextSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
fun BottomNavigationBar(selectedTab: Int, onTabSelected: (Int) -> Unit) {
    NavigationBar(
        containerColor = Color.Black.copy(alpha = 0.9f),
        modifier = Modifier
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .clip(RoundedCornerShape(32.dp))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)), RoundedCornerShape(32.dp)),
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { 
                onTabSelected(0)
            },
            icon = { Icon(Icons.Default.Home, null) },
            label = { Text("Home", fontSize = 10.sp) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = AccentGreen,
                selectedTextColor = AccentGreen,
                unselectedIconColor = Color.Gray,
                unselectedTextColor = Color.Gray,
                indicatorColor = AccentGreen.copy(alpha = 0.15f)
            )
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onTabSelected(1) },
            icon = { Icon(Icons.Default.History, null) },
            label = { Text("History", fontSize = 10.sp) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = AccentGreen,
                selectedTextColor = AccentGreen,
                unselectedIconColor = Color.Gray,
                unselectedTextColor = Color.Gray,
                indicatorColor = AccentGreen.copy(alpha = 0.15f)
            )
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = { onTabSelected(2) },
            icon = { Icon(Icons.Default.Favorite, null) },
            label = { Text("Favorites", fontSize = 10.sp) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = AccentGreen,
                selectedTextColor = AccentGreen,
                unselectedIconColor = Color.Gray,
                unselectedTextColor = Color.Gray,
                indicatorColor = AccentGreen.copy(alpha = 0.15f)
            )
        )
    }
}

@Composable
fun AIResultDialog(
    isLoading: Boolean,
    error: String?,
    capturedImageBase64: String? = null,
    onDismiss: () -> Unit
) {
    val capturedBitmap = remember(capturedImageBase64) {
        capturedImageBase64?.let {
            val decodedString = android.util.Base64.decode(it, android.util.Base64.DEFAULT)
            android.graphics.BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "laser")
    val laserOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laserOffset"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Background: Captured Image (if available)
        if (capturedBitmap != null) {
            Image(
                bitmap = capturedBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            // Dark overlay for readability
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
        } else {
            AppBackground {}
        }

        // 2. Laser Scan Line
        if (isLoading && capturedBitmap != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .offset { IntOffset(0, (laserOffset * 800).dp.roundToPx()) } // Adjust based on screen height
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, AccentGreen, Color.Transparent)
                        )
                    )
                    .shadow(10.dp, RectangleShape, ambientColor = AccentGreen, spotColor = AccentGreen)
            )
        }

        // 3. UI Content (Dialog/Card)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isLoading) {
                Box(contentAlignment = Alignment.Center) {
                    val rotationTransition = rememberInfiniteTransition(label = "rotation")
                    val rotation by rotationTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(3000, easing = LinearEasing)
                        ),
                        label = "rotation"
                    )

                    CircularProgressIndicator(
                        modifier = Modifier.size(150.dp),
                        color = AccentGreen,
                        strokeWidth = 2.dp,
                        trackColor = Color.White.copy(alpha = 0.1f)
                    )
                    
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = AccentGreen,
                            modifier = Modifier.size(40.dp).rotate(rotation)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "AI Analyzing...",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                Text(
                    "Decoding nutritional secrets...",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else if (error != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(32.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A).copy(alpha = 0.9f)),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.ErrorOutline, null, tint = Color.Red, modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Oops! Our AI is taking a nap.",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(error, color = Color.White.copy(0.6f), textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(32.dp))
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Let's try again! 🚀", fontWeight = FontWeight.Bold, color = Color.Black)
                        }
                    }
                }
            }
        }
    }
}
