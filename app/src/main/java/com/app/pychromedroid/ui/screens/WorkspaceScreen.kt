package com.app.pychromedroid.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.spacer
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.pychromedroid.service.AutomationService
import com.app.pychromedroid.ui.components.ConsolePanel
import com.app.pychromedroid.ui.components.SimpleCodeEditor
import com.app.pychromedroid.ui.components.VncSurfaceView
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Web
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description

@Composable
fun WorkspaceScreen(
    service: AutomationService,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier
) {
    val processManager = service.processManager
    val logs by processManager.logs.collectAsStateWithLifecycle(initialValue = emptyList())
    
    val activeTab = remember { mutableStateOf(0) } // 0: Browser, 1: Scripts, 2: Extensions, 3: Console
    val scriptCode = remember { mutableStateOf("") }
    val selectedScript = remember { mutableStateOf<String?>(null) }
    val extensionName = remember { mutableStateOf("") }

    val scriptRepo = service.scriptRepository ?: return
    val extRepo = service.extensionRepository ?: return

    // Refresh scripts on first load
    androidx.compose.runtime.LaunchedEffect(Unit) {
        scriptRepo.refresh()
        extRepo.refresh()
    }

    Column(modifier = modifier.fillMaxSize().background(Color(0xFF0D1117))) {
        // Top Tab Bar
        Row(
            modifier = androidx.compose.ui.Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Color(0xFF161B22))
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabButton("Browser", 0, activeTab, Web)
            tabButton("Scripts", 1, activeTab, Code)
            tabButton("Extensions", 2, activeTab, Extension)
            tabButton("Console", 3, activeTab, Terminal)
        }

        // Content Area
        androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier
            .fillMaxSize()
            .weight(1f)) {
            when (activeTab.value) {
                0 -> BrowserTab(service, processManager)
                1 -> ScriptsTab(scriptRepo, scriptCode, selectedScript, service)
                2 -> ExtensionsTab(extRepo, extensionName)
                3 -> ConsoleTab(logs)
            }
        }

        // Status bar
        Row(
            modifier = androidx.compose.ui.Modifier
                .fillMaxWidth()
                .height(32.dp)
                .background(Color(0xFF161B22))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ready",
                fontSize = 12.sp,
                color = Color.Gray
            )
        }
    }
}

