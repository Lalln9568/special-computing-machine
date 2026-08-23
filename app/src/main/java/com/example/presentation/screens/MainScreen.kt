package com.example.presentation.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.live.ZoyaState
import com.example.presentation.ZoyaViewModel
import com.example.presentation.components.ZoyaOrb

@Composable
fun MainScreen(
    viewModel: ZoyaViewModel,
    modifier: Modifier = Modifier
) {
    val zoyaState by viewModel.zoyaState.collectAsState()
    val statusText by viewModel.statusText.collectAsState()
    val pairedDevices by viewModel.pairedDevices.collectAsState()
    val wakeWordEnabled by viewModel.wakeWordEnabled.collectAsState()

    val mainDevice = pairedDevices.find { it.isMain } ?: pairedDevices.firstOrNull()

    // Status bar neon colors depending on active state
    val statusColor = when (zoyaState) {
        ZoyaState.IDLE -> Color(0xFF00D2FF)
        ZoyaState.LISTENING -> Color(0xFF00F2FE)
        ZoyaState.THINKING -> Color(0xFFB026FF)
        ZoyaState.SPEAKING -> Color(0xFFFF00D4)
        ZoyaState.EXECUTING -> Color(0xFF00FFBD)
        ZoyaState.ERROR -> Color(0xFFFF3B30)
        ZoyaState.RECONNECTING -> Color(0xFFFFAC1C)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF020612), Color(0xFF060D1E))
                )
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // --- 1. TOP HEADER STATE ROW ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Wake-word local status badge
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF101B30)),
                modifier = Modifier.height(38.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (wakeWordEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                        contentDescription = "Mic Status",
                        tint = if (wakeWordEnabled) Color(0xFF00FFBD) else Color.Red,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (wakeWordEnabled) "ZOYA ACTIVE" else "ZOYA SILENT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        letterSpacing = 1.sp
                    )
                }
            }

            // Paired laptop quick-status
            if (mainDevice != null) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF101B30)),
                    modifier = Modifier.height(38.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Computer,
                            contentDescription = "Laptop Status",
                            tint = if (mainDevice.networkStatus == "Online") Color(0xFF00FFBD) else Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mainDevice.name.uppercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }

        // --- 2. CENTRAL ANIMATED ORB ---
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            ZoyaOrb(
                state = zoyaState,
                onClick = {
                    viewModel.triggerZoyaOrbTap()
                }
            )
        }

        // --- 3. DYNAMIC STATUS & VERIFICATION READOUT ---
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            // Visual state indicator
            AnimatedContent(
                targetState = zoyaState,
                transitionSpec = {
                    fadeIn(animationSpec = tween(250)) togetherWith fadeOut(animationSpec = tween(200))
                },
                label = "state_badge"
            ) { activeState ->
                Text(
                    text = activeState.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    letterSpacing = 3.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Central Status Description text
            AnimatedContent(
                targetState = statusText,
                transitionSpec = {
                    slideInVertically { h -> h / 2 } + fadeIn() togetherWith slideOutVertically { h -> -h / 2 } + fadeOut()
                },
                label = "status_text"
            ) { text ->
                Text(
                    text = text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    lineHeight = 24.sp
                )
            }

            Spacer(modifier = Modifier.height(36.dp))

            // Subtitle hint or desktop status
            if (mainDevice != null && mainDevice.networkStatus == "Online") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = "Online",
                        tint = Color(0xFF00FFBD),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Laptop Linked • ${mainDevice.osName} • Battery ${if (mainDevice.battery != -1) "${mainDevice.battery}%" else "100%"}",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                }
            } else {
                Text(
                    text = if (wakeWordEnabled) "Zoya listens locally. Speak \"Zoya\" to activate." else "Tap the orb to start Zoya session",
                    fontSize = 12.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
