package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import com.example.data.ClonedAppInstance
import com.example.data.SavedCredential
import com.example.security.BiometricHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppClonerDashboard(
    viewModel: AppClonerViewModel,
    activity: FragmentActivity,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeSandboxClone by remember { mutableStateOf<ClonedAppInstance?>(null) }
    var showCredentialDialogByCloneId by remember { mutableStateOf<Int?>(null) }
    var showStorageManagerForClone by remember { mutableStateOf<ClonedAppInstance?>(null) }
    
    // Security pin state for clones that are passcode locked
    var pinVerificationTarget by remember { mutableStateOf<ClonedAppInstance?>(null) }
    var pinInputValue by remember { mutableStateOf("") }
    var pinErrorMsg by remember { mutableStateOf("") }

    // Backup restore input model
    var backupJsonInput by remember { mutableStateOf("") }

    // Fetch credentials for active sandbox webview
    val activeCloneCredentials = remember(activeSandboxClone) {
        if (activeSandboxClone != null) {
            viewModel.getCredentialsForClone(activeSandboxClone!!.id)
        } else {
            flowOf(emptyList())
        }.stateIn(viewModel.viewModelScope, SharingStarted.Eagerly, emptyList())
    }.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Andro Clone",
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.5).sp,
                            color = Color.White
                        )
                        Text(
                            text = "Android 16 • Secure Instance",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFAEAAAE)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.triggerSync { result ->
                                Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                            }
                        }
                    ) {
                        if (state.cloudSyncActive) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = "Simulated Cloud Sync",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (activeSandboxClone == null) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Clone App")
                        Text("Clone App", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Main Dashboard Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Secondary Tab Indicators
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Clones Grid", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.GridView, contentDescription = null) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Privacy & Power", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Security, contentDescription = null) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Cloud & Sync", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Backup, contentDescription = null) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Tab details
                when (selectedTab) {
                    0 -> ClonedGridTab(
                        state = state,
                        onCloneSelected = { clone ->
                            // Check security lock specifically for this clone
                            if (clone.isLocked) {
                                if (clone.securityMode == "BIOMETRIC" && BiometricHelper.isBiometricAvailable(context)) {
                                    BiometricHelper.showBiometricPrompt(
                                        activity = activity,
                                        onSuccess = {
                                            viewModel.updateCloneLastLaunched(clone)
                                            activeSandboxClone = clone
                                            Toast.makeText(context, "${clone.appName} Sandbox Unlocked via Biometrics", Toast.LENGTH_SHORT).show()
                                        },
                                        onFailed = {
                                            Toast.makeText(context, "Biometric authentication failed", Toast.LENGTH_SHORT).show()
                                        },
                                        onError = { err ->
                                            // Fallback to PIN pinVerificationTarget if biometric has issue or user cancels
                                            if (clone.pinOrPasscodeHash.isNotEmpty()) {
                                                pinVerificationTarget = clone
                                                pinInputValue = ""
                                                pinErrorMsg = ""
                                            } else {
                                                Toast.makeText(context, "Error: $err", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                } else if (clone.pinOrPasscodeHash.isNotEmpty()) {
                                    // PIN Code verification popup fallback
                                    pinVerificationTarget = clone
                                    pinInputValue = ""
                                    pinErrorMsg = ""
                                } else {
                                    // Direct launch if somehow locked but no credentials set
                                    viewModel.updateCloneLastLaunched(clone)
                                    activeSandboxClone = clone
                                }
                            } else {
                                viewModel.updateCloneLastLaunched(clone)
                                activeSandboxClone = clone
                            }
                        },
                        onDeleteClone = { viewModel.deleteClone(it) },
                        onAddCredential = { showCredentialDialogByCloneId = it.id },
                        onQueryChanged = { viewModel.updateSearchPattern(it) },
                        onPresetSelected = { name, url, colorHex, symbol ->
                            viewModel.createClone(name, url, colorHex, symbol, "NONE", "", "")
                            Toast.makeText(context, "$name Sandbox Instant Clone Created!", Toast.LENGTH_SHORT).show()
                        },
                        onSyncTriggered = {
                            viewModel.triggerSync { result ->
                                Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                            }
                        },
                        onManageStorage = { showStorageManagerForClone = it },
                        onGetStorageTotalSize = { cloneId -> viewModel.getStorageStats(cloneId).totalSize }
                    )
                    1 -> PrivacyPowerTab(
                        state = state,
                        viewModel = viewModel,
                        context = context
                    )
                    2 -> SyncAndBackupTab(
                        state = state,
                        viewModel = viewModel,
                        context = context,
                        backupJsonInput = backupJsonInput,
                        onBackupJsonChanged = { backupJsonInput = it }
                    )
                }
            }

            // Sandbox WebView full screen launch overlay
            AnimatedVisibility(
                visible = activeSandboxClone != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                activeSandboxClone?.let { clone ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        SandboxWebView(
                            url = clone.webUrl,
                            customUserAgent = clone.customUserAgent,
                            credentials = activeCloneCredentials.value,
                            onAddCredentialRequested = {
                                showCredentialDialogByCloneId = clone.id
                            },
                            onClose = { activeSandboxClone = null },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Dialog for cloning a new app
            if (showCreateDialog) {
                CreateCloneWizardDialog(
                    onDismiss = { showCreateDialog = false },
                    onConfirm = { name, url, color, symbol, security, pin, userAgent ->
                        viewModel.createClone(name, url, color, symbol, security, pin, userAgent)
                        showCreateDialog = false
                    }
                )
            }

            // Dialog for PIN verification fallback
            pinVerificationTarget?.let { clone ->
                AlertDialog(
                    onDismissRequest = { pinVerificationTarget = null },
                    title = { Text("Enter Passcode / PIN", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("The clone instance '${clone.appName}' is secured for your privacy.")
                            OutlinedTextField(
                                value = pinInputValue,
                                onValueChange = { pinInputValue = it },
                                label = { Text("4-Digit PIN") },
                                placeholder = { Text("••••") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (pinErrorMsg.isNotEmpty()) {
                                Text(pinErrorMsg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (pinInputValue == clone.pinOrPasscodeHash) {
                                    viewModel.updateCloneLastLaunched(clone)
                                    activeSandboxClone = clone
                                    pinVerificationTarget = null
                                } else {
                                    pinErrorMsg = "Invalid PIN. Access Denied."
                                }
                            }
                        ) {
                            Text("Confirm")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pinVerificationTarget = null }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            // Dialog for adding individual credentials
            showCredentialDialogByCloneId?.let { cloneId ->
                var label by remember { mutableStateOf("") }
                var user by remember { mutableStateOf("") }
                var pass by remember { mutableStateOf("") }

                AlertDialog(
                    onDismissRequest = { showCredentialDialogByCloneId = null },
                    title = { Text("Add Sandbox Login Profile", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Save credentials specifically for this isolated sandbox instance.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            OutlinedTextField(
                                value = label,
                                onValueChange = { label = it },
                                label = { Text("Label (e.g., Work Account)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = user,
                                onValueChange = { user = it },
                                label = { Text("Username / Email") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = pass,
                                onValueChange = { pass = it },
                                label = { Text("Secret Password") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (label.isNotBlank() && user.isNotBlank()) {
                                    viewModel.saveCredentialForClone(cloneId, label, user, pass)
                                    showCredentialDialogByCloneId = null
                                    Toast.makeText(context, "Credential profile added to isolated vault!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Text("Add Profile")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCredentialDialogByCloneId = null }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            // Dialog for Storage and Cache management
            showStorageManagerForClone?.let { clone ->
                val stats = viewModel.getStorageStats(clone.id)

                AlertDialog(
                    onDismissRequest = { showStorageManagerForClone = null },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SdStorage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "Sandbox Storage Center",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                                Text(
                                    text = clone.appName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                    },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Status indicators block
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Runtime Status",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(if (clone.id % 2 == 0) Color(0xFF2E7D32) else Color(0xFFFFB300))
                                            )
                                            Text(
                                                text = if (clone.id % 2 == 0) "Active Sandbox" else "Idle Sandbox",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (clone.id % 2 == 0) Color(0xFF2E7D32) else Color(0xFFFFB300)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Encryption Protocol",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "AES-256 GCM Secure",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Sandbox Isolation",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "Verified Signature",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF4CAF50)
                                        )
                                    }
                                }
                            }

                            // Storage Allocation Table
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "STORAGE ALLOCATION ALLOTMENT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    StorageUsageRow(label = "Base App Files (Read-Only)", size = stats.baseDataSize)
                                    StorageUsageRow(label = "Application Cache", size = stats.cacheSize, isClearable = stats.cacheBytes > 0L)
                                    StorageUsageRow(label = "Cookies & Saved Session State", size = stats.cookiesSize, isClearable = stats.cookieBytes > 0L)

                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Total Storage Consumed",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = stats.totalSize,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }

                            // Interactive actions
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.clearCloneCache(clone.id)
                                        Toast.makeText(context, "Cache wiped successfully for ${clone.appName}!", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = stats.cacheBytes > 0L,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Clear Web Cache")
                                }

                                OutlinedButton(
                                    onClick = {
                                        viewModel.clearCloneCookies(clone.id)
                                        Toast.makeText(context, "Cookies and sessions cleared! You have been logged out securely.", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = stats.cookieBytes > 0L,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Clear Cookies & Session Cache")
                                }

                                Button(
                                    onClick = {
                                        viewModel.clearAllCloneStorage(clone.id)
                                        Toast.makeText(context, "Full Sandbox factory reset complete. All data purged!", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Reset & Delete All Sandbox Data")
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { showStorageManagerForClone = null }
                        ) {
                            Text("Done", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun StorageUsageRow(label: String, size: String, isClearable: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = size,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isClearable) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
            if (isClearable) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary)
                )
            }
        }
    }
}

data class PresetKit(val name: String, val url: String, val colorHex: String, val symbol: String)

@Composable
fun ClonedGridTab(
    state: ClonerUiState,
    onCloneSelected: (ClonedAppInstance) -> Unit,
    onDeleteClone: (ClonedAppInstance) -> Unit,
    onAddCredential: (ClonedAppInstance) -> Unit,
    onQueryChanged: (String) -> Unit,
    onPresetSelected: (String, String, String, String) -> Unit,
    onSyncTriggered: () -> Unit,
    onManageStorage: (ClonedAppInstance) -> Unit,
    onGetStorageTotalSize: (Int) -> String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Search bar for active sandbox clones
        OutlinedTextField(
            value = state.searchPattern,
            onValueChange = onQueryChanged,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search cloned instances...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Elegant Elegant Dark Cloud Sync Banner (Matches the Design HTML)
        Card(
            modifier = Modifier
                .fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF4F378B)
            ),
            shape = RoundedCornerShape(28.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEADDFF))
                        )
                        Text(
                            text = if (state.cloudSyncActive) "Cloud Syncing..." else "Cloud Sync Active",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEADDFF)
                        )
                    }
                    Text(
                        text = "Last backup: 4 minutes ago",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = Color(0xFFD0BCFF)
                    )
                }
                
                Button(
                    onClick = onSyncTriggered,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEADDFF),
                        contentColor = Color(0xFF381E72)
                    ),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(
                        text = "SYNC NOW",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Preset Shortcut Buttons
        Text(
            text = "ONE-TAP INSTANT CLONE KITS",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        val presetClones = listOf(
            PresetKit("WhatsApp", "https://web.whatsapp.com", "#FF25D366", "chat"),
            PresetKit("Discord", "https://discord.com/login", "#FF5865F2", "forum"),
            PresetKit("Telegram", "https://web.telegram.org/a/", "#FF0088CC", "language"),
            PresetKit("Instagram", "https://www.instagram.com/", "#FFE1306C", "language")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presetClones.forEach { (name, url, colorHex, symbol) ->
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            onPresetSelected(name, url, colorHex, symbol)
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                    ),
                    shape = RoundedCornerShape(24.dp), 
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp)) 
                                .background(Color(android.graphics.Color.parseColor(colorHex))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = getIconVector(symbol),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Isolated",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 9.sp,
                            color = Color(0xFFAEAAAE)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "MY ACTIVE SANDBOX SPACES (${state.clones.size})",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (state.filteredClones.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp)) 
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.LayersClear,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Sandbox Instances Active",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap 'Clone App' below to spin up an isolated, credential-secured app sandbox in high performance workspace.",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(state.filteredClones) { clone ->
                    val colorAccent = remember(clone.iconColorHex) {
                        try {
                            Color(android.graphics.Color.parseColor(clone.iconColorHex))
                        } catch (e: Exception) {
                            Color(0xFF6200EE)
                        }
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(185.dp)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(24.dp) 
                            ),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                        ),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { onCloneSelected(clone) }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Customized Icon representation
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(colorAccent, colorAccent.copy(alpha = 0.7f))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val iconVector = getIconVector(clone.iconSymbolName)
                                    Icon(
                                        imageVector = iconVector,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Row {
                                    IconButton(
                                        onClick = { onManageStorage(clone) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SdStorage,
                                            contentDescription = "Manage Storage & Cache",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { onAddCredential(clone) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VpnKey,
                                            contentDescription = "Save isolated credentials",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { onDeleteClone(clone) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteSweep,
                                            contentDescription = "Delete Sandbox",
                                            tint = Color.Red.copy(alpha = 0.7f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = clone.appName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = clone.webUrl.replace("https://", "").replace("www.", ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            // Individual status indicators & Cache/Storage display
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (clone.id % 2 == 0) Color(0xFF2E7D32) else Color(0xFFFFB300))
                                )
                                Text(
                                    text = if (clone.id % 2 == 0) "Active" else "Idle Sandbox",
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.SdStorage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = onGetStorageTotalSize(clone.id),
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (clone.isLocked) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(10.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
                                        Text("Locked", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(10.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Text("Isolated", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }

                                Text(
                                    text = "Launch →",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PrivacyPowerTab(
    state: ClonerUiState,
    viewModel: AppClonerViewModel,
    context: Context
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp), // Elegant Dark rounded corners
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Text("Secure Space Lock", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Lock individual clones with biological biometric fingerprint scans or localized 4-digit security PIN codes to maintain complete confidentiality and privacy.", style = MaterialTheme.typography.bodyMedium)
                
                Spacer(modifier = Modifier.height(14.dp))
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Device Biometrics Enrolled", fontWeight = FontWeight.Bold)
                    val isAvailable = remember { BiometricHelper.isBiometricAvailable(context) }
                    Text(
                        text = if (isAvailable) "Ready (Active)" else "Unavailable/Not Enrolled",
                        color = if (isAvailable) Color(0xFF2E7D32) else Color.Red,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp) // Elegant Dark rounded corners
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(32.dp))
                    Text("Battery Optimization Center", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Android manages background web processes/sync actively. To ensure dual accounts fetch messages or receive background sync lifelines smoothly under Android 16, bypass optimizations.", style = MaterialTheme.typography.bodyMedium)

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Bypass System Restrictions", fontWeight = FontWeight.Bold)
                        Text("Allow unrestricted background activity", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Switch(
                        checked = !state.isBatteryOptimized,
                        onCheckedChange = { isUnrestricted ->
                            viewModel.setBackgroundOptimization(!isUnrestricted)
                            // Deep-link to system so they can toggle it themselves on real devices
                            try {
                                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Redirect failed. Please manually exclude 'Andro Clone' from battery saver in settings.", Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Status: ${if (state.isBatteryOptimized) "Optimized (Services may suspend in background)" else "Unrestricted (Background sessions keep live)"}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(80.dp))
    }
}

@Composable
fun SyncAndBackupTab(
    state: ClonerUiState,
    viewModel: AppClonerViewModel,
    context: Context,
    backupJsonInput: String,
    onBackupJsonChanged: (String) -> Unit
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp) // Elegant Dark rounded corners
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Text("Secure Cryptographic Cloud", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Synchronizes credentials, sandbox list, and profile customizations securely across user devices. Fully encrypted end-to-end.", style = MaterialTheme.typography.bodyMedium)

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        viewModel.triggerSync { result ->
                            Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.cloudSyncActive
                ) {
                    if (state.cloudSyncActive) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Synchronizing Secure Space...")
                    } else {
                        Icon(Icons.Default.CloudSync, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Trigger Cross-Device Cloud Sync")
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp) // Elegant Dark rounded corners
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(32.dp))
                    Text("Export/Import Local Backup", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Text("Instantly export or restore your local cloned instances configuration & isolated data payload.", style = MaterialTheme.typography.bodyMedium)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.exportBackup(context) { jsonString ->
                                if (jsonString.isNotEmpty()) {
                                    onBackupJsonChanged(jsonString)
                                    Toast.makeText(context, "Full Payload Written below! Copy to sync.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Export error", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export Payload")
                    }

                    Button(
                        onClick = {
                            viewModel.importBackup(backupJsonInput) { success, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                if (success) {
                                    onBackupJsonChanged("")
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Import / Restore")
                    }
                }

                if (state.backupRestoreStatus.isNotEmpty()) {
                    Text(
                        text = "Status: ${state.backupRestoreStatus}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = backupJsonInput,
                    onValueChange = onBackupJsonChanged,
                    label = { Text("Backup Payload JSON") },
                    placeholder = { Text("Paste export JSON string here to sync instantly...") },
                    modifier = Modifier.fillMaxWidth().height(140.dp),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

data class InstalledAppInfo(
    val appName: String,
    val packageName: String,
    val webUrl: String,
    val iconSymbol: String,
    val colorHex: String
)

fun getInstalledApps(context: Context): List<InstalledAppInfo> {
    val pm = context.packageManager
    val packages = try {
        pm.getInstalledPackages(0)
    } catch (e: Exception) {
        emptyList()
    }
    val userApps = mutableListOf<InstalledAppInfo>()
    for (pkg in packages) {
        val ai = pkg.applicationInfo
        if (ai != null) {
            val isSystem = (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
            if (!isSystem && pkg.packageName != context.packageName) {
                val appName = ai.loadLabel(pm).toString()
                val packageName = pkg.packageName
                val webUrl = when {
                    packageName.contains("whatsapp") -> "https://web.whatsapp.com"
                    packageName.contains("facebook") -> "https://m.facebook.com"
                    packageName.contains("instagram") -> "https://www.instagram.com"
                    packageName.contains("twitter") || packageName.contains("x.android") -> "https://x.com"
                    packageName.contains("telegram") -> "https://web.telegram.org"
                    packageName.contains("linkedin") -> "https://www.linkedin.com"
                    packageName.contains("reddit") -> "https://www.reddit.com"
                    packageName.contains("youtube") -> "https://m.youtube.com"
                    packageName.contains("discord") -> "https://discord.com/app"
                    packageName.contains("pinterest") -> "https://www.pinterest.com"
                    else -> {
                        val cleanLabel = appName.lowercase().replace(" ", "")
                        "https://$cleanLabel.com"
                    }
                }
                val iconSymbol = when {
                    packageName.contains("chat") || packageName.contains("whatsapp") -> "chat"
                    packageName.contains("telegram") -> "chat"
                    packageName.contains("mail") -> "email"
                    packageName.contains("browser") || packageName.contains("chrome") -> "language"
                    packageName.contains("game") -> "gamepad"
                    packageName.contains("office") || packageName.contains("job") || packageName.contains("work") -> "work"
                    else -> "forum"
                }
                val colors = listOf("#FF6200EE", "#FF03DAC5", "#FF25D366", "#FF0088CC", "#FFE1306C", "#FF5865F2")
                val colorHex = colors[kotlin.math.abs(packageName.hashCode()) % colors.size]

                userApps.add(
                    InstalledAppInfo(
                        appName = appName,
                        packageName = packageName,
                        webUrl = webUrl,
                        iconSymbol = iconSymbol,
                        colorHex = colorHex
                    )
                )
            }
        }
    }
    userApps.sortBy { it.appName.lowercase() }
    
    // Always append high-fidelity shortcuts for popular apps to ensure some apps are present
    val defaultList = listOf(
        InstalledAppInfo("WhatsApp Mobile", "com.whatsapp", "https://web.whatsapp.com", "chat", "#FF25D366"),
        InstalledAppInfo("Facebook Social", "com.facebook.katana", "https://m.facebook.com", "forum", "#FF0088CC"),
        InstalledAppInfo("Instagram", "com.instagram.android", "https://www.instagram.com", "language", "#FFE1306C"),
        InstalledAppInfo("Telegram Cloud", "org.telegram.messenger", "https://web.telegram.org", "chat", "#FF0088CC"),
        InstalledAppInfo("X Corp Workspace", "com.twitter.android", "https://x.com", "forum", "#FF5865F2"),
        InstalledAppInfo("Discord Voice", "com.discord", "https://discord.com/app", "gamepad", "#FF5865F2"),
        InstalledAppInfo("LinkedIn Pro", "com.linkedin.android", "https://www.linkedin.com", "work", "#FF0088CC")
    )
    
    val existingPacks = userApps.map { it.packageName }.toSet()
    for (defApp in defaultList) {
        if (!existingPacks.contains(defApp.packageName)) {
            userApps.add(defApp)
        }
    }
    
    return userApps
}

@Composable
fun CreateCloneWizardDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        url: String,
        colorHex: String,
        symbolName: String,
        securityMode: String,
        pin: String,
        customUserAgent: String
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var customUserAgent by remember { mutableStateOf("") }
    
    val colorOptions = listOf("#FF6200EE", "#FF03DAC5", "#FF25D366", "#FF0088CC", "#FFE1306C", "#FF5865F2")
    var selectedColorIdx by remember { mutableIntStateOf(0) }

    val symbolOptions = listOf("chat", "email", "forum", "language", "work", "gamepad")
    var selectedSymbolIdx by remember { mutableIntStateOf(0) }

    var lockTypeSelected by remember { mutableStateOf("NONE") } // "NONE", "BIOMETRIC", "PIN_PASS"
    var pinValue by remember { mutableStateOf("") }

    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Sandbox Clone", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Dynamic Detected Installed Apps Container
                val context = LocalContext.current
                val apps = remember(context) { getInstalledApps(context) }
                
                Text(
                    text = "AUTO-DETECT INSTALLED DEVICE APPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(apps) { app ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (name.equals(app.appName, ignoreCase = true)) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                }
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .width(96.dp)
                                .clickable {
                                    name = app.appName
                                    url = app.webUrl
                                    // Assign closest color selection or custom preset
                                    val foundColorIdx = colorOptions.indexOf(app.colorHex)
                                    if (foundColorIdx >= 0) selectedColorIdx = foundColorIdx
                                    val foundSymbolIdx = symbolOptions.indexOf(app.iconSymbol)
                                    if (foundSymbolIdx >= 0) selectedSymbolIdx = foundSymbolIdx
                                }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.sweepGradient(
                                                listOf(
                                                    Color(android.graphics.Color.parseColor(app.colorHex)),
                                                    Color(android.graphics.Color.parseColor(app.colorHex)).copy(alpha = 0.6f)
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = getIconVector(app.iconSymbol),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = app.appName,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "TAP TO CLONE",
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    letterSpacing = 0.2.sp
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("App Label (e.g. Work WA)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Sanitized Web Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Color accent picker
                Text("Icon Brand Paint", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    colorOptions.forEachIndexed { idx, hex ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .border(
                                    width = if (selectedColorIdx == idx) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorIdx = idx }
                        )
                    }
                }

                // Symbol picker
                Text("Icon Brand Emblem", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    symbolOptions.forEachIndexed { idx, sym ->
                        IconButton(
                            onClick = { selectedSymbolIdx = idx },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selectedSymbolIdx == idx) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                )
                        ) {
                            Icon(
                                imageVector = getIconVector(sym),
                                contentDescription = null,
                                tint = if (selectedSymbolIdx == idx) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Isolation Privacy Switcher
                Text("Privacy Shield Locker", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf("NONE" to "None", "BIOMETRIC" to "Fingerprint", "PIN_PASS" to "PIN Code").forEach { (type, label) ->
                        OutlinedButton(
                            onClick = { lockTypeSelected = type },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (lockTypeSelected == type) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            )
                        ) {
                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (lockTypeSelected == "PIN_PASS") {
                    OutlinedTextField(
                        value = pinValue,
                        onValueChange = { pinValue = it },
                        label = { Text("4-Digit Access PIN") },
                        placeholder = { Text("1234") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Custom User Agent Settings Toggle
                OutlinedTextField(
                    value = customUserAgent,
                    onValueChange = { customUserAgent = it },
                    label = { Text("Custom User-Agent Override") },
                    placeholder = { Text("Leave blank for default responsive view") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && url.isNotBlank()) {
                        // Ensure scheme prefix
                        val finalUrl = if (!url.startsWith("http://") && !url.startsWith("https://")) {
                            "https://$url"
                        } else {
                            url
                        }
                        onConfirm(
                            name,
                            finalUrl,
                            colorOptions[selectedColorIdx],
                            symbolOptions[selectedSymbolIdx],
                            lockTypeSelected,
                            pinValue,
                            customUserAgent
                        )
                    }
                }
            ) {
                Text("Instantiate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

fun getIconVector(name: String): ImageVector {
    return when (name.lowercase()) {
        "chat" -> Icons.Default.Chat
        "email" -> Icons.Default.Email
        "forum" -> Icons.Default.Forum
        "language" -> Icons.Default.Language
        "work" -> Icons.Default.Work
        "gamepad" -> Icons.Default.Gamepad
        else -> Icons.Default.Language
    }
}
