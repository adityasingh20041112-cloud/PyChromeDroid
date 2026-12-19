package com.app.pychromedroid.service

import android.content.Context
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader

class ProcessManager(private val context: Context) {

    private val rootfsDir = File(context.filesDir, "rootfs")
    private val prootBin = File(context.applicationInfo.nativeLibraryDir, "libproot.so")
    private val tmpDir = File(context.cacheDir, "proot-tmp").apply { mkdirs() }
    private val shmDir = File(context.cacheDir, "proot-shm").apply { mkdirs() }

    private var browserProcess: Process? = null
    private var pythonProcess: Process? = null

    private val _logs = MutableStateFlow<List<String>>(listOf("[SYSTEM] PyChromeDroid initialized."))
    val logs = _logs.asStateFlow()

    private val _isRootfsReady = MutableStateFlow(false)
    val isRootfsReady = _isRootfsReady.asStateFlow()

    private val _rootfsError = MutableStateFlow<String?>(null)
    val rootfsError = _rootfsError.asStateFlow()

    private val _isBrowserRunning = MutableStateFlow(false)
    val isBrowserRunning = _isBrowserRunning.asStateFlow()

    private val _isPythonRunning = MutableStateFlow(false)
    val isPythonRunning = _isPythonRunning.asStateFlow()

    @Synchronized
    fun appendLog(line: String) {
        val current = _logs.value
        val updated = if (current.size >= 500) current.drop(1) + line else current + line
        _logs.value = updated
    }

    fun clearLogs() {
        _logs.value = listOf("[SYSTEM] Logs cleared.")
    }

    suspend fun ensureRootfsExtracted() = withContext(Dispatchers.IO) {
        val marker = File(rootfsDir, ".extracted_v2")
        val shBin = File(rootfsDir, "bin/sh")
        if (marker.exists() && shBin.exists()) {
            copyBundledSdk()
            _isRootfsReady.value = true
            appendLog("[SYSTEM] Environment ready.")
            return@withContext
        }

        // Try to find rootfs archive - first .tar.gz, then fallback to .tar
        var assetStream: InputStream? = null
        var archiveName = "rootfs-arm64.tar.gz"

        // Check for .tar.gz first (GitHub Actions build output)
        try {
            assetStream = context.assets.open(archiveName)
        } catch (_: Exception) {
            assetStream = null
        }

        // Fallback to .tar (uncompressed, ~750MB as built locally)
        if (assetStream == null) {
            archiveName = "rootfs-arm64.tar"
            try {
                assetStream = context.assets.open(archiveName)
            } catch (_: Exception) {
                assetStream = null
            }
        }

        if (assetStream == null) {
            _rootfsError.value = "Missing rootfs"
            appendLog("[ERROR] rootfs archive not found in APK assets! Expected 'rootfs-arm64.tar.gz' or 'rootfs-arm64.tar'.")
            return@withContext
        }

        appendLog("[SYSTEM] Extracting Alpine ARM64 rootfs (first run, ~30s)...")
        if (rootfsDir.exists()) rootfsDir.deleteRecursively()
        rootfsDir.mkdirs()

        try {
            // Determine if file is gzipped by checking the archive name
            val fileName = archiveName.lowercase()
            if (fileName.endsWith(".tar.gz")) {
                // Gzipped tarball
                assetStream.use { raw ->
                    GzipCompressorInputStream(raw).use { gz ->
                        TarArchiveInputStream(gz).use { tar ->
                            _extractTarEntries(tar, rootfsDir)
                        }
                    }
                }
            } else if (fileName.endsWith(".tar")) {
                // Plain tarball
                assetStream.use { raw ->
                    TarArchiveInputStream(raw).use { tar ->
                        _extractTarEntries(tar, rootfsDir)
                    }
                }
            } else {
                appendLog("[ERROR] Unknown archive format: $archiveName")
                _rootfsError.value = "Unknown rootfs format"
                return@withContext
            }

            copyBundledSdk()
            copyBundledSampleExtensions()
            copyBundledSampleScripts()
            File(rootfsDir, "root/extensions").mkdirs()
            File(rootfsDir, "root/scripts").mkdirs()
            File(rootfsDir, "root/profile").mkdirs()
            File(rootfsDir, "tmp/.X11-unix").mkdirs()
            marker.createNewFile()
            _isRootfsReady.value = true
            appendLog("[SYSTEM] Rootfs extracted and ready!")
        } catch (e: Exception) {
            appendLog("[ERROR] Rootfs extraction failed: ${e.message}")
        }
    }

