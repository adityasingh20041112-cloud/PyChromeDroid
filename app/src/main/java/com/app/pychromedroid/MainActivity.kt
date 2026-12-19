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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.app.pychromedroid.service.AutomationService
import com.app.pychromedroid.storage.ExtensionRepository
import com.app.pychromedroid.storage.ScriptRepository
import com.app.pychromedroid.ui.screens.WorkspaceScreen
import com.app.pychromedroid.ui.theme.PyChromeDroidTheme

class MainActivity : ComponentActivity() {

    private var serviceConnection: ServiceConnection? = null
    private val automationServiceState = mutableStateOf<AutomationService?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bindToService()

        setContent {
            PyChromeDroidTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val service = automationServiceState.value
                    if (service != null) {
                        WorkspaceScreen(service = service)
                    } else {
                        Text(
                            text = "Connecting to automation service...",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxSize()
                                .wrapContentSize(align = Alignment.Center)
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
                service.scriptRepository = ScriptRepository(this@MainActivity)
                service.extensionRepository = ExtensionRepository(this@MainActivity)
                automationServiceState.value = service
            }

            override fun onServiceDisconnected(name: ComponentName) {
                automationServiceState.value = null
            }
        }
        startService(intent)
        bindService(intent, serviceConnection!!, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        serviceConnection?.let { unbindService(it) }
        super.onDestroy()
    }
}
