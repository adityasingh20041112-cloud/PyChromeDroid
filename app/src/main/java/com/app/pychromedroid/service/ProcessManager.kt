package com.app.pychromedroid.service

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import kotlin.Result.runCatching

class ProcessManager(private val context: Context) {

    private val rootfsDir = File(context.filesDir, "rootfs")
    private val prootBin = File(context.applicationInfo.nativeLibraryDir, "libproot.so")
    private val tmpDir = File(context.cacheDir, "proot-tmp").apply { mkdirs() }

    private var browserProcess: Process? = null
    private var pythonProcess: Process? = null

    private val _logs = MutableSharedFlow<String>(extraBufferCapacity = 256)
    val logs = _logs.asSharedFlow()

    suspend fun ensureRootfsExtracted() = withContext(Dispatchers.IO) {
        val marker = File(rootfsDir, ".extracted")
        if (marker.exists()) return@withContext

        _logs.tryEmit("[SYSTEM] Extracting Alpine ARM64 rootfs (first run)...")
        rootfsDir.mkdirs()
        
        val assetStream = runCatching { context.assets.open("rootfs-arm64.tar.gz") }.getOrNull()
        if (assetStream == null) {
            _logs.tryEmit("[SYSTEM] Warning: rootfs-arm64.tar.gz not found in assets. Creating placeholder structure.")
            marker.createNewFile()
            return@withContext
        }

        assetStream.use { raw ->
            GzipCompressorInputStream(raw).use { gz ->
                TarArchiveInputStream(gz).use { tar ->
                    var entry = tar.nextTarEntry
                    while (entry != null) {
                        val outFile = File(rootfsDir, entry.name)
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { out -> tar.copyTo(out) }
                            if ((entry.mode and 0b001_000_000) != 0) {
                                outFile.setExecutable(true, false)
                            }
                        }
                        entry = tar.nextTarEntry
                    }
                }
            }
        }
        copyBundledSdk()
        marker.createNewFile()
        _logs.tryEmit("[SYSTEM] Rootfs ready.")
    }

    private fun copyBundledSdk() {
        val sdkDest = File(rootfsDir, "root/sdk/pychromedroid").apply { mkdirs() }
        val files = context.assets.list("sdk/pychromedroid") ?: return
        for (name in files) {
            context.assets.open("sdk/pychromedroid/$name").use { inp ->
                File(sdkDest, name).outputStream().use { out -> inp.copyTo(out) }
            }
        }
    }

    private fun buildProotCommand(innerShellCmd: String): ProcessBuilder {
        val cmd = listOf(
            prootBin.absolutePath,
            "-r", rootfsDir.absolutePath,
            "-0",
            "-w", "/root",
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys",
            "/bin/sh", "-c", innerShellCmd
        )
        return ProcessBuilder(cmd).apply {
            environment()["PROOT_TMP_DIR"] = tmpDir.absolutePath
            environment()["HOME"] = "/root"
            environment()["DISPLAY"] = ":1"
            environment()["PYTHONPATH"] = "/root/sdk"
            redirectErrorStream(true)
        }
    }

    fun startBrowser(extensionPaths: List<String>) {
        stopBrowser()
        if (!prootBin.exists()) {
            _logs.tryEmit("[ERROR] libproot.so not found in native library dir!")
            return
        }
        val extFlag = if (extensionPaths.isNotEmpty()) {
            "--load-extension=" + extensionPaths.joinToString(",")
        } else ""

        val launchCmd = """
            Xvfb :1 -screen 0 1080x1920x24 -ac &
            sleep 1
            x11vnc -display :1 -localhost -rfbport 5900 -nopw -forever -shared &
            sleep 1
            chromium --no-sandbox --disable-dev-shm-usage --disable-gpu \
              --renderer-process-limit=2 --disk-cache-size=52428800 \
              --remote-debugging-port=9222 --remote-debugging-address=127.0.0.1 \
              --user-data-dir=/root/profile --window-size=1080,1920 \
              $extFlag about:blank
        """.trimIndent()

        browserProcess = buildProotCommand(launchCmd).start()
        streamOutput("BROWSER", browserProcess!!)
    }

    fun runPythonScript(scriptContent: String) {
        stopPython()
        val scriptFile = File(rootfsDir, "root/scripts/run_dynamic.py").apply {
            parentFile?.mkdirs()
            writeText(scriptContent)
        }
        val cmd = "python3 -u /root/scripts/run_dynamic.py"
        pythonProcess = buildProotCommand(cmd).start()
        streamOutput("PYTHON", pythonProcess!!)
    }

    private fun streamOutput(tag: String, process: Process) {
        Thread {
            try {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        _logs.tryEmit("[$tag] $line")
                    }
                }
            } catch (e: Exception) {
                _logs.tryEmit("[$tag] Stream closed: ${e.message}")
            }
        }.start()
    }

    fun stopPython() {
        pythonProcess?.destroyForcibly()
        pythonProcess = null
    }

    fun stopBrowser() {
        browserProcess?.destroyForcibly()
        browserProcess = null
    }
}
