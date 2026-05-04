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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.spamblocker.data.*
import kotlinx.coroutines.launch
import java.util.*
import android.text.format.DateUtils
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call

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
                    dao.insertAllRules(rules)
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

    fun requestCallScreeningRole() {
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
    val indigoColorScheme = lightColorScheme(
        primary = Color(0xFF3F51B5), // Indigo 500
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE8EAF6), // Indigo 50
        onPrimaryContainer = Color(0xFF1A237E), // Indigo 900
        secondary = Color(0xFF5C6BC0), // Indigo 400
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFC5CAE9), // Indigo 100
        onSecondaryContainer = Color(0xFF283593), // Indigo 800
        surface = Color(0xFFFAF9FF),
        onSurface = Color(0xFF1B1B1F),
        surfaceVariant = Color(0xFFE2E2EC),
        onSurfaceVariant = Color(0xFF45464F)
    )

    MaterialTheme(
        colorScheme = indigoColorScheme,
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
    val dao = remember { AppDatabase.getDatabase(context).blacklistDao() }
    
    // Controllo stato del ruolo Call Screening
    var isRoleHeld by remember { mutableStateOf(true) }
    val roleManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        context.getSystemService(RoleManager::class.java)
    } else null

    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && roleManager != null) {
            isRoleHeld = roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        }
    }

    val blacklistRules by dao.getAllRules().collectAsState(initial = emptyList())
    var selectedTab by remember { mutableIntStateOf(0) }
    
    var callLogEntries by remember { mutableStateOf<List<CallLogEntry>>(emptyList()) }
    
    var ruleToEdit by remember { mutableStateOf<BlacklistRule?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var numberToAddFromLog by remember { mutableStateOf("") }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1) {
            withContext(Dispatchers.IO) {
                callLogEntries = getCallLog(context)
            }
        }
    }

    if (showAddDialog || ruleToEdit != null || numberToAddFromLog.isNotEmpty()) {
        AddBlacklistDialog(
            initialRule = ruleToEdit,
            initialNumber = numberToAddFromLog,
            onDismiss = { 
                showAddDialog = false
                ruleToEdit = null
                numberToAddFromLog = ""
            },
            onConfirm = { rule ->
                scope.launch {
                    withContext(Dispatchers.IO) {
                        dao.insertRule(rule)
                    }
                    val msg = if (ruleToEdit == null && numberToAddFromLog.isEmpty()) "Aggiunto alla Blacklist" else "Regola aggiornata"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
                showAddDialog = false
                ruleToEdit = null
                numberToAddFromLog = ""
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
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Aggiungi numero"
                )
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {
            if (!isRoleHeld && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().clickable {
                        (context as? MainActivity)?.requestCallScreeningRole()
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "L'app non è attiva. Clicca qui per abilitarla.",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Blacklist") },
                    icon = { Icon(Icons.Default.Block, contentDescription = null) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Recenti") },
                    icon = { Icon(Icons.Default.Call, contentDescription = null) }
                )
            }

            when (selectedTab) {
                0 -> BlacklistTab(
                    blacklistRules = blacklistRules,
                    onEdit = { ruleToEdit = it },
                    onDelete = { rule ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                dao.deleteRule(rule)
                            }
                            Toast.makeText(context, "Regola rimossa", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                1 -> CallLogTab(
                    entries = callLogEntries,
                    onAdd = { numberToAddFromLog = it }
                )
            }
        }
    }
}

@Composable
fun BlacklistRuleItem(
    rule: BlacklistRule,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (rule.matchType == MatchType.PREFIX) "${rule.number}*" else rule.number,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Text(
                    text = if (rule.action == BlockAction.BLOCK) "BLOCCA" else "SILENZIA",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Modifica",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Elimina",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBlacklistDialog(
    initialRule: BlacklistRule? = null,
    initialNumber: String = "",
    onDismiss: () -> Unit,
    onConfirm: (BlacklistRule) -> Unit
) {
    var number by remember { mutableStateOf(initialRule?.number ?: initialNumber) }
    var isWildcard by remember { mutableStateOf(initialRule?.matchType == MatchType.PREFIX) }
    var isSilence by remember { mutableStateOf(initialRule?.action == BlockAction.SILENCE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialRule == null) "Aggiungi Numero" else "Modifica Numero") },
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

                Spacer(modifier = Modifier.height(16.dp))

                Text("Tipo di Azione", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SegmentedButton(
                        selected = isSilence,
                        onClick = { isSilence = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Silenzio")
                    }
                    SegmentedButton(
                        selected = !isSilence,
                        onClick = { isSilence = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("Blocco")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (number.isNotBlank()) {
                        val matchType = if (isWildcard) MatchType.PREFIX else MatchType.EXACT
                        val action = if (isSilence) BlockAction.SILENCE else BlockAction.BLOCK
                        onConfirm(
                            BlacklistRule(
                                id = initialRule?.id ?: 0,
                                number = number,
                                matchType = matchType,
                                action = action
                            )
                        )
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
                Text("Mostra notifiche sui blocchi", modifier = Modifier.weight(1f))
                Switch(checked = notificationsEnabled, onCheckedChange = { notificationsEnabled = it })
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text("Stato Servizio", style = MaterialTheme.typography.titleMedium)
            Text(
                "L'app deve essere impostata come app predefinita per il filtro chiamate per poter funzionare correttamente.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Informazioni") },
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
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text("Spam Blocker", style = MaterialTheme.typography.headlineMedium)
            Text("Versione 1.1.0", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "Proteggi la tua privacy bloccando le chiamate indesiderate. " +
                "Puoi inserire numeri esatti o intere radici numeriche (es. 0680*).",
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.weight(1f))
            Text("Sviluppato con ❤️ per Android", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun BlacklistTab(
    blacklistRules: List<BlacklistRule>,
    onEdit: (BlacklistRule) -> Unit,
    onDelete: (BlacklistRule) -> Unit
) {
    if (blacklistRules.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "La tua blacklist è vuota",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            items(blacklistRules, key = { it.id }) { rule ->
                BlacklistRuleItem(
                    rule = rule,
                    onEdit = { onEdit(rule) },
                    onDelete = { onDelete(rule) }
                )
            }
        }
    }
}

@Composable
fun CallLogTab(
    entries: List<CallLogEntry>,
    onAdd: (String) -> Unit
) {
    if (entries.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Nessuna chiamata recente trovata",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            items(entries) { entry ->
                CallLogItem(entry = entry, onAdd = { onAdd(entry.number) })
            }
        }
    }
}

@Composable
fun CallLogItem(entry: CallLogEntry, onAdd: () -> Unit) {
     Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.cachedName ?: entry.number,
                    style = MaterialTheme.typography.titleMedium
                )
                if (entry.cachedName != null) {
                    Text(
                        text = entry.number,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = DateUtils.getRelativeTimeSpanString(entry.date).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            IconButton(onClick = onAdd) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Aggiungi a blacklist",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

