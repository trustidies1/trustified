package com.rvkedition.androidstudiomobile.ui.terminal

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rvkedition.androidstudiomobile.RvkApplication
import com.rvkedition.androidstudiomobile.backend.cpp.NativeBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader

data class TerminalLine(
    val text: String,
    val type: LineType = LineType.OUTPUT
)

enum class LineType {
    INPUT,
    OUTPUT,
    ERROR,
    SUCCESS,
    WARNING
}

class TerminalViewModel : ViewModel() {
    val terminalLines = mutableStateListOf<TerminalLine>()
    val currentInput = mutableStateOf("")
    val isRunning = mutableStateOf(false)
    val currentWorkingDir = mutableStateOf(RvkApplication.getProjectsDir())

    private var currentProcess: Process? = null

    init {
        terminalLines.add(
            TerminalLine(
                "Android Studio Mobile Terminal v1.0",
                LineType.SUCCESS
            )
        )
        terminalLines.add(
            TerminalLine(
                "Presented By RVK EDITION",
                LineType.SUCCESS
            )
        )
        terminalLines.add(
            TerminalLine(
                "Type 'help' for available commands.",
                LineType.OUTPUT
            )
        )
        terminalLines.add(TerminalLine("", LineType.OUTPUT))
    }

    fun executeCommand(command: String, workingDir: String? = null) {
        if (command.isBlank()) return

        val effectiveDir = workingDir ?: currentWorkingDir.value
        terminalLines.add(TerminalLine("$ $command", LineType.INPUT))
        isRunning.value = true

        viewModelScope.launch(Dispatchers.IO) {
            try {
                when {
                    command == "help" -> showHelp()
                    command == "clear" -> {
                        terminalLines.clear()
                    }
                    command.startsWith("cd ") -> {
                        val dir = command.removePrefix("cd ").trim()
                        val newDir = if (dir.startsWith("/")) {
                            dir
                        } else {
                            "$effectiveDir/$dir"
                        }
                        val file = java.io.File(newDir)
                        if (file.exists() && file.isDirectory) {
                            currentWorkingDir.value = file.canonicalPath
                            terminalLines.add(
                                TerminalLine(
                                    "Changed to: ${file.canonicalPath}",
                                    LineType.OUTPUT
                                )
                            )
                        } else {
                            terminalLines.add(
                                TerminalLine(
                                    "Directory not found: $newDir",
                                    LineType.ERROR
                                )
                            )
                        }
                    }
                    command == "pwd" -> {
                        terminalLines.add(TerminalLine(effectiveDir, LineType.OUTPUT))
                    }
                    command.startsWith("chmod ") -> {
                        val result = NativeBridge.executeCommand(command, effectiveDir)
                        addOutput(result)
                    }
                    command.startsWith("sh gradlew") || command.startsWith("./gradlew") -> {
                        executeGradleCommand(command, effectiveDir)
                    }
                    else -> {
                        executeShellCommand(command, effectiveDir)
                    }
                }
            } catch (e: Exception) {
                terminalLines.add(TerminalLine("Error: ${e.message}", LineType.ERROR))
            } finally {
                isRunning.value = false
            }
        }
    }

    fun stopCurrentProcess() {
        currentProcess?.destroyForcibly()
        currentProcess = null
        isRunning.value = false
        terminalLines.add(TerminalLine("Process terminated.", LineType.WARNING))
    }

    private fun executeShellCommand(command: String, workingDir: String) {
        val processBuilder = ProcessBuilder("sh", "-c", command)
            .directory(java.io.File(workingDir))
            .redirectErrorStream(true)

        setupEnvironment(processBuilder)

        currentProcess = processBuilder.start()
        val reader = BufferedReader(InputStreamReader(currentProcess!!.inputStream))
        var line: String?
        while (reader.readLine().also { line = it } != null) {
            terminalLines.add(TerminalLine(line!!, LineType.OUTPUT))
        }

        val exitCode = currentProcess!!.waitFor()
        if (exitCode != 0) {
            terminalLines.add(
                TerminalLine(
                    "Process exited with code $exitCode",
                    LineType.ERROR
                )
            )
        }
        currentProcess = null
    }

    private fun executeGradleCommand(command: String, workingDir: String) {
        val javaHome = RvkApplication.getJdkDir()
        val gradleCommand = if (command.startsWith("./gradlew")) {
            command.replace("./gradlew", "sh gradlew")
        } else {
            command
        }

        terminalLines.add(
            TerminalLine(
                "Setting JAVA_HOME=$javaHome",
                LineType.WARNING
            )
        )
        terminalLines.add(
            TerminalLine(
                "Executing: $gradleCommand",
                LineType.WARNING
            )
        )

        val processBuilder = ProcessBuilder("sh", "-c", gradleCommand)
            .directory(java.io.File(workingDir))
            .redirectErrorStream(true)

        setupEnvironment(processBuilder)

        currentProcess = processBuilder.start()
        val reader = BufferedReader(InputStreamReader(currentProcess!!.inputStream))
        var line: String?
        while (reader.readLine().also { line = it } != null) {
            val lineText = line!!
            val type = when {
                lineText.contains("BUILD SUCCESSFUL") -> LineType.SUCCESS
                lineText.contains("BUILD FAILED") -> LineType.ERROR
                lineText.contains("WARNING") || lineText.contains("w:") -> LineType.WARNING
                lineText.contains("ERROR") || lineText.contains("e:") -> LineType.ERROR
                else -> LineType.OUTPUT
            }
            terminalLines.add(TerminalLine(lineText, type))
        }

        val exitCode = currentProcess!!.waitFor()
        if (exitCode == 0) {
            terminalLines.add(
                TerminalLine(
                    "BUILD SUCCESSFUL",
                    LineType.SUCCESS
                )
            )
        } else {
            terminalLines.add(
                TerminalLine(
                    "BUILD FAILED (exit code: $exitCode)",
                    LineType.ERROR
                )
            )
        }
        currentProcess = null
    }

    private fun setupEnvironment(processBuilder: ProcessBuilder) {
        val env = processBuilder.environment()
        env["JAVA_HOME"] = RvkApplication.getJdkDir()
        env["ANDROID_HOME"] = RvkApplication.getSdkDir()
        env["ANDROID_NDK_HOME"] = RvkApplication.getNdkDir()
        env["PATH"] = "${RvkApplication.getJdkDir()}/bin:" +
                "${RvkApplication.getGradleDir()}/bin:" +
                "${RvkApplication.getFlutterDir()}/bin:" +
                "${RvkApplication.getNodeDir()}/bin:" +
                "${RvkApplication.getPythonDir()}/bin:" +
                (env["PATH"] ?: "/usr/bin:/bin")
    }

    private fun addOutput(output: String) {
        output.lines().forEach { line ->
            val type = when {
                line.contains("error", ignoreCase = true) -> LineType.ERROR
                line.contains("warning", ignoreCase = true) -> LineType.WARNING
                line.contains("success", ignoreCase = true) -> LineType.SUCCESS
                else -> LineType.OUTPUT
            }
            terminalLines.add(TerminalLine(line, type))
        }
    }

    private fun showHelp() {
        val helpLines = listOf(
            "Available commands:",
            "  help          - Show this help",
            "  clear         - Clear terminal",
            "  cd <dir>      - Change directory",
            "  pwd           - Print working directory",
            "  ls            - List files",
            "  chmod         - Change file permissions",
            "  sh gradlew    - Run Gradle build",
            "  Any shell command is supported"
        )
        helpLines.forEach { terminalLines.add(TerminalLine(it, LineType.OUTPUT)) }
    }
}
