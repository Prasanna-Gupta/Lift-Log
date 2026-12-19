package com.asur.gymapp.profile

import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.Spacing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.AccentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Health Connect", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    when (state) {
                        HealthConnectState.CHECKING -> "Checking..."
                        HealthConnectState.NOT_INSTALLED -> "Not installed"
                        HealthConnectState.NOT_CONNECTED -> syncMessage ?: "Tap to connect"
                        HealthConnectState.CONNECTED -> syncMessage ?: "Syncs steps and cardio when you open the app. Tap Connected to sync now."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (syncing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(Spacing.sm))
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
                HealthConnectState.CONNECTED -> {
                    Text(
                        "Connected",
                        style = MaterialTheme.typography.labelMedium,
                        color = AppColors.OnAccentContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .clickable(enabled = !syncing) {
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
                            .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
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
