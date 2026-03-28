package com.rvkedition.androidstudiomobile.backend.cpp

import com.rvkedition.androidstudiomobile.RvkApplication
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

/**
 * C++ JNI Bridge - Primary bridge between Kotlin frontend and device OS.
 * Handles direct execution of shell commands, process spawning,
 * memory management, and APK compilation engine triggers.
 */
object NativeBridge {

    private var isNativeLoaded = false

    init {
        try {
            System.loadLibrary("rvk_native_bridge")
            isNativeLoaded = true
        } catch (e: UnsatisfiedLinkError) {
            isNativeLoaded = false
        }
    }

    // Native methods implemented in C++
    private external fun nativeExecuteCommand(command: String, workingDir: String): String
    private external fun nativeSpawnProcess(command: String, workingDir: String, envVars: Array<String>): Long
    private external fun nativeKillProcess(pid: Long): Boolean
    private external fun nativeReadProcessOutput(pid: Long): String
    private external fun nativeGetProcessExitCode(pid: Long): Int
    private external fun nativeIsProcessAlive(pid: Long): Boolean
    private external fun nativeChmod(path: String, mode: Int): Boolean
    private external fun nativeGetMemoryInfo(): String

    /**
     * Execute a shell command and return the output.
     * Falls back to Java ProcessBuilder if native library isn't loaded.
     */
    fun executeCommand(command: String, workingDir: String): String {
        return if (isNativeLoaded) {
            nativeExecuteCommand(command, workingDir)
        } else {
            executeCommandFallback(command, workingDir)
        }
    }

    /**
     * Spawn a long-running process and return its PID.
     */
    fun spawnProcess(
        command: String,
        workingDir: String,
        envVars: Map<String, String> = emptyMap()
    ): Long {
        val envArray = envVars.map { "${it.key}=${it.value}" }.toTypedArray()
        return if (isNativeLoaded) {
            nativeSpawnProcess(command, workingDir, envArray)
        } else {
            spawnProcessFallback(command, workingDir, envVars)
        }
    }

    /**
     * Kill a running process by PID.
     */
    fun killProcess(pid: Long): Boolean {
        return if (isNativeLoaded) {
            nativeKillProcess(pid)
        } else {
            try {
                Runtime.getRuntime().exec("kill -9 $pid")
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    /**
     * Read output from a spawned process.
     */
    fun readProcessOutput(pid: Long): String {
        return if (isNativeLoaded) {
            nativeReadProcessOutput(pid)
        } else {
            ""
        }
    }

    /**
     * Check if a process is still running.
     */
    fun isProcessAlive(pid: Long): Boolean {
        return if (isNativeLoaded) {
            nativeIsProcessAlive(pid)
        } else {
            false
        }
    }

    /**
     * Set file permissions (chmod).
     */
    fun chmod(path: String, mode: Int): Boolean {
        return if (isNativeLoaded) {
            nativeChmod(path, mode)
        } else {
            try {
                val process = Runtime.getRuntime().exec("chmod $mode $path")
                process.waitFor() == 0
            } catch (e: Exception) {
                false
            }
        }
    }

    /**
     * Execute Gradle build command with proper environment setup.
     * Uses sh to bypass execute restrictions on external storage.
     */
    fun executeGradleBuild(
        projectPath: String,
        task: String = "assembleDebug",
        jdkVersion: Int = 17,
        gradleVersion: String = "8.14.4",
        onOutput: (String) -> Unit,
        onComplete: (Boolean) -> Unit
    ) {
        val javaHome = RvkApplication.getJdkDir(jdkVersion)
        val gradleHome = RvkApplication.getGradleDir(gradleVersion)
        val androidHome = RvkApplication.getSdkDir()
        val ndkHome = RvkApplication.getNdkDir()

        val envVars = mapOf(
            "JAVA_HOME" to javaHome,
            "ANDROID_HOME" to androidHome,
            "ANDROID_SDK_ROOT" to androidHome,
            "ANDROID_NDK_HOME" to ndkHome,
            "GRADLE_HOME" to gradleHome,
            "PATH" to "$javaHome/bin:$gradleHome/bin:${System.getenv("PATH") ?: "/usr/bin:/bin"}"
        )

        // Use sh to bypass execute permission issues on external storage
        val command = "sh gradlew $task"

        Thread {
            try {
                // chmod gradlew first
                val gradlewFile = File("$projectPath/gradlew")
                if (gradlewFile.exists()) {
                    chmod(gradlewFile.absolutePath, 755)
                }

                val processBuilder = ProcessBuilder("sh", "-c", command)
                    .directory(File(projectPath))
                    .redirectErrorStream(true)

                val env = processBuilder.environment()
                envVars.forEach { (key, value) -> env[key] = value }

                val process = processBuilder.start()
                val reader = BufferedReader(InputStreamReader(process.inputStream))
                var line: String?

                while (reader.readLine().also { line = it } != null) {
                    onOutput(line!!)
                }

                val exitCode = process.waitFor()
                onComplete(exitCode == 0)
            } catch (e: Exception) {
                onOutput("Build error: ${e.message}")
                onComplete(false)
            }
        }.start()
    }

    private fun executeCommandFallback(command: String, workingDir: String): String {
        return try {
            val processBuilder = ProcessBuilder("sh", "-c", command)
                .directory(File(workingDir))
                .redirectErrorStream(true)

            setupFallbackEnvironment(processBuilder)

            val process = processBuilder.start()
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor()
            output
        } catch (e: Exception) {
            "Error: ${e.message}"
        }
    }

    private fun spawnProcessFallback(
        command: String,
        workingDir: String,
        envVars: Map<String, String>
    ): Long {
        return try {
            val processBuilder = ProcessBuilder("sh", "-c", command)
                .directory(File(workingDir))
                .redirectErrorStream(true)

            val env = processBuilder.environment()
            envVars.forEach { (key, value) -> env[key] = value }
            setupFallbackEnvironment(processBuilder)

            val process = processBuilder.start()
            process.pid()
        } catch (e: Exception) {
            -1L
        }
    }

    private fun setupFallbackEnvironment(processBuilder: ProcessBuilder) {
        val env = processBuilder.environment()
        env["JAVA_HOME"] = RvkApplication.getJdkDir()
        env["ANDROID_HOME"] = RvkApplication.getSdkDir()
        env["ANDROID_NDK_HOME"] = RvkApplication.getNdkDir()
    }
}
