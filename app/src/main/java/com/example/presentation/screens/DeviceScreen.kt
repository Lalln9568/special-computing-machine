package com.example.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.DeviceEntity
import com.example.presentation.ZoyaViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeviceScreen(
    viewModel: ZoyaViewModel,
    modifier: Modifier = Modifier
) {
    val pairedDevices by viewModel.pairedDevices.collectAsState()
    var showPairDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF030915), Color(0xFF060E21))
                )
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Screen Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PAIRED COMPUTERS",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = 1.5.sp
            )

            IconButton(
                onClick = { showPairDialog = true },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color(0xFF101C31),
                    contentColor = Color(0xFF00D2FF)
                ),
                modifier = Modifier.testTag("add_device_button")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Computer")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (pairedDevices.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Computer,
                        contentDescription = "Computer placeholder",
                        tint = Color.Gray,
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No Computers Paired",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Pair Zoya Desktop Agent on your Laptop to start executing cross-device commands.",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(pairedDevices) { device ->
                    DeviceCard(
                        device = device,
                        onDelete = { viewModel.removeLaptop(device) },
                        onSetMain = { viewModel.setMainLaptop(device) }
                    )
                }
            }
        }

        // --- PAIR DIALOG ---
        if (showPairDialog) {
            PairLaptopDialog(
                onDismiss = { showPairDialog = false },
                onPair = { name, ip, portStr, code ->
                    val port = portStr.toIntOrNull() ?: 8080
                    viewModel.pairNewLaptop(name, ip, port, code)
                    showPairDialog = false
                }
            )
        }
    }
}

@Composable
fun DeviceCard(
    device: DeviceEntity,
    onDelete: () -> Unit,
    onSetMain: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("HH:mm:ss, d MMM", Locale.getDefault()) }
    val lastSeenStr = formatter.format(Date(device.lastSeen))

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF101C31)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Laptop,
                        contentDescription = "Laptop icon",
                        tint = if (device.networkStatus == "Online") Color(0xFF00FFBD) else Color.Gray,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = device.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            if (device.isMain) {
                                Spacer(modifier = Modifier.width(8.dp))
                                SuggestChip(
                                    label = "PRIMARY",
                                    color = Color(0xFF00D2FF)
                                )
                            }
                        }
                        Text(
                            text = "${device.ipAddress}:${device.port}",
                            fontSize = 12.sp,
                            color = Color.LightGray
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    colors = IconButtonDefaults.iconButtonColors(contentColor = Color.Red),
                    modifier = Modifier.testTag("delete_device_button")
                ) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Unpair")
                }
            }

            Divider(color = Color.DarkGray, modifier = Modifier.padding(vertical = 12.dp))

            // Details info row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "OS PROFILE", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                    Text(text = device.osName, fontSize = 12.sp, color = Color.White)
                }
                Column {
                    Text(text = "BATTERY", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                    Text(text = if (device.battery != -1) "${device.battery}%" else "100%", fontSize = 12.sp, color = Color.White)
                }
                Column {
                    Text(text = "STATUS", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                    Text(
                        text = device.networkStatus,
                        fontSize = 12.sp,
                        color = if (device.networkStatus == "Online") Color(0xFF00FFBD) else Color.Gray,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Last seen: $lastSeenStr",
                    fontSize = 11.sp,
                    color = Color.Gray
                )

                if (!device.isMain) {
                    TextButton(onClick = onSetMain) {
                        Text("Set as Primary", color = Color(0xFF00FFBD), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SuggestChip(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.15f),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun PairLaptopDialog(
    onDismiss: () -> Unit,
    onPair: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var ip by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("8080") }
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add Computer",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color.White
            )
        },
        containerColor = Color(0xFF101C31),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Run Zoya Desktop Agent on your Laptop to get the pairing code and IP address.",
                    fontSize = 12.sp,
                    color = Color.LightGray
                )
                
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Computer Name (e.g. My MacBook)") },
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00D2FF),
                        unfocusedBorderColor = Color.DarkGray
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("dialog_device_name_input")
                )

                OutlinedTextField(
                    value = ip,
                    onValueChange = { ip = it },
                    label = { Text("IP Address (e.g. 192.168.1.15)") },
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00D2FF),
                        unfocusedBorderColor = Color.DarkGray
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("dialog_device_ip_input")
                )

                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it },
                    label = { Text("Port (Default 8080)") },
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00D2FF),
                        unfocusedBorderColor = Color.DarkGray
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("dialog_device_port_input")
                )

                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Pairing Security Code") },
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00D2FF),
                        unfocusedBorderColor = Color.DarkGray
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("dialog_device_code_input")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.LightGray)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotEmpty() && ip.isNotEmpty() && code.isNotEmpty()) {
                        onPair(name, ip, port, code)
                    }
                },
                enabled = name.isNotEmpty() && ip.isNotEmpty() && code.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00D2FF),
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("dialog_pair_confirm_button")
            ) {
                Text("Verify & Pair")
            }
        }
    )
}
