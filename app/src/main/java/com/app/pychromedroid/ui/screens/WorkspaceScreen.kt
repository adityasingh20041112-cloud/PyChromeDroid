package com.app.pychromedroid.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.app.pychromedroid.service.AutomationService
import com.app.pychromedroid.service.ProcessManager
import com.app.pychromedroid.storage.ExtensionRepository
import com.app.pychromedroid.storage.ScriptRepository
import com.app.pychromedroid.ui.components.ConsolePanel
import com.app.pychromedroid.ui.components.SimpleCodeEditor
import com.app.pychromedroid.ui.components.VncSurfaceView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@Composable
fun WorkspaceScreen(
    service: AutomationService,
    modifier: Modifier = Modifier
) {
    val processManager = service.processManager
    val logHistory = remember { mutableListOf<String>() }
    val latestLog by processManager.logs.collectAsState(initial = "")
    LaunchedEffect(latestLog) {
        if (latestLog.isNotEmpty()) {
            logHistory.add(latestLog)
        }
    }

    val activeTab = remember { mutableStateOf(0) } // 0: Browser, 1: Scripts, 2: Extensions, 3: Console
    val scriptCode = remember { mutableStateOf("") }
    val selectedScript = remember { mutableStateOf<String?>(null) }

    val scriptRepo = service.scriptRepository ?: return
    val extRepo = service.extensionRepository ?: return

    LaunchedEffect(Unit) {
        scriptRepo.refresh()
        extRepo.refresh()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0D1117))
    ) {
        // Top Tab Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Color(0xFF161B22))
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabButton("Browser", 0, activeTab, Icons.Default.PlayArrow, Modifier.weight(1f))
            TabButton("Scripts", 1, activeTab, Icons.Default.List, Modifier.weight(1f))
            TabButton("Ext", 2, activeTab, Icons.Default.Settings, Modifier.weight(1f))
            TabButton("Logs", 3, activeTab, Icons.Default.Info, Modifier.weight(1f))
        }

        // Content Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (activeTab.value) {
                0 -> BrowserTab(processManager, extRepo)
                1 -> ScriptsTab(scriptRepo, scriptCode, selectedScript, service)
                2 -> ExtensionsTab(extRepo)
                3 -> ConsoleTab(logHistory.toList())
            }
        }

        // Status bar
        Row(
            modifier = Modifier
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
fun TabButton(
    label: String,
    index: Int,
    activeTab: MutableState<Int>,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val isActive = activeTab.value == index
    TextButton(
        onClick = { activeTab.value = index },
        modifier = modifier.height(36.dp),
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (isActive) Color(0xFF21262D) else Color.Transparent,
            contentColor = if (isActive) Color.White else Color.Gray
        )
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = if (isActive) Color.White else Color.Gray)
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun BrowserTab(
    processManager: ProcessManager,
    extRepo: ExtensionRepository
) {
    val isRunning = remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black),
            factory = { ctx ->
                VncSurfaceView(ctx).apply {
                    setTouchListener { _, _, _ -> }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = {
                    if (!isRunning.value) {
                        processManager.startBrowser(extRepo.getExtensionPathsInRootfs())
                        isRunning.value = true
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning.value) Color.Gray else Color(0xFF238636)
                )
            ) {
                Text(if (isRunning.value) "Running" else "Start Browser", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = {
                    if (isRunning.value) {
                        processManager.stopBrowser()
                        isRunning.value = false
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDA3633))
            ) {
                Text("Stop Browser", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ScriptsTab(
    scriptRepo: ScriptRepository,
    scriptCode: MutableState<String>,
    selectedScript: MutableState<String?>,
    service: AutomationService
) {
    val scripts by scriptRepo.scripts.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // Script List
            Card(
                modifier = Modifier
                    .weight(0.4f)
                    .fillMaxSize()
                    .padding(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Scripts", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        IconButton(onClick = {
                            scope.launch {
                                val newName = "script_${scripts.size + 1}.py"
                                scriptRepo.saveScript(newName, "# New PyChromeDroid script\n")
                                selectedScript.value = newName
                                scriptCode.value = "# New PyChromeDroid script\n"
                            }
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "New Script", tint = Color.White)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 12.dp)
                    ) {
                        scripts.forEach { scriptFile ->
                            val isSelected = selectedScript.value == scriptFile.name
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isSelected) Color(0xFF21262D) else Color.Transparent)
                                    .clickable {
                                        selectedScript.value = scriptFile.name
                                        scriptCode.value = scriptFile.readText()
                                    }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.List, contentDescription = null, tint = Color.Gray)
                                Text(
                                    scriptFile.name,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                        if (scripts.isEmpty()) {
                            Text(
                                "No scripts yet. Tap + to create one.",
                                color = Color.Gray,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 16.dp)
                            )
                        }
                    }
                }
            }

            // Editor
            Card(
                modifier = Modifier
                    .weight(0.6f)
                    .fillMaxSize()
                    .padding(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            selectedScript.value ?: "No script selected",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    selectedScript.value?.let { name ->
                                        scope.launch {
                                            scriptRepo.saveScript(name, scriptCode.value)
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Text("Save")
                            }
                            Button(
                                onClick = {
                                    service.processManager.runPythonScript(scriptCode.value)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD29922))
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Text("Run")
                            }
                        }
                    }
                    SimpleCodeEditor(
                        code = scriptCode.value,
                        onCodeChange = { scriptCode.value = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ExtensionsTab(extRepo: ExtensionRepository) {
    val extensions by extRepo.extensions.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Chrome Extensions", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Button(onClick = { /* Folder picker hook */ }) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("Load Extension")
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        if (extensions.isEmpty()) {
            Text(
                "No extensions loaded. Tap 'Load Extension' to add an unpacked Chrome extension folder.",
                color = Color.Gray,
                modifier = Modifier.padding(top = 16.dp)
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                extensions.forEach { extDir ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = null, tint = Color(0xFF58A6FF))
                                Column {
                                    Text(extDir.name, color = Color.White, fontWeight = FontWeight.Medium)
                                    Text("Loaded in browser profile", color = Color.Gray, fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    extRepo.deleteExtension(extDir.name)
                                }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color.Gray)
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
    val logFlow = remember { MutableStateFlow(logs) }
    LaunchedEffect(logs) {
        logFlow.value = logs
    }
    ConsolePanel(logFlow, modifier = Modifier.fillMaxSize())
}