@Composable
fun tabButton(
    label: String,
    index: Int,
    activeTab: androidx.compose.runtime.MutableState<Int>,
    icon: ImageVector
) {
    val isActive = activeTab.value == index
    androidx.compose.material3.TextButton(
        onClick = { activeTab.value = index },
        modifier = androidx.compose.ui.Modifier
            .fillMaxWidth()
            .height(36.dp)
            .weight(1f),
        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
            containerColor = if (isActive) Color(0xFF21262D) else Color.Transparent,
            contentColor = if (isActive) Color.White else Color.Gray
        )
    ) {
        Row(
            modifier = androidx.compose.ui.Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = if (isActive) Color.White else Color.Gray)
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun BrowserTab(
    service: AutomationService,
    processManager: com.app.pychromedroid.service.ProcessManager
) {
    val isRunning = remember { mutableStateOf(false) }
    val extPaths = remember { mutableStateOf<List<String>>(emptyList()) }

    androidx.compose.foundation.layout.Column(
        modifier = androidx.compose.ui.Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Browser Surface
        androidx.compose.ui.viewinterop.AndroidView(
            modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .weight(1f)
                .background(Color.Black),
            factory = { ctx ->
                VncSurfaceView(ctx).apply {
                    setTouchListener { x, y, action ->
                        // Touch events are handled inside VncSurfaceView
                    }
                }
            }
        )

        // Control buttons
        Row(
            modifier = androidx.compose.ui.Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            androidx.compose.material3.FilledButton(
                onClick = {
                    if (!isRunning.value) {
                        processManager.startBrowser(extPaths.value)
                        isRunning.value = true
                    }
                },
                modifier = androidx.compose.ui.Modifier.weight(1f),
                colors = androidx.compose.material3.ButtonDefaults.filledButtonColors(
                    containerColor = if (isRunning.value) Color.Gray else Color(0xFF238636)
                )
            ) {
                Text(if (isRunning.value) "Browser Running" else "Start Browser", fontWeight = FontWeight.Bold)
            }
            androidx.compose.material3.FilledButton(
                onClick = {
                    if (isRunning.value) {
                        processManager.stopBrowser()
                        isRunning.value = false
                    }
                },
                modifier = androidx.compose.ui.Modifier.weight(1f),
                colors = androidx.compose.material3.ButtonDefaults.filledButtonColors(containerColor = Color(0xFFDA3633))
            ) {
                Text("Stop Browser", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ScriptsTab(
    scriptRepo: com.app.pychromedroid.storage.ScriptRepository,
    scriptCode: androidx.compose.runtime.MutableState<String>,
    selectedScript: androidx.compose.runtime.MutableState<String?>,
    service: AutomationService
) {
    val scripts by scriptRepo.scripts.collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current

    Column(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().weight(1f)) {
            // Script List
            Card(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .weight(0.4f)
                    .height(0.dp)
                    .padding(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF161B22)
                )
            ) {
                Column(modifier = androidx.compose.ui.Modifier.fillMaxSize().padding(12.dp)) {
                    Row(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Scripts", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        androidx.compose.material3.IconButton(
                            onClick = { /* New script dialog */ }
                        ) {
                            Icon(Add, contentDescription = "New Script", tint = Color.White)
                        }
                    }
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .padding(top = 12.dp)
                    ) {
                        scripts.forEach { scriptFile ->
                            val isSelected = selectedScript.value == scriptFile.name
                            Row(
                                modifier = androidx.compose.ui.Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .background(if (isSelected) Color(0xFF21262D) else Color.Transparent)
                                    .fillMaxWidth(),
                                onClick = {
                                    selectedScript.value = scriptFile.name
                                    scriptCode.value = scriptFile.readText()
                                }
                            ) {
                                Icon(Description, contentDescription = null, tint = Color.Gray)
                                Text(scriptFile.name, color = Color.White, fontSize = 13.sp, modifier = androidx.compose.ui.Modifier.padding(start = 8.dp))
                            }
                        }
                        if (scripts.isEmpty()) {
                            Text("No scripts yet. Tap + to create one.", color = Color.Gray, fontSize = 13.sp, modifier = androidx.compose.ui.Modifier.padding(top = 16.dp))
                        }
                    }
                }
            }

            // Editor
            Card(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .weight(0.6f)
                    .height(0.dp)
                    .padding(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF161B22)
                )
            ) {
                Column(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
                    Row(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(selectedScript.value ?: "No script selected", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.material3.FilledButton(
                                onClick = {
                                    selectedScript.value?.let { name ->
                                        scriptRepo.saveScript(name, scriptCode.value)
                                    }
                                },
                                colors = androidx.compose.material3.ButtonDefaults.filledButtonColors(containerColor = Color(0xFF238636))
                            ) {
                                Icon(Save, contentDescription = null)
                                Text("Save")
                            }
                            androidx.compose.material3.FilledButton(
                                onClick = {
                                    service.processManager.runPythonScript(scriptCode.value)
                                },
                                colors = androidx.compose.material3.ButtonDefaults.filledButtonColors(containerColor = Color(0xFFD29922))
                            ) {
                                Icon(PlayArrow, contentDescription = null)
                                Text("Run")
                            }
                        }
                    }
                    SimpleCodeEditor(
                        code = scriptCode.value,
                        onCodeChange = scriptCode::setValue,
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ExtensionsTab(
    extRepo: com.app.pychromedroid.storage.ExtensionRepository,
    extensionName: androidx.compose.runtime.MutableState<String>
) {
    val extensions by extRepo.extensions.collectAsStateWithLifecycle(initialValue = emptyList())

    Column(modifier = androidx.compose.ui.Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Chrome Extensions", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            androidx.compose.material3.FilledButton(
                onClick = { /* Pick extension folder */ }
            ) {
                Icon(Add, contentDescription = null)
                Text("Load Extension")
            }
        }
        spacer(size = androidx.compose.ui.unit.DpSize(0.dp, 16.dp))
        
        if (extensions.isEmpty()) {
            Text("No extensions loaded. Tap 'Load Extension' to add an unpacked Chrome extension folder.", color = Color.Gray, modifier = androidx.compose.ui.Modifier.padding(top = 16.dp))
        } else {
            androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
                extensions.forEach { extDir ->
                    Card(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22))
                    ) {
                        Row(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Extension, contentDescription = null, tint = Color(0xFF58A6FF))
                                Column {
                                    Text(extDir.name, color = Color.White, fontWeight = FontWeight.Medium)
                                    Text("Loaded in browser profile", color = Color.Gray, fontSize = 12.sp)
                                }
                            }
                            androidx.compose.material3.IconButton(
                                onClick = { extRepo.deleteExtension(extDir.name) }
                            ) {
                                Icon(Delete, contentDescription = "Remove", tint = Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConsoleTab(logs: List<String>) {
    val logFlow = remember { 
        kotlinx.coroutines.flow.MutableStateFlow(logs) 
    }
    androidx.compose.runtime.LaunchedEffect(logs) {
        logFlow.value = logs
    }
    ConsolePanel(logFlow, modifier = androidx.compose.ui.Modifier.fillMaxSize())
}