    private fun _extractTarEntries(tar: TarArchiveInputStream, rootfsDir: File) {
        var entry = tar.nextTarEntry
        while (entry != null) {
            val outFile = File(rootfsDir, entry.name)
            if (entry.isDirectory) {
                outFile.mkdirs()
            } else if (entry.isSymbolicLink) {
                outFile.parentFile?.mkdirs()
                if (outFile.exists()) outFile.delete()
                runCatching { Os.symlink(entry.linkName, outFile.absolutePath) }
            } else if (entry.isLink) {
                val target = File(rootfsDir, entry.linkName)
                outFile.parentFile?.mkdirs()
                if (target.exists()) {
                    runCatching { Os.link(target.absolutePath, outFile.absolutePath) }
                }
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

    private fun copyBundledSdk() {
        val sdkDest = File(rootfsDir, "root/sdk/pychromedroid").apply { mkdirs() }
        val files = context.assets.list("sdk/pychromedroid") ?: return
        for (name in files) {
            context.assets.open("sdk/pychromedroid/$name").use { inp ->
                File(sdkDest, name).outputStream().use { out -> inp.copyTo(out) }
            }
        }
    }

    private fun copyBundledSampleExtensions() {
        val extNames = context.assets.list("sample_extensions") ?: return
        val appExtBase = File(context.filesDir, "extensions").apply { mkdirs() }
        val rootfsExtBase = getRootfsExtensionsDir()
        for (extName in extNames) {
            val files = context.assets.list("sample_extensions/$extName") ?: continue
            val appDest = File(appExtBase, extName).apply { mkdirs() }
            val rootfsDest = File(rootfsExtBase, extName).apply { mkdirs() }
            for (fileName in files) {
                context.assets.open("sample_extensions/$extName/$fileName").use { inp ->
                    val bytes = inp.readBytes()
                    File(appDest, fileName).writeBytes(bytes)
                    File(rootfsDest, fileName).writeBytes(bytes)
                }
            }
        }
    }

    private fun copyBundledSampleScripts() {
        val scriptNames = context.assets.list("sample_scripts") ?: return
        val rootfsScriptsDir = File(rootfsDir, "root/scripts").apply { mkdirs() }
        for (scriptName in scriptNames) {
            context.assets.open("sample_scripts/$scriptName").use { inp ->
                File(rootfsScriptsDir, scriptName).outputStream().use { out -> inp.copyTo(out) }
                // Make executable
                rootfsScriptsDir.listFiles()?.lastOrNull()?.setExecutable(true, false)
            }
        }
    }

    fun getRootfsExtensionsDir(): File = File(rootfsDir, "root/extensions").apply { mkdirs() }

    private fun buildProotCommand(innerShellCmd: String): ProcessBuilder {
        val cmd = listOf(
            prootBin.absolutePath,
            "-r", rootfsDir.absolutePath,
            "-0",
            "-w", "/root",
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys",
            "-b", "${shmDir.absolutePath}:/dev/shm",
            "/bin/sh", "-c", innerShellCmd
        )
        return ProcessBuilder(cmd).apply {
            environment()["PROOT_TMP_DIR"] = tmpDir.absolutePath
            environment()["PROOT_NO_SECCOMP"] = "1"
            environment()["LD_LIBRARY_PATH"] = context.applicationInfo.nativeLibraryDir
            environment()["HOME"] = "/root"
            environment()["DISPLAY"] = ":1"
            environment()["PYTHONPATH"] = "/root/sdk"
            environment()["PATH"] = "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
            redirectErrorStream(true)
        }
    }

    fun startBrowser(extensionPaths: List<String>) {
        stopBrowser()
        if (!prootBin.exists()) {
            appendLog("[ERROR] libproot.so not found in nativeLibraryDir!")
            return
        }
        if (!_isRootfsReady.value || !File(rootfsDir, "bin/sh").exists()) {
            appendLog("[ERROR] Rootfs is still extracting. Please wait a few seconds.")
            return
        }

        val extFlag = if (extensionPaths.isNotEmpty()) {
            "--load-extension=" + extensionPaths.joinToString(",")
        } else ""

        appendLog("[SYSTEM] Starting Xvfb, x11vnc, and Chromium...")
        val launchCmd = """
            mkdir -p /tmp/.X11-unix && chmod 1777 /tmp/.X11-unix
            rm -f /tmp/.X1-lock /tmp/.X11-unix/X1
            Xvfb :1 -screen 0 720x1280x24 -ac -nolisten tcp &
            sleep 1
            x11vnc -display :1 -localhost -rfbport 5900 -nopw -forever -shared &
            sleep 1
            chromium --no-sandbox --disable-setuid-sandbox --disable-dev-shm-usage --disable-gpu \
              --renderer-process-limit=2 --disk-cache-size=52428800 \
              --remote-debugging-port=9222 --remote-debugging-address=127.0.0.1 \
              --user-data-dir=/root/profile --window-size=720,1280 \
              $extFlag about:blank
        """.trimIndent()

        try {
            browserProcess = buildProotCommand(launchCmd).start()
            _isBrowserRunning.value = true
            streamOutput("BROWSER", browserProcess!!) {
                _isBrowserRunning.value = false
            }
        } catch (e: Exception) {
            _isBrowserRunning.value = false
            appendLog("[ERROR] Failed to start browser: ${e.message}")
        }
    }

    fun runPythonScript(scriptContent: String) {
        stopPython()
        if (!prootBin.exists() || !_isRootfsReady.value) {
            appendLog("[ERROR] Environment not ready yet. Wait for rootfs extraction.")
            return
        }
        appendLog("[SYSTEM] Running Python script...")
        File(rootfsDir, "root/scripts/run_dynamic.py").apply {
            parentFile?.mkdirs()
            writeText(scriptContent)
        }
        val cmd = "python3 -u /root/scripts/run_dynamic.py"
        try {
            pythonProcess = buildProotCommand(cmd).start()
            _isPythonRunning.value = true
            streamOutput("PYTHON", pythonProcess!!) {
                _isPythonRunning.value = false
            }
        } catch (e: Exception) {
            _isPythonRunning.value = false
            appendLog("[ERROR] Failed to run script: ${e.message}")
        }
    }

    private fun streamOutput(tag: String, process: Process, onExit: () -> Unit) {
        Thread {
            try {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        appendLog("[$tag] $line")
                    }
                }
                val code = process.waitFor()
                appendLog("[$tag] Exited with code $code")
            } catch (e: Exception) {
                appendLog("[$tag] Stream closed: ${e.message}")
            } finally {
                onExit()
            }
        }.start()
    }

    fun stopPython() {
        pythonProcess?.destroyForcibly()
        pythonProcess = null
        _isPythonRunning.value = false
    }

    fun stopBrowser() {
        browserProcess?.destroyForcibly()
        browserProcess = null
        _isBrowserRunning.value = false
    }
}
