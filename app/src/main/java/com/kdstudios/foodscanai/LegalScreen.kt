package com.kdstudios.foodscanai

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kdstudios.foodscanai.ui.components.AppBackground
import com.kdstudios.foodscanai.ui.theme.AccentGreen

enum class LegalType(val title: String, val url: String? = null) {
    ABOUT("About Food Scan AI", null),
    PRIVACY("Privacy Policy", "https://sites.google.com/view/food-scan-ai/home"),
    TERMS("Terms & Conditions", "https://sites.google.com/view/food-scan-ai/terms-and-conditions")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalScreen(type: LegalType, onBack: () -> Unit) {
    AppBackground {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(type.title, fontWeight = FontWeight.Bold, color = Color.White) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            containerColor = Color.Transparent
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                if (type.url != null) {
                    LegalWebView(type.url)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp)
                    ) {
                        Text(
                            text = getAboutContent(),
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 14.sp,
                            lineHeight = 22.sp
                        )
                        Spacer(modifier = Modifier.height(40.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun LegalWebView(url: String) {
    var isLoading by remember { mutableStateOf(true) }
    
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                        }
                    }
                    settings.javaScriptEnabled = true
                    loadUrl(url)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        
        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                CircularProgressIndicator(color = AccentGreen)
            }
        }
    }
}

private fun getAboutContent() = """
    Food Scan AI is your ultimate companion for a healthier lifestyle. Using smart scan technology, our app helps you decode complex food labels, understand ingredients, and make informed choices in seconds.
    
    We source our product information from World Food Facts (Open Food Facts) and other certified, authoritative databases to ensure you get the most accurate and up-to-date nutritional data available.
    
    Version: 1.0.3
    Developer: KD Studios
    Contact: rahulkd2112@gmail.com
    
    Our mission is to bring transparency to the food industry and empower users with smart nutritional insights.
""".trimIndent()

private fun getPrivacyContent() = """
    Last Updated: June 2024
    
    1. Data Collection
    Food Scan AI prioritizes your privacy. Most of your data, including scan history, is stored locally on your device using an encrypted database.
    
    2. AI Processing
    Images and text prompts sent for analysis are processed by Google's Gemini AI. This data is used solely for generating nutritional insights and is not stored permanently by us.
    
    3. Analytics
    We may collect anonymous usage data to improve app performance and user experience.
    
    4. Your Rights
    You can delete your entire scan history at any time through the app settings.
""".trimIndent()

private fun getTermsContent() = """
    1. Acceptance of Terms
    By using Food Scan AI, you agree to these terms.
    
    2. AI Accuracy
    While we strive for 100% accuracy, AI-generated insights are for informational purposes only. Always consult a medical professional for specific dietary needs or allergies.
    
    3. User Responsibility
    Users are responsible for verifying information on physical product packaging.
    
    4. Prohibited Use
    You agree not to misuse the AI services or attempt to reverse-engineer the application.
""".trimIndent()
