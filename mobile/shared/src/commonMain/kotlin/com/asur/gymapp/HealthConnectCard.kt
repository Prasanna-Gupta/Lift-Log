package com.asur.gymapp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color

private enum class HealthConnectState { CHECKING, NOT_INSTALLED, NOT_CONNECTED, CONNECTED }

@Composable
fun HealthConnectCard() {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(HealthConnectState.CHECKING) }
    var syncing by remember { mutableStateOf(false) }
    var syncMessage by remember { mutableStateOf<String?>(null) }

    suspend fun refreshState() {
        state = when {
            !isHealthConnectAvailable() -> HealthConnectState.NOT_INSTALLED
            hasHealthConnectPermissions() -> HealthConnectState.CONNECTED
            else -> HealthConnectState.NOT_CONNECTED
        }
    }

    LaunchedEffect(Unit) { refreshState() }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(AppColors.AccentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (state == HealthConnectState.CONNECTED) Icons.Filled.Check else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Health Connect", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Text(
                    when (state) {
                        HealthConnectState.CHECKING -> "Checking..."
                        HealthConnectState.NOT_INSTALLED -> "Not installed"
                        HealthConnectState.NOT_CONNECTED -> syncMessage ?: "Tap to connect"
                        HealthConnectState.CONNECTED -> syncMessage ?: "Connected — syncs on app open"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (syncing) MaterialTheme.colorScheme.primary else AppColors.TextTertiary
                )
            }
            when (state) {
                HealthConnectState.CHECKING -> {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                }
                HealthConnectState.NOT_INSTALLED -> {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { scope.launch { openHealthConnectInstallPage() } }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text("Install", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
                HealthConnectState.NOT_CONNECTED -> {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable {
                                scope.launch {
                                    val granted = requestHealthConnectPermissions()
                                    if (granted) {
                                        state = HealthConnectState.CONNECTED
                                        syncing = true
                                        syncMessage = "Syncing..."
                                        try {
                                            syncHealthConnectData()
                                            syncMessage = "Synced just now"
                                        } catch (e: Exception) {
                                            syncMessage = "Sync failed"
                                        } finally {
                                            syncing = false
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text("Connect", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = AppColors.OnAccent)
                    }
                }
                HealthConnectState.CONNECTED -> {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp).clickable(enabled = !syncing) {
                            scope.launch {
                                syncing = true
                                syncMessage = "Syncing..."
                                try {
                                    syncHealthConnectData()
                                    syncMessage = "Synced just now"
                                } catch (e: Exception) {
                                    syncMessage = "Sync failed"
                                } finally {
                                    syncing = false
                                }
                            }
                        }
                    )
                }
                HealthConnectState.NOT_CONNECTED -> {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable {
                                scope.launch {
                                    val granted = requestHealthConnectPermissions()
                                    if (granted) {
                                        state = HealthConnectState.CONNECTED
                                        syncing = true
                                        syncMessage = "Syncing..."
                                        try {
                                            syncHealthConnectData()
                                            syncMessage = "Synced just now"
                                        } catch (e: Exception) {
                                            syncMessage = "Sync failed"
                                        } finally {
                                            syncing = false
                                        }
                                    } else {
                                        syncMessage = "Permission denied — enable in Health Connect settings"
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text("Connect", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = AppColors.OnAccent)
                    }
                }
            }
        }
    }
}