package com.app.pychromedroid

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import com.app.pychromedroid.service.AutomationService
import com.app.pychromedroid.ui.screens.WorkspaceScreen
import com.app.pychromedroid.ui.theme.PyChromeDroidTheme

class MainActivity : ComponentActivity() {

    private var serviceConnection: ServiceConnection? = null
    private var automationService: AutomationService? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PyChromeDroidTheme {
                Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.background
                ) {
                    val serviceState = remember { androidx.compose.runtime.mutableStateOf<AutomationService?>(null) }
                    
                    if (automationService == null) {
                        bindToService()
                        serviceState.value = automationService
                    } else {
                        serviceState.value = automationService
                    }
                    
                    if (serviceState.value != null) {
                        WorkspaceScreen(service = serviceState.value!!)
                    } else {
                        androidx.compose.material3.Text(
                            text = "Connecting to automation service...",
                            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                            modifier = androidx.compose.ui.Modifier
                                .fillMaxSize()
                                .wrapContentSize(align = androidx.compose.ui.Alignment.Center)
                        )
                    }
                }
            }
        }
    }

    private fun bindToService() {
        val intent = Intent(this, AutomationService::class.java)
        serviceConnection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                val service = (binder as AutomationService.LocalBinder).getService()
                automationService = service
                // Initialize repositories
                service.scriptRepository = com.app.pychromedroid.storage.ScriptRepository(this@MainActivity)
                service.extensionRepository = com.app.pychromedroid.storage.ExtensionRepository(this@MainActivity)
                // Recompose will pick up the service
            }

            override fun onServiceDisconnected(name: ComponentName) {
                automationService = null
            }
        }
        bindService(intent, serviceConnection!!, Context.BIND_AUTO_CREATE)
        startService(intent)
    }

    override fun onDestroy() {
        serviceConnection?.let { unbindService(it) }
        super.onDestroy()
    }
}
