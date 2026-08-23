package com.example.presentation.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.presentation.ZoyaViewModel

@Composable
fun PermissionScreen(
    viewModel: ZoyaViewModel,
    onAllGranted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // ActivityResultLauncher for multi-permissions
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        viewModel.checkPermissions()
        val allGranted = results.values.all { it }
        if (allGranted) {
            onAllGranted()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF030A16), Color(0xFF081225))
                )
            )
            .padding(24.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Spacer(modifier = Modifier.height(36.dp))

        // Onboarding Futuristic Title
        Icon(
            imageVector = Icons.Default.Security,
            contentDescription = "Security Core",
            tint = Color(0xFF00FFBD),
            modifier = Modifier.size(64.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "ZOYA CORE ACCESS",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "To deploy Zoya's autonomous voice planning and laptop execution systems, we require standard permissions. Everything is stored locally on your device.",
            fontSize = 14.sp,
            color = Color.Gray,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Explainers lists
        PermissionExplainerCard(
            title = "Record Audio (Microphone)",
            description = "Required to capture spoken prompts and analyze local voice activation (Zoya wake-word).",
            icon = Icons.Default.Mic,
            tint = Color(0xFF00D2FF)
        )

        Spacer(modifier = Modifier.height(12.dp))

        PermissionExplainerCard(
            title = "Read Contacts",
            description = "Allows Zoya to resolve contact names when you say commands like \"Call Rahul\" or \"WhatsApp Mom\".",
            icon = Icons.Default.Person,
            tint = Color(0xFFB026FF)
        )

        Spacer(modifier = Modifier.height(12.dp))

        PermissionExplainerCard(
            title = "Make Direct Phone Calls",
            description = "Enables Zoya to place calls directly when a voice contact dialing instruction is triggered.",
            icon = Icons.Default.Call,
            tint = Color(0xFFFFAC1C)
        )

        Spacer(modifier = Modifier.height(12.dp))

        PermissionExplainerCard(
            title = "Post Notifications",
            description = "Required to keep the Zoya Foreground service running reliably in the background without interruptions.",
            icon = Icons.Default.Notifications,
            tint = Color(0xFF00FFBD)
        )

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(36.dp))

        Button(
            onClick = {
                permissionLauncher.launch(viewModel.requiredPermissions)
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF00D2FF),
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("grant_permissions_button")
        ) {
            Text(
                text = "GRANT ACCESS",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun PermissionExplainerCard(
    title: String,
    description: String,
    icon: ImageVector,
    tint: Color
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF101C31)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tint.copy(alpha = 0.15f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = Color.LightGray,
                    lineHeight = 16.sp
                )
            }
        }
    }
}
