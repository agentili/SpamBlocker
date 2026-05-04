package com.example.spamblocker

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import android.app.role.RoleManager
import android.content.Context
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import android.provider.CallLog
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.activity.compose.setContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.spamblocker.data.AppDatabase
import com.example.spamblocker.data.BlacklistRule
import com.example.spamblocker.data.BlockAction
import com.example.spamblocker.data.MatchType
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

sealed class Screen {
    object Main : Screen()
    object Settings : Screen()
    object Info : Screen()
}

class MainActivity : ComponentActivity() {

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let { performExport(it) }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { performImport(it) }
    }

    private val requestRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            Toast.makeText(this, "App impostata come Call Screener", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Permesso Call Screening negato", Toast.LENGTH_LONG).show()
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            // Permesso ottenuto, ricaricare la UI se necessario
        } else {
            Toast.makeText(this, "Permesso Registro Chiamate negato", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        requestCallScreeningRole()
        checkPermissions()

        setContent {
            SpamBlockerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var currentScreen by remember { mutableStateOf<Screen>(Screen.Main) }

                    when (currentScreen) {
                        is Screen.Main -> MainScreen(
                            onImportClick = { importLauncher.launch(arrayOf("text/*", "application/octet-stream")) },
                            onExportClick = { exportLauncher.launch("blacklist_export.csv") },
                            onNavigateToSettings = { currentScreen = Screen.Settings },
                            onNavigateToInfo = { currentScreen = Screen.Info }
                        )
                        is Screen.Settings -> SettingsScreen(onBack = { currentScreen = Screen.Main })
                        is Screen.Info -> InfoScreen(onBack = { currentScreen = Screen.Main })
                    }
                }
            }
        }
    }
    private fun checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            requestPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
        }
    }

    private fun performExport(uri: Uri) {
        val scope = CoroutineScope(Dispatchers.IO)
        scope.launch {
            try {
                val dao = AppDatabase.getDatabase(this@MainActivity).blacklistDao()
                val rules = dao.getAllRules().first()
                val csv = blacklistToCsv(rules)
                contentResolver.openOutputStream(uri)?.use { 
                    it.write(csv.toByteArray())
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Esportazione completata", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Errore durante l'esportazione", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun performImport(uri: Uri) {
        val scope = CoroutineScope(Dispatchers.IO)
        scope.launch {
            try {
                val csvData = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (csvData != null) {
                    val rules = csvToBlacklist(csvData)
                    val dao = AppDatabase.getDatabase(this@MainActivity).blacklistDao()
                    for (rule in rules) {
                        dao.insertRule(rule)
                    }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "Importazione di ${rules.size} regole completata", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Errore durante l'importazione", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun requestCallScreeningRole() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(Context.ROLE_SERVICE) as RoleManager
            if (!roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                requestRoleLauncher.launch(intent)
            }
        }
    }
}

@Composable
fun SpamBlockerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onImportClick: () -> Unit, 
    onExportClick: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToInfo: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    var callLogs by remember { mutableStateOf(listOf<CallLogEntry>()) }
    var selectedCall by remember { mutableStateOf<CallLogEntry?>(null) }
    var showSelectedCallDialog by remember { mutableStateOf(false) }
    var showManualAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED) {
            callLogs = getCallLog(context)
        }
    }

    if (showSelectedCallDialog && selectedCall != null) {
        AddBlacklistDialog(
            initialNumber = selectedCall!!.number,
            onDismiss = { showSelectedCallDialog = false },
            onConfirm = { rule ->
                scope.launch {
                    withContext(Dispatchers.IO) {
                        AppDatabase.getDatabase(context).blacklistDao().insertRule(rule)
                    }
                    Toast.makeText(context, "Aggiunto alla Blacklist", Toast.LENGTH_SHORT).show()
                }
                showSelectedCallDialog = false
            }
        )
    }

    if (showManualAddDialog) {
        AddBlacklistDialog(
            initialNumber = "",
            onDismiss = { showManualAddDialog = false },
            onConfirm = { rule ->
                scope.launch {
                    withContext(Dispatchers.IO) {
                        AppDatabase.getDatabase(context).blacklistDao().insertRule(rule)
                    }
                    Toast.makeText(context, "Aggiunto alla Blacklist", Toast.LENGTH_SHORT).show()
                }
                showManualAddDialog = false
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Spam Blocker") },
                actions = {
                    IconButton(onClick = { expanded = true }) {
                        Icon(imageVector = Icons.Default.Menu, contentDescription = "Menu")
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Impostazioni") },
                            onClick = {
                                expanded = false
                                onNavigateToSettings()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Importa CSV o TXT") },
                            onClick = {
                                expanded = false
                                onImportClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Esporta CSV o TXT") },
                            onClick = {
                                expanded = false
                                onExportClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Info") },
                            onClick = {
                                expanded = false
                                onNavigateToInfo()
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showManualAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Aggiungi numero"
                )
            }
        },
        floatingActionButtonPosition = FabPosition.End
    ) { innerPadding ->
        if (callLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Nessuna chiamata trovata o permesso mancante",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                items(callLogs) { entry ->
                    CallLogItem(entry) {
                        selectedCall = entry
                        showSelectedCallDialog = true
                    }
                }
            }
        }
    }
}

@Composable
fun CallLogItem(entry: CallLogEntry, onClick: () -> Unit) {
    val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    val dateString = sdf.format(Date(entry.date))

    ListItem(
        modifier = Modifier.clickable { onClick() },
        headlineContent = { Text(entry.cachedName ?: entry.number) },
        supportingContent = { Text(dateString) },
        trailingContent = {
            val typeText = when (entry.type) {
                CallLog.Calls.INCOMING_TYPE -> "In entrata"
                CallLog.Calls.OUTGOING_TYPE -> "In uscita"
                CallLog.Calls.MISSED_TYPE -> "Persa"
                else -> "Altro"
            }
            Text(typeText)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBlacklistDialog(initialNumber: String, onDismiss: () -> Unit, onConfirm: (BlacklistRule) -> Unit) {
    var number by remember { mutableStateOf(initialNumber) }
    var isWildcard by remember { mutableStateOf(false) }
    var isSilence by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aggiungi Numero") },
        text = {
            Column {
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Numero di telefono") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { isWildcard = !isWildcard }.padding(vertical = 8.dp)
                ) {
                    Text("Radice (Wildcard)", modifier = Modifier.weight(1f))
                    Switch(checked = isWildcard, onCheckedChange = { isWildcard = it })
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { isSilence = !isSilence }.padding(vertical = 8.dp)
                ) {
                    Text("Silenzia (invece di Bloccare)", modifier = Modifier.weight(1f))
                    Switch(checked = isSilence, onCheckedChange = { isSilence = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (number.isNotBlank()) {
                        val matchType = if (isWildcard) MatchType.PREFIX else MatchType.EXACT
                        val action = if (isSilence) BlockAction.SILENCE else BlockAction.BLOCK
                        onConfirm(BlacklistRule(number = number, matchType = matchType, action = action))
                    }
                },
                enabled = number.isNotBlank()
            ) {
                Text("Conferma")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Impostazioni") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            Text("Opzioni Generali", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(16.dp))
            
            var notificationsEnabled by remember { mutableStateOf(true) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Notifiche blocchi", modifier = Modifier.weight(1f))
                Switch(checked = notificationsEnabled, onCheckedChange = { notificationsEnabled = it })
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            Text("Lo stato del servizio di blocco è gestito dal sistema Android una volta che l'app è impostata come predefinita.", 
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Info") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Spam Blocker", style = MaterialTheme.typography.headlineMedium)
            Text("Versione 1.0.0", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(24.dp))
            Text("Proteggi il tuo telefono dalle chiamate indesiderate usando blacklist personalizzate e radici numeriche.",
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

