package com.rvkedition.androidstudiomobile.ui.editor

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rvkedition.androidstudiomobile.engine.project.ProjectCreator
import com.rvkedition.androidstudiomobile.utils.SyntaxHighlighter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

data class OpenTab(
    val filePath: String,
    val fileName: String,
    var content: String,
    var isModified: Boolean = false
)

data class EditorError(
    val line: Int,
    val column: Int,
    val message: String
)

class EditorViewModel : ViewModel() {
    val openTabs = mutableStateListOf<OpenTab>()
    val activeTabIndex = mutableStateOf(-1)
    val currentFileName = mutableStateOf("")
    val currentProjectPath = mutableStateOf("")
    val editorContent = mutableStateOf("")
    val cursorPosition = mutableStateOf(Pair(1, 1))
    val errors = mutableStateListOf<EditorError>()
    val suggestions = mutableStateListOf<String>()
    val showSuggestions = mutableStateOf(false)
    val showNewProjectDialog = mutableStateOf(false)
    val showOpenProjectDialog = mutableStateOf(false)
    val projectFiles = mutableStateListOf<File>()
    val expandedDirs = mutableStateListOf<String>()

    private val syntaxHighlighter = SyntaxHighlighter()

    fun openFile(filePath: String) {
        val existingIndex = openTabs.indexOfFirst { it.filePath == filePath }
        if (existingIndex >= 0) {
            activeTabIndex.value = existingIndex
            updateEditorFromTab(existingIndex)
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val file = File(filePath)
            if (file.exists() && file.isFile) {
                val content = file.readText()
                val tab = OpenTab(
                    filePath = filePath,
                    fileName = file.name,
                    content = content
                )
                openTabs.add(tab)
                activeTabIndex.value = openTabs.size - 1
                updateEditorFromTab(openTabs.size - 1)
                analyzeErrors(content, file.extension)
            }
        }
    }

    fun closeTab(index: Int) {
        if (index < 0 || index >= openTabs.size) return
        openTabs.removeAt(index)
        if (openTabs.isEmpty()) {
            activeTabIndex.value = -1
            currentFileName.value = ""
            editorContent.value = ""
        } else {
            val newIndex = if (index >= openTabs.size) openTabs.size - 1 else index
            activeTabIndex.value = newIndex
            updateEditorFromTab(newIndex)
        }
    }

    fun switchTab(index: Int) {
        if (index < 0 || index >= openTabs.size) return
        saveCurrentTabContent()
        activeTabIndex.value = index
        updateEditorFromTab(index)
    }

    fun updateContent(newContent: String) {
        editorContent.value = newContent
        val idx = activeTabIndex.value
        if (idx >= 0 && idx < openTabs.size) {
            openTabs[idx] = openTabs[idx].copy(content = newContent, isModified = true)
        }
        val ext = if (idx >= 0 && idx < openTabs.size) {
            File(openTabs[idx].filePath).extension
        } else ""
        analyzeErrors(newContent, ext)
    }

    fun saveCurrentFile() {
        val idx = activeTabIndex.value
        if (idx < 0 || idx >= openTabs.size) return
        val tab = openTabs[idx]
        viewModelScope.launch(Dispatchers.IO) {
            File(tab.filePath).writeText(tab.content)
            openTabs[idx] = tab.copy(isModified = false)
        }
    }

    fun loadProjectFiles(projectPath: String) {
        currentProjectPath.value = projectPath
        viewModelScope.launch(Dispatchers.IO) {
            val dir = File(projectPath)
            if (dir.exists() && dir.isDirectory) {
                projectFiles.clear()
                projectFiles.addAll(
                    dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name }))
                        ?: emptyList()
                )
            }
        }
    }

    fun getChildFiles(dirPath: String): List<File> {
        val dir = File(dirPath)
        return if (dir.exists() && dir.isDirectory) {
            dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name }))
                ?: emptyList()
        } else {
            emptyList()
        }
    }

    fun toggleDirectory(path: String) {
        if (expandedDirs.contains(path)) {
            expandedDirs.remove(path)
        } else {
            expandedDirs.add(path)
        }
    }

    fun requestAutoComplete(lineText: String, cursorCol: Int) {
        val wordStart = lineText.substring(0, cursorCol.coerceAtMost(lineText.length))
            .indexOfLast { !it.isLetterOrDigit() && it != '_' && it != '.' } + 1
        val prefix = lineText.substring(wordStart, cursorCol.coerceAtMost(lineText.length))
        if (prefix.length < 2) {
            showSuggestions.value = false
            return
        }
        suggestions.clear()
        suggestions.addAll(syntaxHighlighter.getSuggestions(prefix))
        showSuggestions.value = suggestions.isNotEmpty()
    }

    fun applySuggestion(suggestion: String) {
        showSuggestions.value = false
    }

    fun createNewProject(
        name: String,
        packageName: String,
        platform: ProjectCreator.Platform,
        gradleVersion: String = "8.14.4"
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val creator = ProjectCreator()
            val projectPath = creator.createProject(name, packageName, platform, gradleVersion)
            if (projectPath != null) {
                loadProjectFiles(projectPath)
            }
        }
        showNewProjectDialog.value = false
    }

    private fun updateEditorFromTab(index: Int) {
        if (index < 0 || index >= openTabs.size) return
        val tab = openTabs[index]
        currentFileName.value = tab.fileName
        editorContent.value = tab.content
    }

    private fun saveCurrentTabContent() {
        val idx = activeTabIndex.value
        if (idx >= 0 && idx < openTabs.size) {
            openTabs[idx] = openTabs[idx].copy(content = editorContent.value)
        }
    }

    private fun analyzeErrors(content: String, extension: String) {
        viewModelScope.launch(Dispatchers.Default) {
            errors.clear()
            val lines = content.lines()
            lines.forEachIndexed { lineIdx, line ->
                // Basic bracket matching
                val openBrackets = line.count { it == '(' || it == '{' || it == '[' }
                val closeBrackets = line.count { it == ')' || it == '}' || it == ']' }
                // Check for common errors based on file type
                when (extension) {
                    "kt", "java" -> {
                        if (line.trimEnd().endsWith("{") && !line.contains("class ") &&
                            !line.contains("fun ") && !line.contains("if ") &&
                            !line.contains("for ") && !line.contains("while ") &&
                            !line.contains("when ") && !line.contains("else") &&
                            !line.contains("try") && !line.contains("catch") &&
                            !line.contains("interface ") && !line.contains("object ") &&
                            line.trim().length == 1
                        ) {
                            // Standalone opening brace - likely fine
                        }
                        // Check for missing semicolons in Java
                        if (extension == "java" && line.trim().isNotEmpty() &&
                            !line.trim().endsWith(";") && !line.trim().endsWith("{") &&
                            !line.trim().endsWith("}") && !line.trim().startsWith("//") &&
                            !line.trim().startsWith("*") && !line.trim().startsWith("@") &&
                            !line.trim().startsWith("import ") && !line.trim().startsWith("package ") &&
                            line.trim().length > 3
                        ) {
                            // Potential missing semicolon (heuristic)
                        }
                    }
                    "py" -> {
                        if (line.contains("\t") && content.lines().any { it.startsWith("    ") }) {
                            errors.add(
                                EditorError(lineIdx + 1, 1, "Mixed tabs and spaces")
                            )
                        }
                    }
                    "xml" -> {
                        val openTags = Regex("<[^/!?][^>]*[^/]>").findAll(line).count()
                        val closeTags = Regex("</[^>]+>").findAll(line).count()
                    }
                }
            }
        }
    }
}
