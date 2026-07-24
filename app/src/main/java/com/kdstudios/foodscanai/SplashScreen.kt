package com.kdstudios.foodscanai

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kdstudios.foodscanai.ui.components.AppBackground
import com.kdstudios.foodscanai.ui.theme.AccentGreen
import com.kdstudios.foodscanai.ui.theme.SplashGradientEnd
import com.kdstudios.foodscanai.ui.theme.SplashGradientStart
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun SplashScreen(onAnimationFinished: () -> Unit) {
    var startAnimation by remember { mutableStateOf(false) }
    val alphaAnim = animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0f,
        animationSpec = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
        label = "alpha"
    )
    val scaleAnim = animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0.5f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "scale"
    )

    LaunchedEffect(Unit) {
        startAnimation = true
        delay(4000) // 4 seconds total splash time
        onAnimationFinished()
    }

    AppBackground(resourceId = R.drawable.splash_background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            // 1. Falling Foods Animation Background
            FallingFoodsBackground()

            // 2. Central Logo and App Name
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.food_scan_ai_logo),
                    contentDescription = "Logo",
                    modifier = Modifier
                        .size(240.dp)
                        .scale(scaleAnim.value)
                        .alpha(alphaAnim.value)
                        .padding(8.dp),
                    contentScale = ContentScale.Fit
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Food Scan AI",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    ),
                    color = Color.White,
                    modifier = Modifier
                        .alpha(alphaAnim.value)
                        .scale(scaleAnim.value)
                )
                
                Text(
                    text = "Healthy eating made easy",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AccentGreen.copy(alpha = 0.8f),
                    modifier = Modifier.alpha(alphaAnim.value)
                )
            }

            // 3. Bottom Branding
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 60.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "KD Studios",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 6.sp
                    ),
                    color = Color.White,
                    modifier = Modifier
                        .alpha(alphaAnim.value)
                        .graphicsLayer {
                            translationY = (1f - alphaAnim.value) * 50f
                        }
                )
            }
        }
    }
}

@Composable
fun FallingFoodsBackground() {
    val foods = listOf("🍎", "🍔", "🍕", "🥦", "🥑", "🍣", "🌮", "🍦", "🍗", "🥗")
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp
    val screenHeight = configuration.screenHeightDp

    Box(modifier = Modifier.fillMaxSize()) {
        repeat(15) { index ->
            FallingFoodItem(
                food = foods[index % foods.size],
                startX = Random.nextInt(0, screenWidth).dp,
                screenHeight = screenHeight.toFloat(),
                delay = Random.nextInt(0, 3000)
            )
        }
    }
}

@Composable
fun FallingFoodItem(
    food: String,
    startX: androidx.compose.ui.unit.Dp,
    screenHeight: Float,
    delay: Int
) {
    val infiniteTransition = rememberInfiniteTransition(label = "falling")
    val yPos by infiniteTransition.animateFloat(
        initialValue = -50f,
        targetValue = screenHeight + 50f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, delayMillis = delay, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "yPos"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Text(
        text = food,
        fontSize = 40.sp,
        modifier = Modifier
            .offset(x = startX, y = yPos.dp)
            .alpha(0.25f)
            .graphicsLayer {
                rotationZ = rotation
            }
    )
}

@Preview(showBackground = true)
@Composable
fun SplashScreenPreview() {
    com.kdstudios.foodscanai.ui.theme.FoodScanAITheme {
        SplashScreen(onAnimationFinished = {})
    }
}
