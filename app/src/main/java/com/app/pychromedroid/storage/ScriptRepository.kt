package com.app.pychromedroid.storage

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

class ScriptRepository(private val context: Context) {
    private val scriptsDir = File(context.filesDir, "scripts").apply { mkdirs() }

    private val _scripts = MutableStateFlow<List<File>>(emptyList())
    val scripts = _scripts.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _scripts.value = scriptsDir.listFiles()?.filter { it.extension == "py" }?.sortedBy { it.name }?.toList() ?: emptyList()
    }

    suspend fun saveScript(name: String, content: String) = withContext(Dispatchers.IO) {
        val file = File(scriptsDir, name).apply { writeText(content) }
        refresh()
        file
    }

    suspend fun deleteScript(name: String) = withContext(Dispatchers.IO) {
        File(scriptsDir, name).delete()
        refresh()
    }

    fun getScriptPathInRootfs(name: String): String {
        return "/root/scripts/${name.replace(".py", "")}.py"
    }
}
