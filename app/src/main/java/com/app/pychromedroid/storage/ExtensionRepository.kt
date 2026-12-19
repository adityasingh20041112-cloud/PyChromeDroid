package com.app.pychromedroid.storage

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

class ExtensionRepository(private val context: Context) {
    private val extensionsDir = File(context.filesDir, "extensions").apply { mkdirs() }

    private val _extensions = MutableStateFlow<List<File>>(emptyList())
    val extensions = _extensions.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _extensions.value = extensionsDir.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }?.toList() ?: emptyList()
    }

    fun getExtensionPathsInRootfs(): List<String> {
        return _extensions.value.map { "/root/extensions/${it.name}" }
    }

    suspend fun addExtension(sourceDir: File) = withContext(Dispatchers.IO) {
        val dest = File(extensionsDir, sourceDir.name)
        if (dest.exists()) {
            dest.deleteRecursively()
        }
        copyDir(sourceDir, dest)
        refresh()
    }

    private fun copyDir(source: File, target: File) {
        target.mkdirs()
        source.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                copyDir(file, File(target, file.name))
            } else {
                file.copyTo(File(target, file.name), true)
            }
        }
    }

    suspend fun deleteExtension(name: String) = withContext(Dispatchers.IO) {
        File(extensionsDir, name).deleteRecursively()
        refresh()
    }
}
