package com.app.pychromedroid.ui.screens

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

@Composable
fun WorkspaceScreen(
    service: AutomationService,
    modifier: Modifier = Modifier
) {
    val processManager = service.processManager
    val logs by processManager.logs.collectAsState()
    val isRootfsReady by processManager.isRootfsReady.collectAsState()
    val rootfsError by processManager.rootfsError.collectAsState()
    val isCdpReady by service.cdpMonitor.isReady.collectAsState()

    val activeTab = remember { mutableStateOf(0) } // 0: Browser, 1: Scripts, 2: Extensions, 3: Logs
    val scriptCode = remember {
        mutableStateOf(
            """
            from pychromedroid.browser import AppBrowser
            from pychromedroid.android_bridge import app_log

            with AppBrowser() as app:
                app.goto("https://example.com")
                app_log(f"Loaded: {app.title}")
            """.trimIndent()
        )
    }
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

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (activeTab.value) {
                0 -> BrowserTab(processManager, extRepo, isRootfsReady, rootfsError, isCdpReady)
                1 -> ScriptsTab(scriptRepo, scriptCode, selectedScript, service, isRootfsReady) {
                    activeTab.value = 3
                }
                2 -> ExtensionsTab(extRepo, processManager)
                3 -> ConsolePanel(processManager.logs, onClear = { processManager.clearLogs() })
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .background(Color(0xFF161B22))
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = logs.lastOrNull() ?: "Ready",
                fontSize = 11.sp,
                color = Color.Gray,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = rootfsError ?: if (isCdpReady) "CDP: ON" else if (isRootfsReady) "Ready" else "Extracting...",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (rootfsError != null) Color(0xFFFF7B72) else if (isCdpReady) Color(0xFF7EE787) else Color(0xFFD29922)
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
    extRepo: ExtensionRepository,
    isRootfsReady: Boolean,
    rootfsError: String?,
    isCdpReady: Boolean
) {
    val isRunning by processManager.isBrowserRunning.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black),
            factory = { ctx -> VncSurfaceView(ctx) }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    processManager.startBrowser(extRepo.getExtensionPathsInRootfs())
                },
                enabled = isRootfsReady && !isRunning,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF238636),
                    disabledContainerColor = Color(0xFF21262D)
                )
            ) {
                Text(
                    text = when {
                        rootfsError != null -> rootfsError
                        !isRootfsReady -> "Extracting..."
                        isCdpReady -> "Browser Active"
                        isRunning -> "Starting..."
                        else -> "Start Browser"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                onClick = { processManager.stopBrowser() },
                enabled = isRunning,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFDA3633),
                    disabledContainerColor = Color(0xFF21262D)
                )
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
    service: AutomationService,
    isRootfsReady: Boolean,
    onSwitchToLogs: () -> Unit
) {
    val scripts by scriptRepo.scripts.collectAsState(initial = emptyList())
    val isPythonRunning by service.processManager.isPythonRunning.collectAsState()
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Card(
                modifier = Modifier
                    .weight(0.35f)
                    .fillMaxSize()
                    .padding(8.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Scripts", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        IconButton(onClick = {
                            scope.launch {
                                val newName = "script_${scripts.size + 1}.py"
                                val starter = "from pychromedroid.browser import AppBrowser\nfrom pychromedroid.android_bridge import app_log\n\napp_log('Hello from $newName')\n"
                                scriptRepo.saveScript(newName, starter)
                                selectedScript.value = newName
                                scriptCode.value = starter
                            }
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "New Script", tint = Color.White)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 6.dp)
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
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    scriptFile.name,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            scriptRepo.deleteScript(scriptFile.name)
                                            if (selectedScript.value == scriptFile.name) {
                                                selectedScript.value = null
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Gray)
                                }
                            }
                        }
                        if (scripts.isEmpty()) {
                            Text("Tap + or Save", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }

            Card(
                modifier = Modifier
                    .weight(0.65f)
                    .fillMaxSize()
                    .padding(8.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            selectedScript.value ?: "unsaved.py",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    val name = selectedScript.value ?: "script_${scripts.size + 1}.py"
                                    scriptRepo.saveScript(name, scriptCode.value)
                                    selectedScript.value = name
                                    service.processManager.appendLog("[SYSTEM] Saved $name")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Text("Save", fontSize = 11.sp)
                        }
                        if (isPythonRunning) {
                            Button(
                                onClick = { service.processManager.stopPython() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDA3633))
                            ) {
                                Text("Stop", fontSize = 11.sp)
                            }
                        } else {
                            Button(
                                onClick = {
                                    service.processManager.runPythonScript(scriptCode.value)
                                    onSwitchToLogs()
                                },
                                enabled = isRootfsReady,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD29922))
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Text("Run", fontSize = 11.sp)
                            }
                        }
                    }
                    SimpleCodeEditor(
                        code = scriptCode.value,
                        onCodeChange = { scriptCode.value = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ExtensionsTab(extRepo: ExtensionRepository, processManager: ProcessManager) {
    val extensions by extRepo.extensions.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    val docId = DocumentsContract.getTreeDocumentId(treeUri)
                    val extName = docId.substringAfterLast('/').substringAfterLast(':').ifBlank { "ext_${System.currentTimeMillis()}" }
                    val tempDir = File(context.cacheDir, "ext_import/$extName").apply {
                        if (exists()) deleteRecursively()
                        mkdirs()
                    }
                    copyDocumentTree(context, treeUri, docId, tempDir)
                    extRepo.addExtension(tempDir)
                    val rootfsExt = File(processManager.getRootfsExtensionsDir(), extName)
                    if (rootfsExt.exists()) rootfsExt.deleteRecursively()
                    tempDir.copyRecursively(rootfsExt, overwrite = true)
                    processManager.appendLog("[SYSTEM] Loaded extension folder: $extName")
                }
            }
        }
    }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { zipUri: Uri? ->
        if (zipUri != null) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    val extName = "ext_${System.currentTimeMillis()}"
                    val tempDir = File(context.cacheDir, "ext_import/$extName").apply {
                        if (exists()) deleteRecursively()
                        mkdirs()
                    }
                    context.contentResolver.openInputStream(zipUri)?.use { inp ->
                        ZipInputStream(inp).use { zis ->
                            var entry = zis.nextEntry
                            while (entry != null) {
                                val outFile = File(tempDir, entry.name)
                                if (outFile.canonicalPath.startsWith(tempDir.canonicalPath)) {
                                    if (entry.isDirectory) {
                                        outFile.mkdirs()
                                    } else {
                                        outFile.parentFile?.mkdirs()
                                        outFile.outputStream().use { out -> zis.copyTo(out) }
                                    }
                                }
                                zis.closeEntry()
                                entry = zis.nextEntry
                            }
                        }
                    }
                    extRepo.addExtension(tempDir)
                    val rootfsExt = File(processManager.getRootfsExtensionsDir(), extName)
                    if (rootfsExt.exists()) rootfsExt.deleteRecursively()
                    tempDir.copyRecursively(rootfsExt, overwrite = true)
                    processManager.appendLog("[SYSTEM] Loaded extension ZIP: $extName")
                }
            }
        }
    }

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
            Text("Chrome Extensions", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { zipPicker.launch("application/zip") }) {
                    Text("Load .zip", fontSize = 12.sp)
                }
                Button(onClick = { folderPicker.launch(null) }) {
                    Text("Folder", fontSize = 12.sp)
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (extensions.isEmpty()) {
            Text(
                "No extensions loaded. Tap 'Load .zip' (recommended on Android 13) or 'Folder' to add an unpacked Chrome extension.",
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
                                    Text("Ready for Chromium", color = Color.Gray, fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    extRepo.deleteExtension(extDir.name)
                                    File(processManager.getRootfsExtensionsDir(), extDir.name).deleteRecursively()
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

private fun copyDocumentTree(context: android.content.Context, treeUri: Uri, parentDocId: String, destDir: File) {
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
    val projection = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE
    )
    context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
        while (cursor.moveToNext()) {
            val childId = cursor.getString(0)
            val name = cursor.getString(1)
            val mime = cursor.getString(2)
            val target = File(destDir, name)
            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                target.mkdirs()
                copyDocumentTree(context, treeUri, childId, target)
            } else {
                val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                context.contentResolver.openInputStream(fileUri)?.use { inp ->
                    target.outputStream().use { out -> inp.copyTo(out) }
                }
            }
        }
    }
}
