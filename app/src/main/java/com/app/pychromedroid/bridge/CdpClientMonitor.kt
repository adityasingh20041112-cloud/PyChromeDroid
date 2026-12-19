package com.app.pychromedroid.bridge

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.URL
import kotlin.Result.runCatching

class CdpClientMonitor(private val port: Int = 9222) {
    private val _isReady = MutableStateFlow(false)
    val isReady = _isReady.asStateFlow()

    fun startMonitoring(scope: kotlinx.coroutines.CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            while (true) {
                try {
                    val url = URL("http://127.0.0.1:$port/json/version")
                    url.openConnection().apply {
                        connectTimeout = 2000
                        readTimeout = 2000
                    }.getInputStream().use { it.readAllBytes() }
                    if (!_isReady.value) _isReady.value = true
                } catch (e: Exception) {
                    if (_isReady.value) _isReady.value = false
                }
                delay(2000)
            }
        }
    }
}
