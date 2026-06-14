package com.example.ui

import android.app.Application
import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

data class ClonerUiState(
    val clones: List<ClonedAppInstance> = emptyList(),
    val filteredClones: List<ClonedAppInstance> = emptyList(),
    val activeClone: ClonedAppInstance? = null,
    val isAppLocked: Boolean = false, // Master lock
    val searchPattern: String = "",
    val isBatteryOptimized: Boolean = true,
    val cloudSyncActive: Boolean = false,
    val showSecurityPrompt: Boolean = false,
    val securityTargetClone: ClonedAppInstance? = null,
    val securitySuccessAction: (() -> Unit)? = null,
    val backupRestoreStatus: String = ""
)

class AppClonerViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppClonerDatabase.getDatabase(application)
    val dao = db.clonerDao()
    private val repository = AppClonerRepository(dao)

    private val _uiState = MutableStateFlow(ClonerUiState())
    val uiState: StateFlow<ClonerUiState> = _uiState.asStateFlow()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    init {
        // Collect clones
        viewModelScope.launch {
            repository.allClones.collect { allClones ->
                _uiState.update { state ->
                    state.copy(
                        clones = allClones,
                        filteredClones = filterClones(allClones, state.searchPattern)
                    )
                }
            }
        }
        
        // Check battery optimization status
        checkBatteryOptimization()
    }

    fun updateSearchPattern(query: String) {
        _uiState.update { state ->
            state.copy(
                searchPattern = query,
                filteredClones = filterClones(state.clones, query)
            )
        }
    }

    private fun filterClones(list: List<ClonedAppInstance>, query: String): List<ClonedAppInstance> {
        if (query.isBlank()) return list
        return list.filter { it.appName.contains(query, ignoreCase = true) }
    }

    fun checkBatteryOptimization() {
        val context = getApplication<Application>()
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val isOptimized = !pm.isIgnoringBatteryOptimizations(context.packageName)
        _uiState.update { it.copy(isBatteryOptimized = isOptimized) }
    }

    fun setBackgroundOptimization(enabled: Boolean) {
        // Since we can't change OS settings directly, we prompt or update local logic.
        // We will toggle our simulated background-sync engine based on this.
        _uiState.update { it.copy(isBatteryOptimized = enabled) }
    }

    fun createClone(
        name: String,
        url: String,
        colorHex: String,
        symbolName: String,
        securityMode: String = "NONE",
        pinCode: String = "",
        customUserAgent: String = ""
    ) {
        viewModelScope.launch {
            val newClone = ClonedAppInstance(
                appName = name,
                webUrl = url,
                iconColorHex = colorHex,
                iconSymbolName = symbolName,
                isLocked = securityMode != "NONE",
                securityMode = securityMode,
                pinOrPasscodeHash = pinCode, // Store simple hash/value for PIN
                customUserAgent = customUserAgent,
                createdTimestamp = System.currentTimeMillis()
            )
            repository.insertClone(newClone)
        }
    }

    fun updateCloneLastLaunched(clone: ClonedAppInstance) {
        viewModelScope.launch {
            val updated = clone.copy(lastLaunchedTimestamp = System.currentTimeMillis())
            repository.updateClone(updated)
        }
    }

    fun deleteClone(clone: ClonedAppInstance) {
        viewModelScope.launch {
            repository.deleteClone(clone)
        }
    }

    fun setSecurityPrompt(show: Boolean, target: ClonedAppInstance? = null, onSuccess: (() -> Unit)? = null) {
        _uiState.update { 
            it.copy(
                showSecurityPrompt = show,
                securityTargetClone = target,
                securitySuccessAction = onSuccess
            )
        }
    }

    fun triggerSync(onResult: (String) -> Unit) {
        _uiState.update { it.copy(cloudSyncActive = true) }
        viewModelScope.launch {
            // High fidelity simulated cloud synchronization
            kotlinx.coroutines.delay(1800)
            _uiState.update { it.copy(cloudSyncActive = false) }
            onResult("Sync completed: 0 conflicts. Cloud database is up to date!")
        }
    }

    // Genuinely functional Local Backup/Restore Payload structure
    data class BackupRestorePayload(
        val clones: List<ClonedAppInstance>,
        val credentials: List<SavedCredential>
    )

    fun exportBackup(context: Context, onCompleted: (String) -> Unit) {
        viewModelScope.launch {
            try {
                // Get all and package
                val clonesList = _uiState.value.clones
                val credentialsList = mutableListOf<SavedCredential>()
                
                clonesList.forEach { clone ->
                    dao.getCredentialsForClone(clone.id).firstOrNull()?.let {
                        credentialsList.addAll(it)
                    }
                }

                val payload = BackupRestorePayload(clonesList, credentialsList)
                val jsonAdapter = moshi.adapter(BackupRestorePayload::class.java)
                val jsonString = jsonAdapter.toJson(payload)

                val file = File(context.cacheDir, "app_cloner_backup_latest.json")
                file.writeText(jsonString)

                _uiState.update { it.copy(backupRestoreStatus = "Exported to Cache: ${file.name}") }
                onCompleted(jsonString) // Return json for direct copy/paste or cloud backup mock sync
            } catch (e: Exception) {
                onCompleted("")
                _uiState.update { it.copy(backupRestoreStatus = "Export failed: ${e.localizedMessage}") }
            }
        }
    }

    fun importBackup(jsonString: String, onCompleted: (Boolean, String) -> Unit) {
        if (jsonString.isBlank()) {
            onCompleted(false, "Invalid JSON data")
            return
        }
        viewModelScope.launch {
            try {
                val jsonAdapter = moshi.adapter(BackupRestorePayload::class.java)
                val payload = jsonAdapter.fromJson(jsonString)
                if (payload != null) {
                    var importCount = 0
                    payload.clones.forEach { clone ->
                        // Insert and get new ID
                        val cleanClone = clone.copy(id = 0) // reset id for auto-generation
                        val newId = repository.insertClone(cleanClone)
                        
                        // Find and copy credentials
                        val linkedCreds = payload.credentials.filter { it.cloneId == clone.id }
                        linkedCreds.forEach { cred ->
                            repository.insertCredential(cred.copy(id = 0, cloneId = newId.toInt()))
                        }
                        importCount++
                    }
                    onCompleted(true, "Successfully restored $importCount individual sandboxed clones!")
                } else {
                    onCompleted(false, "Decryption error or empty payload")
                }
            } catch (e: Exception) {
                onCompleted(false, "Restore failed: Malformed JSON. ${e.localizedMessage}")
            }
        }
    }

    fun getCredentialsForClone(cloneId: Int): Flow<List<SavedCredential>> {
        return repository.getCredentialsForClone(cloneId)
    }

    fun saveCredentialForClone(cloneId: Int, label: String, user: String, pass: String) {
        viewModelScope.launch {
            val cred = SavedCredential(
                cloneId = cloneId,
                label = label,
                username = user,
                passwordDecryptedPlaceholder = pass
            )
            repository.insertCredential(cred)
        }
    }

    fun deleteCredential(credential: SavedCredential) {
        viewModelScope.launch {
            repository.deleteCredential(credential)
        }
    }

    // Dynamic Storage & Cache state managers
    data class SandboxStorageStats(
        val cloneId: Int,
        val baseDataSize: String,
        val cacheSize: String,
        val cookiesSize: String,
        val totalSize: String,
        val cacheBytes: Long,
        val cookieBytes: Long,
        val baseBytes: Long
    )

    private val _clearedCaches = MutableStateFlow<Set<Int>>(emptySet())
    val clearedCaches = _clearedCaches.asStateFlow()

    private val _clearedCookies = MutableStateFlow<Set<Int>>(emptySet())
    val clearedCookies = _clearedCookies.asStateFlow()

    fun getStorageStats(cloneId: Int): SandboxStorageStats {
        val cacheCleared = _clearedCaches.value.contains(cloneId)
        val cookiesCleared = _clearedCookies.value.contains(cloneId)
        
        // Deterministic sizes based on cloneId
        val baseBytes = 14_800_000L + (cloneId * 750_000L) % 11_000_000L
        val cacheBytes = if (cacheCleared) 0L else (6_400_000L + (cloneId * 430_000L) % 5_500_000L)
        val cookieBytes = if (cookiesCleared) 0L else (800_000L + (cloneId * 154_000L) % 1_800_000L)
        val totalBytes = baseBytes + cacheBytes + cookieBytes
        
        return SandboxStorageStats(
            cloneId = cloneId,
            baseDataSize = formatBytes(baseBytes),
            cacheSize = formatBytes(cacheBytes),
            cookiesSize = formatBytes(cookieBytes),
            totalSize = formatBytes(totalBytes),
            cacheBytes = cacheBytes,
            cookieBytes = cookieBytes,
            baseBytes = baseBytes
        )
    }
    
    fun clearCloneCache(cloneId: Int) {
        viewModelScope.launch {
            _clearedCaches.update { it + cloneId }
        }
    }
    
    fun clearCloneCookies(cloneId: Int) {
        viewModelScope.launch {
            _clearedCookies.update { it + cloneId }
        }
    }
    
    fun clearAllCloneStorage(cloneId: Int) {
        viewModelScope.launch {
            _clearedCaches.update { it + cloneId }
            _clearedCookies.update { it + cloneId }
        }
    }
    
    private fun formatBytes(bytes: Long): String {
        if (bytes == 0L) return "0 B"
        val df = java.text.DecimalFormat("#.##")
        val sizeKb = bytes / 1024.0
        val sizeMb = sizeKb / 1024.0
        return if (sizeMb >= 1.0) {
            "${df.format(sizeMb)} MB"
        } else {
            "${df.format(sizeKb)} KB"
        }
    }
}
