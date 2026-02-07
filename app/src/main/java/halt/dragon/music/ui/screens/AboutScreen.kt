package halt.dragon.music.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NavigateNext
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import halt.dragon.music.R
import halt.dragon.music.ui.theme.AmberPrimary

private const val PAGE_MAIN = 0
private const val PAGE_CREDITS = 1
private const val PAGE_LEGAL = 2

@Composable
fun AboutScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentPage by remember { mutableIntStateOf(PAGE_MAIN) }

    // Animated gradient
    val infiniteTransition = rememberInfiniteTransition(label = "about_gradient")
    val offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gradient_offset"
    )

    // Cyan and white, shifted vertically over time, darkened with overlay
    val gradientColors = listOf(
        Color(0xFF006B6B),  // dark tinted cyan
        Color(0xFF1A3A3A),  // mid transition
        Color(0xFF2A2A2A)   // dark gray-white
    )

    val gradientBrush = Brush.linearGradient(
        colors = gradientColors,
        start = Offset(0f, -600f + offset * 1200f),
        end = Offset(0f, 1200f + offset * 600f)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(gradientBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                if (targetState > initialState) {
                    slideInHorizontally { it } togetherWith slideOutHorizontally { -it }
                } else {
                    slideInHorizontally { -it } togetherWith slideOutHorizontally { it }
                }
            },
            label = "about_page_transition"
        ) { page ->
            when (page) {
                PAGE_MAIN -> AboutMainPage(
                    onClose = onClose,
                    onCredits = { currentPage = PAGE_CREDITS },
                    onLegal = { currentPage = PAGE_LEGAL }
                )
                PAGE_CREDITS -> AboutSubPage(
                    title = "Credits",
                    onBack = { currentPage = PAGE_MAIN },
                    onClose = onClose
                ) { CreditsContent() }
                PAGE_LEGAL -> AboutSubPage(
                    title = "Legal",
                    onBack = { currentPage = PAGE_MAIN },
                    onClose = onClose
                ) { LegalContent() }
            }
        }
    }
}

@Composable
private fun AboutMainPage(
    onClose: () -> Unit,
    onCredits: () -> Unit,
    onLegal: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Close button top-right
        Box(modifier = Modifier.fillMaxWidth()) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color.White.copy(alpha = 0.7f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // App icon
        Image(
            painter = painterResource(id = R.drawable.app_icon),
            contentDescription = "App icon",
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
        )

        Spacer(modifier = Modifier.height(20.dp))

        // App name
        Text(
            text = "Music",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold
            ),
            color = Color.White
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Developer
        Text(
            text = "HALt The Dragon",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Version badge
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.15f))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text(
                text = "1.0",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Website link
        AboutLinkItem(
            text = "Source Code",
            trailingIcon = { 
                Icon(
                    Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp)
                )
            },
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/halt-spesn/music-player"))
                context.startActivity(intent)
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Report an Issue
        AboutLinkItem(
            text = "Report an Issue",
            trailingIcon = {
                Icon(
                    Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp)
                )
            },
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/halt-spesn/music-player/issues/new"))
                context.startActivity(intent)
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Credits
        AboutLinkItem(
            text = "Credits",
            trailingIcon = {
                Icon(
                    Icons.Rounded.NavigateNext,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp)
                )
            },
            onClick = onCredits
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Legal
        AboutLinkItem(
            text = "Legal",
            trailingIcon = {
                Icon(
                    Icons.Rounded.NavigateNext,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp)
                )
            },
            onClick = onLegal
        )

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun AboutLinkItem(
    text: String,
    trailingIcon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.9f)
        )
        trailingIcon()
    }
}

@Composable
private fun AboutSubPage(
    title: String,
    onBack: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        // Top bar with back, title, close
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )

            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color.White.copy(alpha = 0.7f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            content()
        }
    }
}

@Composable
private fun CreditsContent() {
    // Code by
    Text(
        text = "Code by",
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Bold
        ),
        color = Color.White
    )

    Spacer(modifier = Modifier.height(8.dp))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Clause Opus 4.6",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.9f)
        )
    }

    Spacer(modifier = Modifier.height(24.dp))

    // Built with
    Text(
        text = "Built with",
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Bold
        ),
        color = Color.White
    )

    Spacer(modifier = Modifier.height(8.dp))

    val technologies = listOf(
        "Jetpack Compose",
        "Media3 ExoPlayer",
        "Kotlin",
        "Material Design 3"
    )

    technologies.forEach { tech ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = tech,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.9f)
            )
        }
    }

    Spacer(modifier = Modifier.height(24.dp))

    // Inspired by
    Text(
        text = "Inspired by",
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Bold
        ),
        color = Color.White
    )

    Spacer(modifier = Modifier.height(8.dp))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Amberol by Emmanuele Bassi",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.9f)
        )
    }

    Spacer(modifier = Modifier.height(32.dp))
}

@Composable
private fun LegalContent() {
    Text(
        text = "\u00A9 2026 HALt The Dragon",
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White.copy(alpha = 0.9f)
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text(
        text = "This application is free software. You can redistribute it and/or modify it under the terms of your choosing.",
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.7f),
        lineHeight = 22.sp
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text(
        text = "This application comes with absolutely no warranty.",
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.7f),
        lineHeight = 22.sp
    )

    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = "Third-Party Libraries",
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Bold
        ),
        color = Color.White
    )

    Spacer(modifier = Modifier.height(8.dp))

    val libraries = listOf(
        "AndroidX Compose" to "Apache License 2.0",
        "Media3 ExoPlayer" to "Apache License 2.0",
        "AndroidX Palette" to "Apache License 2.0",
        "Material Icons" to "Apache License 2.0",
        "Coil" to "Apache License 2.0"
    )

    libraries.forEach { (name, license) ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f)
            )
            Text(
                text = license,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.5f)
            )
        }
    }

    Spacer(modifier = Modifier.height(32.dp))
}
